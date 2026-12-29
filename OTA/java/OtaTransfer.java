package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;

/** Fetches one file of known size and hash. A broken connection continues where it stopped. */
final class OtaTransfer {
    interface Opener { HttpURLConnection open(long from) throws Exception; }
    interface Progress { void at(long bytes); }
    static final class Http extends IOException {
        final int code;
        Http(int code){super("HTTP "+code);this.code=code;}
    }
    static final class Damaged extends IOException { Damaged(String why){super(why);} }
    static final class Stopped extends IOException {}
    private static final int RETRIES=5;
    static long pause=2000;
    private OtaTransfer(){}

    static void fetch(File part,long size,String sha,Opener opener,BooleanSupplier go,Progress progress)throws Exception{
        if(size<=0||!sha.matches("[0-9a-f]{64}"))throw new Damaged("release");
        if(Files.exists(part.toPath(),LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(part.toPath(),LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Unsafe download path");
        int failures=0;
        boolean restarted=false;
        while(true){
            if(!go.getAsBoolean())throw new Stopped();
            if(part.length()>size)Files.delete(part.toPath());
            long start=part.length();
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            prefix(part,md,go);
            boolean resumed=start>0;
            try{
                if(start<size)resumed&=append(part,start,size,md,opener,go,progress);
            }catch(Stopped stop){throw stop;}
            catch(Damaged wrong){throw wrong;}
            catch(IOException broken){
                // The server's answer will not change by asking again.
                if(broken instanceof Http&&((Http)broken).code<500&&((Http)broken).code!=408&&((Http)broken).code!=429)throw broken;
                if(part.length()>start)failures=0;
                if(++failures>RETRIES||full(broken))throw broken;
                for(long left=pause<<failures;left>0&&go.getAsBoolean();left-=200)Thread.sleep(Math.min(left,200));
                continue;
            }
            StringBuilder hex=new StringBuilder(64);
            for(byte b:md.digest())hex.append(Character.forDigit(b>>4&15,16)).append(Character.forDigit(b&15,16));
            if(sha.contentEquals(hex))return;
            Files.deleteIfExists(part.toPath());
            // The first part may have come from an older file with the same name.
            if(!resumed||restarted)throw new Damaged("SHA-256");
            restarted=true;
        }
    }
    static boolean full(Throwable failure){
        for(Throwable t=failure;t!=null;t=t.getCause())
            if(String.valueOf(t.getMessage()).matches("(?s).*(?:ENOSPC|No space left).*"))return true;
        return false;
    }
    private static void prefix(File part,MessageDigest md,BooleanSupplier go)throws IOException{
        if(!part.isFile())return;
        byte[] b=new byte[128*1024];
        try(InputStream in=new FileInputStream(part)){
            for(int n;(n=in.read(b))!=-1;){
                if(!go.getAsBoolean())throw new Stopped();
                md.update(b,0,n);
            }
        }
    }
    /** True if the bytes already on disk were kept. */
    private static boolean append(File part,long start,long size,MessageDigest md,Opener opener,BooleanSupplier go,Progress progress)throws Exception{
        HttpURLConnection conn=opener.open(start);
        try{
            boolean kept=conn.getResponseCode()==206;
            if(kept){
                if(!("bytes "+start+"-"+(size-1)+"/"+size).equals(conn.getHeaderField("Content-Range")))throw new Damaged("range");
            }else{
                start=0;
                md.reset();
            }
            long length=conn.getContentLengthLong();
            if(length>=0&&length!=size-start)throw new Damaged("size");
            long done=start;
            byte[] b=new byte[64*1024];
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(part,kept)){
                progress.at(done);
                for(int n;(n=in.read(b))!=-1;){
                    if(!go.getAsBoolean())throw new Stopped();
                    if(done+n>size)throw new Damaged("size");
                    out.write(b,0,n);
                    md.update(b,0,n);
                    done+=n;
                    progress.at(done);
                }
                out.getFD().sync();
            }
            if(done!=size)throw new EOFException("Connection closed at "+done);
            return kept;
        }finally{conn.disconnect();}
    }
}
