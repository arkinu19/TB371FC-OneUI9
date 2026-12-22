package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/** Copy bytes before trying to recognise a message. Raw output exists only for an explicit full run. */
final class SessionStream implements Closeable {
    static final long MAX_BYTES=64L*1024*1024;
    private final byte[] line=new byte[DiagnosticSignals.MAX_LINE*4+24];
    private final long cap;
    private FileChannel raw;
    private int used;
    private boolean overflow;
    long bytesRead, saved, lines, records, tooLong, unclassified, warnings, errors;
    boolean writeFailed, truncated, incompleteLine, hasPayload;

    interface Consumer { void event(DiagnosticSignals.Rule rule); }
    SessionStream(File privateCache, boolean full, long limit) {
        cap=limit;
        if(!full)return;
        // Unlink immediately. Even process death closes the last handle, without leaving a raw file.
        try {
            File tmp=new File(privateCache,"diag-session-"+UUID.randomUUID()+".tmp");
            raw=FileChannel.open(tmp.toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.READ,
                    StandardOpenOption.WRITE,StandardOpenOption.DELETE_ON_CLOSE);
        } catch(IOException | SecurityException | UnsupportedOperationException ex) { writeFailed=true;close(); }
    }
    void accept(byte[] bytes,int count,Consumer sink) {
        bytesRead+=count;
        if(raw!=null&&!writeFailed&&!truncated){
            int n=(int)Math.min(count,cap-saved);
            try{
                ByteBuffer page=ByteBuffer.wrap(bytes,0,n);
                while(page.hasRemaining()){
                    int wrote=raw.write(page);
                    if(wrote<=0)throw new IOException("spool write");
                    saved+=wrote;
                }
            }
            catch(IOException ex){writeFailed=true;}
            if(n<count)truncated=true;
        }
        for(int j=0;j<count;j++) {
            byte c=bytes[j];
            if(c=='\n'){
                lines++;
                checkPayload();
                if(overflow)tooLong++;
                else if(used>0)parse(sink);
                used=0;overflow=false;
            } else if(used<line.length)line[used++]=c;
            else overflow=true;
        }
    }
    private void parse(Consumer sink){
        // logcat -v time prefixes the existing brief format with MM-DD HH:MM:SS.mmm.
        int start=used>19&&line[2]=='-'&&line[5]==' '&&line[14]=='.'&&line[18]==' '?19:0;
        if(used<=start+2||line[start+1]!='/'||"VDIWEAF".indexOf(line[start])<0)return;
        records++;
        switch(line[start]){case 'W':warnings++;break;case 'E':case 'F':case 'A':errors++;break;default:break;}
        String row=new String(line,start,used-start,StandardCharsets.UTF_8);
        if(row.length()>DiagnosticSignals.MAX_LINE){tooLong++;return;}
        DiagnosticSignals.Rule match=DiagnosticSignals.classify(row);
        if(match==null)unclassified++;else sink.event(match);
    }
    private void checkPayload(){
        if(hasPayload||used==0)return;
        int pos=0;
        while(pos<used && (line[pos]==' '||line[pos]=='\t'||line[pos]=='\r'))pos++;
        if(pos==used&&!overflow)return;
        if(used-pos>=9) {
            String head=new String(line,pos,Math.min(32,used-pos),StandardCharsets.US_ASCII);
            if(head.startsWith("--------- beginning of ")||head.startsWith("--------- switch to "))return;
        }
        hasPayload=true;
    }
    void end(){checkPayload();incompleteLine=used>0||overflow;}
    void copyTo(OutputStream dest)throws IOException{
        if(raw==null||saved==0)throw new IOException("no raw log");
        raw.position(0);byte[] buf=new byte[65536];
        for(long left=saved;left>0;){
            int n=raw.read(ByteBuffer.wrap(buf,0,(int)Math.min(left,buf.length)));
            if(n<=0)throw new EOFException("session spool");
            dest.write(buf,0,n);left-=n;
        }
    }
    public void close(){
        if(raw!=null)try{raw.close();}catch(IOException ignored){}finally{raw=null;}
    }
}
