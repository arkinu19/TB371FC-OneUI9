package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** User approval and sanitized samples live only for the current app process and consent session. */
final class AutoLogDetail {
    private static final String SEEN="detailSeen";
    private static final int MAX_SEEN=512, MAX_ROWS=128, MAX_ROW=200, MAX_INPUT=5500, MAX_PAYLOAD=24576;
    private static final int MAX_SCAN_ROWS=120, MAX_SCAN_BYTES=18000;
    private static final long SAMPLE_MS=15000, WINDOW_MS=60000;
    private static final Pattern ANOMALY=Pattern.compile(
        "\\b(?:anr|am_anr|crash|am_crash|panic|oops|watchdog|lockup|fatal|error|fail|failed|failure|timeout|timed out|fault|mismatch|reject|rejected|corrupt|abort|aborted|overflow|underflow)\\b");
    private static Entry current;

    private static final class Row {
        final String text;
        final long at;
        final int size;
        Row(String text,long at){
            this.text=text;
            this.at=at;
            size=JSONObject.quote(text).length()+1;
        }
    }

    private static final class Entry {
        final String group;
        final AutoLogDetailPlan plan;
        final long deadline;
        final ArrayDeque<Row> rows=new ArrayDeque<>();
        String state="pending";
        boolean review,triggered,sensorSample;
        long captureEnd,nextSample,since,sampleWall;
        int bytes;
        Entry(String group,AutoLogDetailPlan plan,long deadline){
            this.group=group;this.plan=plan;this.deadline=deadline;
        }
        void dropRows(){rows.clear();bytes=0;}
        void removeOld(){bytes-=rows.removeFirst().size;}
        void append(String text,long now,boolean preserve){
            Row row=new Row(text,now);
            int limit=plan.kind.equals("scan")?MAX_SCAN_ROWS:"trigger".equals(plan.kind)&&!triggered?48:MAX_ROWS;
            int byteLimit=plan.kind.equals("scan")?MAX_SCAN_BYTES:MAX_PAYLOAD;
            while(!rows.isEmpty()&&(rows.size()>=limit||bytes+row.size>byteLimit-128)){
                if(preserve)return;
                removeOld();
            }
            rows.addLast(row);bytes+=row.size;
        }
        boolean open(){
            return state.equals("pending")||state.equals("approved")||state.equals("review")||state.equals("ready");
        }
        void complete(){
            if("trigger".equals(plan.kind)&&!triggered){
                String reason="error empty";
                for(Row r:rows)if(r.text.startsWith("error ")&&!r.text.equals("error empty"))reason=r.text;
                dropRows();
                append(reason,SystemClock.elapsedRealtime(),false);
            }
            state=review||rows.isEmpty()?"review":"ready";
        }
    }

    static final class Snapshot {
        final AutoLogDetailPlan plan;
        final String state;
        final List<String> rows;
        Snapshot(Entry entry){
            plan=entry.plan;state=entry.state;
            List<String> text=new ArrayList<>();
            if(state.equals("review")||state.equals("ready"))for(Row row:entry.rows)text.add(preview(entry.plan,row.text));
            rows=Collections.unmodifiableList(text);
        }
    }

    private AutoLogDetail(){}

    static boolean sensorPlan(AutoLogDetailPlan plan){
        return plan.kind.equals("scan")||plan.kind.equals("meter");
    }

    private static String preview(AutoLogDetailPlan plan,String row){
        if(!sensorPlan(plan))return row;
        String[] fields=row.split(" ",-1);
        if(fields[0].equals("node")&&fields.length==4)return fields[1]+" · "+fields[3];
        if(fields[0].equals("reading")&&fields.length==3&&plan.rule!=null){
            BigDecimal value=new BigDecimal(fields[2]).multiply(new BigDecimal(plan.rule.scale));
            AutoLogSensorRule rule=plan.rule;
            String raw=AutoLogSensorRule.unit(rule.path);
            String source=raw.equals(rule.unit)&&new BigDecimal(rule.scale).compareTo(BigDecimal.ONE)==0
                    ? "":fields[2]+" "+raw+" → ";
            int cmp=value.compareTo(new BigDecimal(rule.threshold));
            boolean hit=("gt".equals(rule.op)&&cmp>0)||("ge".equals(rule.op)&&cmp>=0)
                    ||("lt".equals(rule.op)&&cmp<0)||("le".equals(rule.op)&&cmp<=0)||("eq".equals(rule.op)&&cmp==0);
            return source+value.stripTrailingZeros().toPlainString()+" "+rule.unit+(hit?" ✓":"");
        }
        return fields[0].equals("error")&&fields.length==2?row:"";
    }

    private static Entry fresh(Context c,String g){
        if(!AutoLog.live(c,g)){
            if(current!=null&&current.group.equals(g))current=null;
            return null;
        }
        if(current==null||!current.group.equals(g)){current=null;return null;}
        if(!current.open())return current;
        long now=SystemClock.elapsedRealtime();
        if(now>=current.deadline||System.currentTimeMillis()/1000>=current.plan.expires){
            current.dropRows();current.state="expired";
            AutoLog.cancelDetail();
        }else if(current.state.equals("approved")&&now>=current.captureEnd)current.complete();
        return current;
    }

