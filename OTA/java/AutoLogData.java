package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** Privacy boundary. No remotely supplied paths, tag text, shell commands or free-form values. */
final class AutoLogData {
    static final long HOUR=3600000L, DAY=24*HOUR;
    static final String[] GROUPS={
        "usb_online usb_present usb_uv usb_ua usb_mw batt_uv batt_ua batt_mw batt_pct batt_status battery_pct battery_mv battery_ma plugged drop",
        "usb_type pd_active pd_min_uv pd_max_uv pd_max_ua usb_max_ua hw_max_ua settled_ua thermal_icl_ua adapter_cc charge_disable input_suspend fcc_ua fv_uv main_fcc_ua cp_enable cp_switcher cp_ua cp_status1 cp_status2",
        "batt_temp_dc cp_temp_dc charger_temp_dc thermal_level cpu0_khz cpu4_khz cpu7_khz gpu_hz gpu_busy_pct screen_on thermal_state battery_dc",
        "k_panic k_oops k_watchdog k_avc k_oom k_io",
        "rom_anr rom_crash rom_system rom_watchdog rom_avc",
        "chg_pd_err chg_hvdcp_err chg_cp_err chg_thermal chg_io_err"
    };
    static final Map<String,Integer> KEYS=new HashMap<>();
    static {
        for(int i=0;i<GROUPS.length;i++)for(String key:GROUPS[i].split(" "))KEYS.put(key,1<<i);
        KEYS.put("log_partial",56);KEYS.put("gaps",63);
        // Not part of AutoLogPlan.BASE: its order defines the capability bits read by the relay.
        KEYS.put("k_err",8);KEYS.put("rom_native",16);KEYS.put("log_blind",56);
        KEYS.put("k_avc_ok",8);KEYS.put("k_note",8);KEYS.put("k_voice",8);KEYS.put("rom_avc_ok",16);
        for(int i=0;i<16;i++)KEYS.put("x"+i,63);
        for(int i=0;i<4;i++)KEYS.put("therm"+i,4);
        for(int i=0;i<5;i++)KEYS.put("cap"+i,63);
        KEYS.put("cpumask",4);KEYS.put("supplymask",2);KEYS.put("xmask",63);
        KEYS.put("event",63);KEYS.put("phase",63);KEYS.put("scope",63);
    }
    static final class Policy {
        final int revision,groups,charging,idle,percent,minimum,burst,duration;
        Policy(){this(0,63,20,180,30,3000,10,120);}
        Policy(int rev,int mask,int speed,int slow,int pct,int mw,int fast,int time){
            revision=rev;groups=mask;charging=speed;idle=slow;percent=pct;minimum=mw;burst=fast;duration=time;
        }
        String json(){
            return "{\"v\":1,\"revision\":"+revision+",\"groups\":"+groups+",\"charging_s\":"+charging+
                ",\"idle_s\":"+idle+",\"drop_pct\":"+percent+",\"drop_mw\":"+minimum+
                ",\"burst_s\":"+burst+",\"burst_duration_s\":"+duration+"}";
        }
        private static int get(Map<String,Integer> data,String key,int min,int max)throws IOException{
            Integer n=data.get(key);
            if(n==null||n<min||n>max)throw new IOException("range");
            return n;
        }
        static Policy parse(String text)throws IOException{
            if(text==null||text.length()>2048)throw new IOException("size");
            text=text.trim();
            if(!text.startsWith("{")||!text.endsWith("}"))throw new IOException("object");
            Map<String,Integer> map=new HashMap<>();
            for(String entry:text.substring(1,text.length()-1).split(",",-1)){
                String[] pair=entry.trim().split(":",-1);
                if(pair.length!=2||!pair[0].trim().matches("\"[a-z_]+\"")||!pair[1].trim().matches("0|[1-9][0-9]{0,8}"))
                    throw new IOException("format");
                if(map.put(pair[0].trim().replace("\"",""),Integer.valueOf(pair[1].trim()))!=null)throw new IOException("duplicate");
            }
            if(map.size()!=9||get(map,"v",1,1)!=1)throw new IOException("schema");
            return new Policy(get(map,"revision",1,999999999),get(map,"groups",1,63),
                get(map,"charging_s",15,120),get(map,"idle_s",60,600),get(map,"drop_pct",10,80),
                get(map,"drop_mw",1000,30000),get(map,"burst_s",5,30),get(map,"burst_duration_s",30,300));
        }
    }
    static void add(Map<String,Integer> values,int groups,String key,long value){
        if((KEYS.getOrDefault(key,0)&groups)!=0&&value>=-2147483647L&&value<=2147483647L)values.put(key,(int)value);
    }
    /** For a relay that does not know the 091 counters yet. A voice failure stays an error, the other three are left out. */
    static void older(Map<String,Integer> values){
        Integer voice=values.remove("k_voice");
        if(voice!=null)add(values,8,"k_err",(long)voice+values.getOrDefault("k_err",0));
        values.remove("k_avc_ok");values.remove("k_note");values.remove("rom_avc_ok");
    }
    static Map<String,Integer> parse(String raw,int groups)throws IOException{
        Map<String,Integer> values=new TreeMap<>();
        if(raw==null||raw.length()>4096)throw new IOException("size");
        if(raw.isEmpty())return values;
        for(String pair:raw.split(",",-1)){
            String[] p=pair.split("=",-1);
            if(p.length!=2||!KEYS.containsKey(p[0])||!p[1].matches("-?[0-9]{1,10}")||values.containsKey(p[0]))
                throw new IOException("metric");
            add(values,groups,p[0],Long.parseLong(p[1]));
            if(!values.containsKey(p[0]))throw new IOException("range");
        }
        return values;
    }
    static String encode(Map<String,Integer> values)throws IOException{
        StringBuilder out=new StringBuilder();
        for(Map.Entry<String,Integer> e:values.entrySet()){
            if(!KEYS.containsKey(e.getKey())||e.getValue()==null||e.getValue()==Integer.MIN_VALUE)throw new IOException("field");
            if(out.length()>0)out.append(',');
            out.append(e.getKey()).append('=').append(e.getValue());
        }
        if(out.length()==0)throw new IOException("empty");
        return out.toString();
    }
    static final class Drop {
        int peak;
        long peakAt,burstUntil;
        int observe(Policy p,Map<String,Integer> values,boolean plugged,long elapsed){
            Integer mw=values.get("usb_mw");
            if(!plugged){peak=0;burstUntil=0;return p.idle;}
            if(mw!=null&&mw>=0){
                if(elapsed-peakAt>120000||mw>=peak){peak=mw;peakAt=elapsed;}
                if(peak-mw>=p.minimum && (long)(peak-mw)*100>=(long)p.percent*peak){
                    values.put("drop",1);
                    burstUntil=elapsed+p.duration*1000L;
                    peak=mw;peakAt=elapsed;
                }
            }
            return elapsed<burstUntil?Math.min(p.burst,p.charging):p.charging;
        }
    }
    static int build(String uname){
        if(uname==null)return 0;
        java.util.regex.Matcher m=Pattern.compile("^#([0-9]{1,6})\\s").matcher(uname);
        return m.find()?Integer.parseInt(m.group(1)):0;
    }
    static String channel(String group){
        if(!group.matches("[a-f0-9]{16}"))return "";
        try{
            byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(group.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            StringBuilder name=new StringBuilder("telemetry-");
            for(int i=0;i<12;i++)name.append(String.format(Locale.ROOT,"%02x",hash[i]&255));
            return name.toString();
        }catch(Exception unavailable){return "";}
    }
    static long time(long wall,long elapsed,int boot,long now,long uptime,int current){
        return wall>0&&elapsed>=0&&boot>=0&&current==boot&&uptime>=elapsed?wall+(uptime-elapsed):now;
    }
    static long nextDue(long due,long now){
        return due>0&&due<=now&&now-due<HOUR ? due+HOUR : now+HOUR;
    }
    static long cursor(long since,long sec,boolean collected){
        if(since>sec+1)return sec+1;
        return collected?Math.max(sec,since):since;
    }
    static String random(){return UUID.randomUUID().toString().replace("-","");}
}
