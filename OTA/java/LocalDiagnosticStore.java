package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;

final class LocalDiagnosticStore {
    static final int LIMIT=68*1024*1024, ENTRY=1024*1024;
    private static final long TTL=24L*60*60*1000;
    private static final String[] CONTENT={"summary.json","components.json","events.json"};
    static volatile boolean busy,failed;
    private static volatile String owner;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    static final class Preview {
        final String text,digest,result; final long size,raw; final boolean full;
        Preview(String text,String digest,long size,long raw,String result,boolean full){
            this.text=text;this.digest=digest;this.size=size;this.raw=raw;this.result=result;this.full=full;
        }
    }
    private static File file(Context c){return new File(new File(c.getCacheDir(),"tb371fc-diagnostic"),"tb371fc-diagnostic.zip");}
    static boolean ready(Context c,String scope){
        if(scope==null||!scope.equals(owner))return false;
        File f=file(c);long age=System.currentTimeMillis()-f.lastModified();
        if(f.isFile()&&(age<0||age>TTL||f.length()>LIMIT)){discardScoped(c,scope);return false;}
        return f.isFile()&&f.length()>0;
    }
    static void newOwner(Context c,String scope){
        if(!busy){new AtomicFile(file(c)).delete();owner=scope;}
    }
    static void discardScoped(Context c,String scope){
        if(!busy&&scope!=null&&scope.equals(owner))new AtomicFile(file(c)).delete();
    }
    private static String t(Context c,String a,String b){return LocalDiagnosticActivity.text(c,a,b);}
    static void snapshot(Context c,String scope) {
        if(busy||LocalDiagnosticService.active)return;
        JSONObject here=LocalDiagnosticSnapshot.sample(c);
        newOwner(c,scope);
        record(c,scope,"snapshot",0,here,here,new JSONArray(),0,()->{});
    }
    static void record(Context c,String scope,String reason,long elapsed,JSONObject before,JSONObject after,JSONArray events,int dropped,Runnable done) {
        AdaptiveDiagnosticCore.Ledger snapshot=new AdaptiveDiagnosticCore.Ledger();
        snapshot.accept(AdaptiveDiagnosticOutput.frame(before),0);
        record(c,scope,reason,elapsed,before,after,events,dropped,null,snapshot,done);
    }
    static void record(Context c,String scope,String reason,long elapsed,JSONObject before,JSONObject after,JSONArray events,int dropped,DiagnosticLogCapture capture,AdaptiveDiagnosticCore.Ledger ledger,Runnable done) {
        if(busy||scope==null||!scope.equals(owner)){if(capture!=null)capture.discard();MAIN.post(done);return;}
        busy=true;failed=false;
        Context ctx=c.getApplicationContext();
        new Thread(()->{
            AtomicFile atomic=new AtomicFile(file(ctx)); FileOutputStream handle=null;
            try(DiagnosticLogCapture.Report signals=capture==null?null:capture.finish()) {
                JSONObject meta=new JSONObject();
                meta.put("schema","tb371fc.user_diagnostic.v3");
                meta.put("capture_contract","typed_state_capabilities_1");
                AdaptiveDiagnosticOutput.Timeline timeline=AdaptiveDiagnosticOutput.timeline(events,signals,elapsed);
                meta.put("signals",timeline.access);
                meta.put("state_support",AdaptiveDiagnosticOutput.support(ledger));
                meta.put("capture_type","snapshot".equals(reason)?"patch_state_only":"user_reproduction");
                meta.put("end_reason","snapshot".equals(reason)?"snapshot":"timeout".equals(reason)?"timeout":"user_stop");
                meta.put("elapsed_ms",AdaptiveDiagnosticOutput.elapsed(elapsed));
                meta.put("state_rows_dropped",Math.min(9999,Math.max(0,dropped)));
                meta.put("before",AdaptiveDiagnosticOutput.normalized(before));meta.put("after",AdaptiveDiagnosticOutput.normalized(after));
                meta.put("runtime_read_scope","public_api_and_current_app_namespace");
                JSONObject data;
                try{data=AdaptiveDiagnosticOutput.patchOnly(LocalDiagnosticSnapshot.verify(ctx));}
                catch(RuntimeException unavailable){
                    // The optional patch catalog must never discard a completed recording.
                    JSONObject unknown=new JSONObject();
                    unknown.put("catalog","no_baseline");
                    data=AdaptiveDiagnosticOutput.patchOnly(unknown);
                }
                handle=atomic.startWrite();
                // Stream directly to the pending private file. AtomicFile owns the file descriptor.
                try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(new FilterOutputStream(handle){
                    @Override public void close() throws IOException {flush();}
                    @Override public void write(byte[] bytes,int off,int len)throws IOException{out.write(bytes,off,len);}
                },65536))) {
                    z.setLevel(3);
                    add(z,CONTENT[0],meta.toString(2)); add(z,CONTENT[1],data.toString(2)); add(z,CONTENT[2],timeline.events.toString());
                    if(signals!=null&&signals.coverage!=null) {
                        add(z,"capture.json",signals.coverage.toString(2));
                        if(signals.raw!=null&&signals.raw.saved>0) {
                            ZipEntry raw=new ZipEntry("logcat_session.txt");raw.setTime(0);z.putNextEntry(raw);
                            signals.raw.copyTo(z);z.closeEntry();
                        }
                    }
                }
                if(handle.getChannel().size()>LIMIT)throw new IOException("too large");
                atomic.finishWrite(handle);handle=null;
                if(!file(ctx).isFile()||file(ctx).length()==0)throw new IOException("commit");
                MAIN.postDelayed(()->{if(!busy&&scope.equals(owner)&&System.currentTimeMillis()-file(ctx).lastModified()>=TTL)
                    discardScoped(ctx,scope);},TTL+1000);
            } catch(Exception e){failed=true;if(handle!=null)atomic.failWrite(handle);}
            finally {busy=false; MAIN.post(done);}
        },"TB371FCDiagnosticWriter").start();
    }
    private static void add(ZipOutputStream z,String name,String contents)throws IOException {
        byte[] bytes=contents.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>ENTRY)throw new IOException("too large");
        ZipEntry e=new ZipEntry(name);e.setTime(0);z.putNextEntry(e);z.write(bytes);z.closeEntry();
    }
    private static byte[] readZip(Context c,String scope)throws IOException {
        if(!ready(c,scope))throw new IOException("No latest draft");
        try(InputStream in=new AtomicFile(file(c)).openRead()) { return bounded(in,LocalDiagnosticChatZip.DIAG_MAX); }
    }
    private static byte[] bounded(InputStream in,int max)throws IOException {
        byte[] b=new byte[4096];ByteArrayOutputStream out=new ByteArrayOutputStream();int n;
        while((n=in.read(b))>=0){if(out.size()+n>max)throw new IOException("too large");out.write(b,0,n);}
        return out.toByteArray();
    }
    private static String digest(File f)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))!=-1)md.update(buf,0,n);
        }
        return LocalDiagnosticSnapshot.hex(md.digest());
    }
    static Preview preview(Context c,String scope) {
        if(!ready(c,scope)||busy||LocalDiagnosticService.active)return null;
        File f=file(c);
        try(ZipFile z=new ZipFile(f)){
            String id=digest(f);
            StringBuilder readable=new StringBuilder();
            JSONObject coverage=null;
            for(String k:new String[]{"capture.json","summary.json","components.json","events.json"}){
                ZipEntry e=z.getEntry(k);
                if(e==null&&"capture.json".equals(k))continue;
                if(e==null||e.getSize()>ENTRY)return null;
                String body;
                try(InputStream in=z.getInputStream(e)){body=new String(bounded(in,ENTRY),StandardCharsets.UTF_8);}
                if("capture.json".equals(k))coverage=new JSONObject(body);
                readable.append(k).append("\n").append(body).append("\n\n");
            }
            ZipEntry raw=z.getEntry("logcat_session.txt");
            long len=raw==null?0:raw.getSize();
            if(len<0||len>SessionStream.MAX_BYTES||len!=(coverage==null?0:coverage.optLong("raw_bytes",-1)))return null;
            boolean full=coverage!=null&&"full_session".equals(coverage.optString("mode"));
            if(!full&&len!=0)return null;
            if(!ready(c,scope)||!id.equals(digest(f)))return null;
            return new Preview(readable.toString(),id,f.length(),len,
                    coverage==null?"snapshot":coverage.optString("result","partial"),full);
        }catch(Exception e){return null;}
    }
    static InputStream openRaw(Context c,String scope,String expected)throws Exception{
        File f=file(c);
        if(!ready(c,scope)||!expected.equals(digest(f)))throw new IOException("changed");
        ZipFile zip=new ZipFile(f);
        try{
            return new FilterInputStream(zip.getInputStream(zip.getEntry("logcat_session.txt"))){
                @Override public void close()throws IOException{try{super.close();}finally{zip.close();}}
            };
        }catch(Exception e){zip.close();throw e;}
    }
    static void save(Context c,String scope,String expected,android.net.Uri uri)throws Exception{
        if(!ready(c,scope)||uri==null||!"content".equals(uri.getScheme()))throw new IOException("invalid destination");
        File f=file(c);
        try(FileInputStream in=new FileInputStream(f)){
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            byte[] bytes=new byte[65536];int n;
            while((n=in.read(bytes))!=-1)sha.update(bytes,0,n);
            if(!expected.equals(LocalDiagnosticSnapshot.hex(sha.digest())))throw new IOException("changed");
            in.getChannel().position(0);
            try(OutputStream out=c.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException("destination");
                while((n=in.read(bytes))!=-1)out.write(bytes,0,n);
            }
        }
    }
    private static String hash(byte[] bytes)throws Exception{
        return LocalDiagnosticSnapshot.hex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    static LocalDiagnosticChatZip.Attachment take(Context c,String scope,String digest) {
        if(busy||LocalDiagnosticService.active||digest==null)return null;
        try {
            byte[] reviewed=readZip(c,scope);
            if(digest.equals(hash(reviewed)))return new LocalDiagnosticChatZip.Attachment(reviewed,digest);
        } catch(Exception ignored){}
        return null;
    }
}