    static boolean receive(Context c,String g,String wire){
        synchronized(AutoLog.class){
            Entry prior=fresh(c,g);
            if(!AutoLog.live(c,g)||(prior!=null&&prior.open()))return false;
            try{
                long wall=System.currentTimeMillis();
                AutoLogDetailPlan plan=AutoLogDetailPlan.verify(wire,AutoLogData.channel(g),wall/1000);
                long remaining=plan.expires*1000L-wall;
                if(remaining<=0)return false;
                Set<String> seen=new HashSet<>(AutoLog.prefs(c).getStringSet(SEEN,Collections.emptySet()));
                // Retain replay guards only for the lifetime of the signed request.
                seen.removeIf(item->item.matches("[0-9a-f]{32}:[0-9]{1,10}")&&Long.parseLong(item.substring(33))<=wall/1000);
                if(seen.stream().anyMatch(item->item.startsWith(plan.id+":"))){
                    if(prior==null){
                        current=new Entry(g,plan,0);
                        current.state="cancelled";
                    }
                    return false;
                }
                if(seen.size()>=MAX_SEEN)return false;
                seen.add(plan.id+":"+plan.expires);
                if(!AutoLog.prefs(c).edit().putStringSet(SEEN,seen).commit())return false;
                current=new Entry(g,plan,SystemClock.elapsedRealtime()+remaining);
                return true;
            }catch(IOException unavailable){return false;}
        }
    }

