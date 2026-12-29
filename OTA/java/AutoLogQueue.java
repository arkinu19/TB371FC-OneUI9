package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.idm.fotaagent.enabler.ui.userinit.AutoLogData.*;

/** All calls serialized by AutoLog. Files live under noBackupFilesDir, never on shared storage. */
final class AutoLogQueue {
    final File dir;
    final String group;
    private String lastFile="";
    String lastReady(){return lastFile.replace(".part",".ready");}
    private static final String FORMAT="[0-9]{10}-[a-f0-9]{16}-[a-f0-9]{32}-[0-9]{1,6}-[0-9]{1,9}-[0-9]{1,9}-[0-9]{1,10}\\.(part|ready)";
    AutoLogQueue(File folder,String group){
        dir=folder;this.group=group;
    }
    static void clear(File folder){
        File[] files=folder.listFiles();
        if(files!=null)for(File file:files)if(file.isFile())file.delete();
    }
    List<File> entries(long now){
        List<File> result=new ArrayList<>();
        File[] files=dir.listFiles();
        if(files==null)return result;
        for(File file:files){
            String name=file.getName();
            if(!file.isFile())continue;
            if(name.startsWith("hold-")){
                if(!name.matches(HOLD)||!name.startsWith("hold-"+group+"-")||
                    now-Long.parseLong(name.substring(22,35))>=DAY)file.delete();
                continue;
            }
            if(!name.matches(FORMAT)||!name.substring(11,27).equals(group)||file.length()>470000L){
                file.delete();continue;
            }
            long age=now-Long.parseLong(name.substring(0,10))*1000L;
            if(age<0||age>=DAY){file.delete();continue;}
            result.add(file);
        }
        Collections.sort(result);
        while(result.size()>48)result.remove(0).delete();
        return result;
    }
    private static void seal(File f)throws IOException{
        if(!f.renameTo(new File(f.getParentFile(),f.getName().replace(".part",".ready"))))throw new IOException("queue");
    }
    void finish(long now)throws IOException{
        for(File file:entries(now))if(file.getName().endsWith(".part"))seal(file);
    }
    int pending(long now){
        int count=0;
        for(File file:entries(now))if(file.getName().endsWith(".ready"))count++;
        return count;
    }
    // A stuck older receipt must not prevent this hour's report.
    List<File> outbound(long now){
        List<File> files=entries(now);
        files.removeIf(f->!f.getName().endsWith(".ready"));
        if(files.size()>1){
            File current=new File(dir,lastReady());
            if(!lastFile.isEmpty()&&files.remove(current))files.add(0,current);
            else files.add(0,files.remove(files.size()-1));
        }
        return files.subList(0,Math.min(6,files.size()));
    }
    File next(long now){
        for(File file:entries(now))if(file.getName().endsWith(".ready"))return file;
        return null;
    }
    // Pending context survives process restarts. Hold only the trailing pre-event window,
    // including across an hourly upload boundary. A row is sent once, never replayed as a second clip.
    private static final String HOLD="hold-[a-f0-9]{16}-[0-9]{13}-[0-9]{1,6}-[0-9]{1,9}-[0-9]{1,9}-[0-9]{1,10}-[012]";
    void record(long now,int build,int policy,int rom,int app,Map<String,Integer> fields,int pre)throws IOException{
        record(now,build,policy,rom,app,fields,pre,null);
    }
    // Paired rows share the same chronological position, even across a process restart.
    void record(long now,int build,int policy,int rom,int app,Map<String,Integer> fields,int pre,
                Map<String,Integer> apex)throws IOException{
        if(!group.matches("[a-f0-9]{16}")||pre<0||pre>300||(!dir.isDirectory()&&!dir.mkdirs()))throw new IOException("window");
        String suffix="-"+build+"-"+policy+"-"+rom+"-"+app+"-"+fields.getOrDefault("scope",0);
        boolean triggered=fields.getOrDefault("phase",0)==2;
        boolean focus=triggered||fields.getOrDefault("phase",0)==3;
        release(now,suffix,focus,triggered,pre);
        boolean paired=apex!=null&&!apex.isEmpty();
        if(pre==0||focus){
            append(now,build,policy,rom,app,fields);
            if(paired)append(now,build,policy,rom,app,apex);
            return;
        }
        File hold=new File(dir,"hold-"+group+"-"+now+suffix);
        if(!hold.getName().matches(HOLD))throw new IOException("header");
        String rows=encode(fields)+(paired?"\n"+encode(apex):"");
        try(FileOutputStream out=new FileOutputStream(hold)){
            out.write(rows.getBytes(StandardCharsets.US_ASCII));
            if(paired)out.getFD().sync();
        }
    }
    void closePeriod(long now)throws IOException{
        // Even a five-minute upload period with a five-minute history must produce a report.
        if(entries(now).stream().anyMatch(f->f.getName().endsWith(".part")))finish(now);
        else endPlan(now);
    }
    void endPlan(long now)throws IOException{
        if(dir.isDirectory())release(now,"",true,false,0);
        finish(now);
    }
    private void release(long now,String suffix,boolean focus,boolean triggered,int pre)throws IOException{
        File[] pending=dir.listFiles(f->f.getName().matches(HOLD));
        if(pending==null)throw new IOException("window");
        Arrays.sort(pending);
        int left=pending.length;
        for(File f:pending){
            String name=f.getName();
            String[] h=name.split("-");
            long time=Long.parseLong(h[2]);
            long age=now-time;
            if(!h[1].equals(group)||age<0||age>=DAY||f.length()>8193){f.delete();continue;}
            boolean nearby=name.endsWith(suffix)&&age<=pre*1000L;
            if(!focus&&nearby&&left<61)continue;
            Map<String,Integer> row,paired;
            try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.US_ASCII))){
                row=parse(r.readLine(),63);
                String next=r.readLine();
                paired=next==null?Collections.emptyMap():parse(next,16);
            }catch(IOException bad){f.delete();continue;}
            if(triggered&&nearby)row.put("phase",1);
            if(!row.isEmpty())append(time,Integer.parseInt(h[3]),Integer.parseInt(h[4]),Integer.parseInt(h[5]),Integer.parseInt(h[6]),row);
            if(!paired.isEmpty())append(time,Integer.parseInt(h[3]),Integer.parseInt(h[4]),Integer.parseInt(h[5]),Integer.parseInt(h[6]),paired);
            if(!f.delete())throw new IOException("window");
            left--;
        }
    }
    void append(long now,int build,int policy,int rom,int app,Map<String,Integer> fields)throws IOException{
        if(!group.matches("[a-f0-9]{16}")||(!dir.isDirectory()&&!dir.mkdirs()))throw new IOException("session");
        String suffix="-"+build+"-"+policy+"-"+rom+"-"+app+".part";
        long second=now/1000;
        File active=null;
        for(File file:entries(now)){
            if(!file.getName().endsWith(".part"))continue;
            if(file.getName().endsWith(suffix)&&file.length()<315000&&active==null)active=file;
            else seal(file);
        }
        if(active==null){
            active=new File(dir,second+"-"+group+"-"+random()+suffix);
            if(!active.getName().matches(FORMAT))throw new IOException("time");
        }
        // Reserve a second row per sample for legacy cause records.
        int lines=0;
        if(active.exists()){
            try(BufferedInputStream in=new BufferedInputStream(new FileInputStream(active))){
                byte[] b=new byte[8192];int n;
                while((n=in.read(b))>0)for(int i=0;i<n;i++)if(b[i]=='\n')lines++;
            }
        }
        String row=second+" "+encode(fields)+"\n";
        byte[] rowBytes=row.getBytes(StandardCharsets.US_ASCII);
        if(lines>=(app>=900000135?240:480)||(active.exists()&&active.length()>0&&active.length()+rowBytes.length>315000)){
            seal(active);
            active=new File(dir,second+"-"+group+"-"+random()+suffix);
        }
        lastFile=active.getName();
        try(FileOutputStream out=new FileOutputStream(active,true)){out.write(rowBytes);}
    }
    static final class Packet {
        final String id;
        final byte[] data;
        Packet(String id,byte[] data){this.id=id;this.data=data;}
    }
    interface PacketSender {
        boolean send(Packet packet)throws Exception;
    }
    static final class SendResult {
        final boolean delivered;
        final int compat;
        SendResult(boolean delivered,int compat){this.delivered=delivered;this.compat=compat;}
    }
    private static boolean isCompatRefusal(IOException refused){
        String code=String.valueOf(refused.getMessage());
        return code.equals("http_400")||code.equals("http_409");
    }
    SendResult sendWithCompat(File file,Packet initial,int compat,PacketSender sender)throws Exception{
        Packet current=compat==COMPAT_CURRENT?initial:read(file,compat);
        try{
            return new SendResult(sender.send(current),compat);
        }catch(IOException refused){
            if(!isCompatRefusal(refused))throw refused;
            Packet last=current;
            for(int next=compat+1;next<=COMPAT_PRE091;next++){
                Packet downgraded;
                try{downgraded=read(file,next);}catch(IOException empty){throw refused;}
                if(Arrays.equals(last.data,downgraded.data))continue;
                last=downgraded;
                try{
                    return new SendResult(sender.send(downgraded),next);
                }catch(IOException again){
                    refused=again;
                    if(!isCompatRefusal(again))throw again;
                }
            }
            throw refused;
        }
    }
    private static void appendSample(StringBuilder rows,long dt,Map<String,Integer> values){
        rows.append('[').append(dt).append(",{");
        int pos=0;
        for(Map.Entry<String,Integer> entry:values.entrySet()){
            if(pos++>0)rows.append(',');
            rows.append('"').append(entry.getKey()).append("\":").append(entry.getValue());
        }
        rows.append("}]");
    }
    Packet read(File file)throws IOException{return read(file,COMPAT_CURRENT);}
    Packet read(File file,boolean older)throws IOException{return read(file,older?COMPAT_PRE091:COMPAT_CURRENT);}
    Packet read(File file,int compat)throws IOException{
        if(compat<COMPAT_CURRENT||compat>COMPAT_PRE091)throw new IOException("compat");
        if(!file.getParentFile().equals(dir)||!file.getName().matches(FORMAT)||!file.getName().endsWith(".ready")
            ||file.length()>470000L)throw new IOException("batch");
        String[] h=file.getName().replace(".ready","").split("-");
        if(!group.equals(h[1]))throw new IOException("session");
        long start=Long.parseLong(h[0]),span=0;
        int size=0;
        StringBuilder rows=new StringBuilder();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(file),StandardCharsets.US_ASCII))){
            for(String line;(line=reader.readLine())!=null;){
                if(line.length()<12||line.length()>4120||line.charAt(10)!=' '||!line.substring(0,10).matches("[0-9]{10}"))continue;
                long dt=Long.parseLong(line.substring(0,10))-start;
                if(dt<span||dt>=86400)continue;
                Map<String,Integer> values;
                try{values=parse(line.substring(11),63);}catch(IOException invalid){continue;}
                if(compat!=COMPAT_CURRENT){
                    Map<String,Integer> causes=AutoLogData.legacyRom(values,compat);
                    AutoLogData.compat(values,compat);
                    if(!causes.isEmpty()){
                        // Distinguish a standalone cause from a cause paired with an ordinary
                        // sample at the same second, including signed scope 1 and 2 samples.
                        causes.put("x13",values.isEmpty()?0:1);
                        if(++size>480)throw new IOException("rows");
                        if(size>1)rows.append(',');
                        appendSample(rows,dt,causes);
                        span=dt;
                    }
                }
                if(values.isEmpty())continue;
                if(++size>480)throw new IOException("rows");
                if(size>1)rows.append(',');
                appendSample(rows,dt,values);
                span=dt;
            }
        }
        if(size==0)throw new IOException("empty");
        String body="{\"v\":1,\"id\":\""+h[2]+"\",\"group\":\""+group+"\",\"rom\":"+h[5]+
            ",\"app\":"+h[6]+",\"build\":"+h[3]+",\"policy\":"+h[4]+",\"span_s\":"+span+",\"samples\":["+rows+"]}";
        byte[] bytes=body.getBytes(StandardCharsets.US_ASCII);
        if(bytes.length>524288)throw new IOException("size");
        return new Packet(h[2],bytes);
    }
}
