package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

final class DiagnosticLogCapture {
    private final long start;
    private final long ringStart=SystemClock.uptimeMillis();
    private volatile long ringEnd;
    private final DiagnosticSignals.Bag bag=new DiagnosticSignals.Bag();
    private final boolean full,permission;
    private final File cache;
    private final Thread worker;
    private volatile boolean stopped,denied,sawStderr,abandoned;
    private volatile Process child;
    private volatile DiagnosticSignals.Status status=DiagnosticSignals.Status.STARTING;
    private volatile SessionStream stream;
    private volatile long stopAt=Long.MAX_VALUE;
    static final class Report implements Closeable {
        final JSONArray signals; final JSONObject scope;
        final SessionStream raw;
        final JSONObject coverage;
        Report(JSONArray events,JSONObject scope){this(events,scope,null,null);}
        Report(JSONArray events,JSONObject scope,SessionStream raw,JSONObject coverage){
            this.signals=events;this.scope=scope;this.raw=raw;this.coverage=coverage;
        }
        public void close(){if(raw!=null)raw.close();}
    }
    DiagnosticLogCapture(Context ctx,long began,boolean includeRaw) {
        start=began;full=includeRaw;cache=ctx.getCacheDir();
        permission=ctx.checkSelfPermission(android.Manifest.permission.READ_LOGS)==PackageManager.PERMISSION_GRANTED;
        long wall=System.currentTimeMillis()-Math.max(0,SystemClock.elapsedRealtime()-began);
        String since=new SimpleDateFormat("MM-dd HH:mm:ss.SSS",Locale.US).format(new Date(wall));
        worker=new Thread(()->read(since),"TB371FCDiagnosticSignals");
        worker.setDaemon(true);
        if(!permission&&!full){status=DiagnosticSignals.Status.PERMISSION_NOT_GRANTED;return;}
        worker.start();
    }
    private void read(String since){
        Process p=null;Thread stderr=null;
        try {
            SessionStream data=new SessionStream(cache,full,SessionStream.MAX_BYTES);
            stream=data;
            if(stopped)return;
            List<String> cmd=new ArrayList<>(Arrays.asList("/system/bin/logcat","-b","main","-b","system","-b","crash","-b","events","-v","time","-T",since));
            if(full)cmd.add("*:V");else Collections.addAll(cmd,DiagnosticSignals.filterSpecs());
            p=new ProcessBuilder(cmd).start();
            child=p;
            if(stopped)return;
            status=DiagnosticSignals.Status.NO_MATCH_SCOPE_UNVERIFIED;
            final Process proc=p;
            stderr=new Thread(()->{
                try(InputStream in=proc.getErrorStream()){
                    byte[] buf=new byte[1024];int n;
                    while((n=in.read(buf))!=-1){
                        sawStderr=true;
                        String s=new String(buf,0,n,StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                        if(s.contains("permission denied")||s.contains("operation not permitted"))denied=true;
                    }
                }catch(IOException ignored){}
            },"TB371FCDiagErrors");
            stderr.setDaemon(true);stderr.start();
            SessionStream.Consumer events=rule->{
                long at=Math.max(0,Math.min(stopAt,SystemClock.elapsedRealtime())-start);
                if(bag.add(rule,Math.min(DiagnosticSignals.MAX_MS,at)))status=DiagnosticSignals.Status.OBSERVED;
            };
            try(InputStream in=p.getInputStream()){
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1){
                    data.accept(buf,n,events);
                    if(stopped||SystemClock.elapsedRealtime()-start>=DiagnosticSignals.MAX_MS)break;
                }
            }
            if(!stopped && SystemClock.elapsedRealtime()-start<DiagnosticSignals.MAX_MS)status=DiagnosticSignals.Status.EARLY_EXIT;
        } catch(Exception e){
            if(!stopped)status=DiagnosticSignals.Status.READER_FAILED;
        } finally {
            if(p!=null)p.destroy();
            try{if(stderr!=null)stderr.join(300);}catch(InterruptedException x){Thread.currentThread().interrupt();}
            child=null;
            if(stream!=null){stream.end();if(abandoned)stream.close();}
        }
    }
    synchronized void stop(){
        if(stopped)return;
        ringEnd=Math.min(ringStart+DiagnosticSignals.MAX_MS,SystemClock.uptimeMillis());
        stopAt=SystemClock.elapsedRealtime();stopped=true;
        Process proc=child;
        if(proc!=null)new Thread(proc::destroy,"TB371FCStopLogcat").start();
    }
    void discard(){abandoned=true;stop();if(!worker.isAlive()&&stream!=null)stream.close();}
    // Called off the main thread. Consume mutable counters only after the reader has stopped.
    Report finish(){
        if(!stopped)stop();
        try{worker.join(2500);}catch(InterruptedException x){Thread.currentThread().interrupt();}
        boolean timedOut=worker.isAlive();
        if(timedOut){abandoned=true;if(!worker.isAlive()&&stream!=null)stream.close();}
        SessionStream data=timedOut?null:stream;
        JSONArray out=new JSONArray();
        JSONObject scope=new JSONObject(),coverage=new JSONObject();
        DiagnosticSignals.Status state=timedOut?DiagnosticSignals.Status.READER_FAILED:
            denied?DiagnosticSignals.Status.PLATFORM_DENIED:!permission?DiagnosticSignals.Status.PERMISSION_NOT_GRANTED:status;
        LocalDiagnosticSnapshot.put(scope,"stream_state",state.name().toLowerCase(Locale.ROOT));
        LocalDiagnosticSnapshot.put(scope,"typed_events_dropped",timedOut?0:bag.dropped());
        LocalDiagnosticSnapshot.put(coverage,"typed_total_limit",timedOut?0:bag.droppedAtTotalLimit());
        LocalDiagnosticSnapshot.put(coverage,"typed_feature_limit",timedOut?0:bag.droppedAtFeatureLimit());
        LocalDiagnosticSnapshot.put(coverage,"typed_outside_window",timedOut?0:bag.droppedOutsideWindow());
        if(!timedOut)for(DiagnosticSignals.Event x:bag.copy()){
            JSONObject e=new JSONObject();
            LocalDiagnosticSnapshot.put(e,"elapsed_ms",x.elapsed);
            LocalDiagnosticSnapshot.put(e,"feature",x.rule.feature.name().toLowerCase(Locale.ROOT));
            LocalDiagnosticSnapshot.put(e,"event",x.rule.event);
            LocalDiagnosticSnapshot.put(e,"result",x.rule.value.name().toLowerCase(Locale.ROOT));
            out.put(e);
        }
        LocalDiagnosticSnapshot.put(coverage,"mode",full?"full_session":"typed_only");
        // Only a user-initiated recording has a capture object. A patch-only snapshot
        // or a missing READ_LOGS grant must not issue a kernel request.
        V8Snapshot kernel=permission&&!abandoned&&!denied&&!timedOut
                ?V8Snapshot.read("session",ringStart,ringEnd):new V8Snapshot("not_requested");
        LocalDiagnosticSnapshot.put(coverage,"kernel_status",kernel.state);
        JSONObject totals=new JSONObject();
        for(Map.Entry<V8Event,Integer> entry:kernel.counts.entrySet())
            LocalDiagnosticSnapshot.put(totals,entry.getKey().name(),entry.getValue());
        LocalDiagnosticSnapshot.put(coverage,"kernel_counts",totals);
        JSONObject snapshot=new JSONObject();
        for(Map.Entry<String,Integer> entry:kernel.snapshot.entrySet())
            LocalDiagnosticSnapshot.put(snapshot,entry.getKey(),entry.getValue());
        LocalDiagnosticSnapshot.put(coverage,"kernel_at_capture",snapshot);
        LocalDiagnosticSnapshot.put(coverage,"buffers","main,system,crash,events");
        LocalDiagnosticSnapshot.put(coverage,"read_logs_granted",permission);
        LocalDiagnosticSnapshot.put(coverage,"reader_timeout",timedOut);
        LocalDiagnosticSnapshot.put(coverage,"stderr_seen",sawStderr);
        LocalDiagnosticSnapshot.put(coverage,"bytes_read",data==null?0:data.bytesRead);
        LocalDiagnosticSnapshot.put(coverage,"raw_bytes",data==null?0:data.saved);
        LocalDiagnosticSnapshot.put(coverage,"lines",data==null?0:data.lines);
        LocalDiagnosticSnapshot.put(coverage,"records",data==null?0:data.records);
        LocalDiagnosticSnapshot.put(coverage,"unclassified",data==null?0:data.unclassified);
        LocalDiagnosticSnapshot.put(coverage,"errors",data==null?0:data.errors);
        LocalDiagnosticSnapshot.put(coverage,"warnings",data==null?0:data.warnings);
        LocalDiagnosticSnapshot.put(coverage,"oversize_lines",data==null?0:data.tooLong);
        LocalDiagnosticSnapshot.put(coverage,"partial_line",data!=null&&data.incompleteLine);
        LocalDiagnosticSnapshot.put(coverage,"raw_truncated",data!=null&&data.truncated);
        LocalDiagnosticSnapshot.put(coverage,"write_failed",data!=null&&data.writeFailed);
        boolean partial=timedOut||!permission||sawStderr||denied||data==null||data.incompleteLine||
            data.truncated||data.writeFailed||status==DiagnosticSignals.Status.EARLY_EXIT||
            status==DiagnosticSignals.Status.READER_FAILED;
        // Unknown and oversized lines are useful evidence even if no summary rule matches.
        boolean empty=kernel.counts.isEmpty()&&(data==null || (full ? !data.hasPayload||data.saved==0 : out.length()==0));
        if(!(kernel.state.equals("ok")||kernel.state.equals("empty"))||data==null||full&&data.saved==0)partial=true;
        if(!empty&&(data==null||data.records==0||(!full&&(bag.dropped()>0||data.tooLong>0))))partial=true;
        String result=empty?"empty":partial?"partial":full?"recorded":"summary";
        LocalDiagnosticSnapshot.put(coverage,"result",result);
        return new Report(out,scope,data,coverage);
    }
}