    static AutoLogDetailPlan active(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            long now=SystemClock.elapsedRealtime();
            long seconds=System.currentTimeMillis()/1000;
            if(entry==null||!entry.state.equals("approved")||now<entry.nextSample||seconds<entry.since||
                    AutoLog.protectedMode(c))return null;
            entry.nextSample=now+(entry.plan.rule==null?SAMPLE_MS:entry.plan.rule.seconds*1000L);
            entry.sampleWall=seconds;
            entry.sensorSample=sensorPlan(entry.plan);
            return entry.plan;
        }
    }

    static long since(Context c,String g,AutoLogDetailPlan plan){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            return entry!=null&&entry.plan==plan&&entry.state.equals("approved")?entry.since:-1;
        }
    }

    static long delay(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.open())return Long.MAX_VALUE;
            long target=entry.deadline;
            if(entry.state.equals("approved")){
                target=Math.min(target,entry.captureEnd);
                if(!AutoLog.protectedMode(c))target=Math.min(target,entry.nextSample);
            }
            return Math.max(0,target-SystemClock.elapsedRealtime());
        }
    }

    static void record(Context c,String g,AutoLogDetailPlan plan,String rows){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||entry.plan!=plan||!entry.state.equals("approved")||
                    rows==null||rows.length()>(plan.kind.equals("scan")?MAX_SCAN_BYTES:MAX_INPUT)||AutoLog.protectedMode(c))return;
            if(sensorPlan(plan)){
                if(!entry.sensorSample)return;
                entry.sensorSample=false;
            }
            long now=SystemClock.elapsedRealtime();
            entry.since=Math.max(entry.since,entry.sampleWall);
            boolean trigger="trigger".equals(plan.kind);
            if(trigger&&!entry.triggered){
                while(!entry.rows.isEmpty()&&entry.rows.peekFirst().at<now-WINDOW_MS)entry.removeOld();
            }
            // Keep the complete approved prelude and append later samples until the post window closes.
            boolean reading=false;
            for(String row:rows.split("\n",-1)){
                if(!safe(plan,row))continue;
                if(row.startsWith("reading ")){
                    if(reading)continue;
                    reading=true;
                }
                if(trigger&&!entry.triggered&&(row.startsWith("kernel ")||row.startsWith("rom "))&&ANOMALY.matcher(row.toLowerCase(java.util.Locale.ROOT)).find()){
                    entry.triggered=true;
                    entry.captureEnd=Math.min(entry.captureEnd,now+WINDOW_MS);
                }
                entry.append(row,now,entry.triggered||plan.kind.equals("scan"));
                if(plan.kind.equals("meter")&&(row.equals("error changed")||row.equals("error rescan"))){
                    entry.complete();
                    return;
                }
            }
            if(plan.kind.equals("scan")&&entry.rows.isEmpty())entry.append("error empty",now,false);
            if(!entry.rows.isEmpty()&&(plan.kind.equals("discover")||plan.kind.equals("boot")||plan.kind.equals("scan")))entry.complete();
        }
    }

    private static boolean safe(AutoLogDetailPlan plan,String row){
        if(row.isEmpty()||row.length()>MAX_ROW||!AutoLogDetailPlan.safeRow(row))return false;
        int split=row.indexOf(' ');
        if(split<1)return false;
        String type=row.substring(0,split), value=row.substring(split+1);
        switch(type){
            case "node":
                return plan.kind.equals("scan")&&scanPath(plan.arg,value.substring(0,value.indexOf(' ')));
            case "reading":
                return plan.kind.equals("meter")&&plan.rule!=null&&value.startsWith(plan.rule.token+" ");
            case "path": return plan.kind.equals("discover")||plan.kind.equals("bundle");
            case "value":
                int end=value.indexOf(' ');
                if(end<1)return false;
                String path=value.substring(0,end);
                return ((plan.kind.equals("bundle")||plan.kind.equals("trigger"))&&
                    (path.equals("/sys/class/power_supply/battery/temp")||path.equals("/sys/class/power_supply/battery/current_now")))||
                    (plan.kind.equals("sensor")&&path.equals(plan.arg));
            case "error": return sensorPlan(plan)||(!value.equals("rescan")&&!value.equals("changed"));
            case "boot": return plan.kind.equals("boot")||plan.kind.equals("bundle");
            case "kernel": case "rom":
                return plan.kind.equals("logs")||plan.kind.equals("trigger")||plan.kind.equals("bundle");
            default: return false;
        }
    }

    private static boolean scanPath(String scope,String path){
        String actual=AutoLogSensorRule.scope(path);
        return actual!=null&&(scope.equals("all")||scope.equals(actual));
    }

    static byte[] outbound(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.state.equals("ready")||entry.rows.isEmpty())return null;
            try{
                JSONArray rows=new JSONArray();
                for(Row row:entry.rows)rows.put(row.text);
                byte[] data=new JSONObject().put("v",sensorPlan(entry.plan)?5:4).put("group",g).put("id",entry.plan.id).put("rows",rows)
                    .toString().getBytes(StandardCharsets.UTF_8);
                return data.length<=(entry.plan.kind.equals("scan")?MAX_SCAN_BYTES:MAX_PAYLOAD)?data:null;
            }catch(JSONException invalid){return null;}
        }
    }

    static void sent(Context c,String g,String id){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry!=null&&entry.plan.id.equals(id)&&entry.state.equals("ready")){
                entry.dropRows();entry.state="sent";
            }
        }
    }

    static String status(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            return entry==null?"none":entry.plan.id+"|"+entry.state;
        }
    }

    static String notice(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.open())return "";
            java.util.Locale locale=c.getResources().getConfiguration().getLocales().get(0);
            if(entry.state.equals("pending"))return QaLocale.text(locale,
                "상세 진단 요청 · 눌러서 확인하거나 거절","Diagnostic request · Tap to review or decline",
                "詳細診断の依頼 · タップして確認または拒否","详细诊断请求 · 点按审核或拒绝","詳細診斷請求 · 點按審核或拒絕",
                "Yêu cầu chẩn đoán · Nhấn để xem hoặc từ chối","Запрос диагностики · Проверить или отклонить");
            if(entry.state.equals("review"))return QaLocale.text(locale,
                "상세 진단 완료 · 전송 전 확인 필요","Diagnostics ready · Review before sending",
                "診断完了 · 送信前に確認","诊断已完成 · 发送前请审核","診斷已完成 · 傳送前請審核",
                "Đã chẩn đoán · Xem lại trước khi gửi","Диагностика готова · Проверьте перед отправкой");
            return QaLocale.text(locale,
                "확장 진단 상태 및 취소","Extended diagnostics status and cancel","拡張診断の状態とキャンセル",
                "扩展诊断状态和取消","擴充診斷狀態與取消","Trạng thái và huỷ chẩn đoán mở rộng",
                "Состояние и отмена расширенной диагностики");
        }
    }

    static void clear(Context c){
        synchronized(AutoLog.class){
            current=null;
            AutoLog.cancelDetail();
            AutoLog.prefs(c).edit().remove(SEEN).commit();
        }
    }

    static Snapshot snapshot(Context c,String g){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            return entry==null?null:new Snapshot(entry);
        }
    }

    static boolean approve(Context c,String g,String id,boolean review){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.plan.id.equals(id)||!entry.state.equals("pending"))return false;
            long now=SystemClock.elapsedRealtime();
            entry.since=(System.currentTimeMillis()+999)/1000;
            entry.captureEnd=Math.min(entry.deadline,now+entry.plan.minutes*60000L);
            entry.nextSample=now;
            entry.review=review;
            entry.state="approved";
            return true;
        }
    }

    static boolean discard(Context c,String g,String id){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.plan.id.equals(id)||!entry.open())return false;
            entry.state=entry.state.equals("pending")?"denied":"cancelled";
            entry.dropRows();
            AutoLog.cancelDetail();
            return true;
        }
    }

    static boolean confirmSend(Context c,String g,String id){
        synchronized(AutoLog.class){
            Entry entry=fresh(c,g);
            if(entry==null||!entry.plan.id.equals(id)||!entry.state.equals("review")||entry.rows.isEmpty())return false;
            entry.state="ready";
            return true;
        }
    }
}
