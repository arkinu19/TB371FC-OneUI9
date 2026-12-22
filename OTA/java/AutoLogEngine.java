package com.idm.fotaagent.enabler.ui.userinit;

import java.util.*;
import static com.idm.fotaagent.enabler.ui.userinit.AutoLogData.*;

/** Local state belongs to one consent session and one immutable signed revision. */
final class AutoLogEngine {
    final AutoLogPlan plan;
    final Policy policy;
    final int pre,post;
    final String identity;
    final boolean events;
    boolean protect;
    static boolean guard(int percent,int temperature,int thermal){
        return (percent>=0&&percent<=15)||temperature>=450||thermal>=3;
    }
    long period(){
        long desired=(plan==null||once())?HOUR:plan.upload*1000L;
        return protect?Math.max(HOUR,desired):desired;
    }
    boolean once(){return plan!=null&&plan.mode.equals("once");}
    boolean intense(){return plan!=null&&(plan.mode.equals("focus")||plan.mode.equals("once"))&&!protect;}
    int interval(boolean plugged){
        if(protect)return Math.max(180,plan!=null&&plan.interval>0?plan.interval:plugged?policy.charging:policy.idle);
        if(plan!=null&&plan.interval!=0)return plan.interval;
        if(intense())return policy.burst;
        return plugged?policy.charging:policy.idle;
    }
    private final Drop drops=new Drop();
    private int asserted,slots;
    private final int[] supported=new int[5];
    private long rediscover,until;

    static int scope(AutoLogPlan plan){return plan==null?0:plan.target.equals("all")?1:2;}
    static String identity(AutoLogPlan plan){return (plan!=null&&plan.delegated?"r":String.valueOf(scope(plan)))+":"+(plan==null?0:plan.revision);}
    AutoLogEngine(AutoLogPlan plan){this(plan,63,true);}
    AutoLogEngine(AutoLogPlan plan,int allowed,boolean events){
        if(allowed<1||allowed>63)throw new IllegalArgumentException("scope");
        this.events=events;
        this.plan=plan;
        this.identity=identity(plan);
        policy=plan==null?new Policy(0,allowed,20,180,30,3000,10,120):new Policy(plan.revision,plan.groups,plan.charging,plan.idle,
            plan.percent,plan.minimum,plan.burst,plan.duration);
        pre=!events||once()?0:plan==null?240:plan.pre;
        post=plan==null?120:plan.post;
    }
    boolean discover(long now){return now>=rediscover;}
    int available(){
        int count=Integer.bitCount(slots);
        for(int n:supported)count+=Integer.bitCount(n);
        return count;
    }
    private void capability(Map<String,Integer> values,boolean scan,long now){
        boolean changed=false;
        for(int i=0;i<AutoLogPlan.BASE.length;i++){
            String k=AutoLogPlan.BASE[i];
            if(!values.containsKey(k)||k.equals("gaps")||k.equals("drop")||k.equals("log_partial"))continue;
            int bit=1<<(i%16);
            if((supported[i/16]&bit)==0){supported[i/16]|=bit;changed=true;}
        }
        for(int i=0;i<16;i++)if(values.containsKey("x"+i))slots|=1<<i;
        if(scan||changed)for(int i=0;i<5;i++)values.put("cap"+i,supported[i]);
        if(scan){
            boolean complete=((policy.groups&4)==0||values.containsKey("therm3"))
                &&((policy.groups&2)==0||values.containsKey("supplymask"));
            rediscover=now+(complete?HOUR:300000L);
        }
    }
    private long lastLogAttempt;
    int mask(long now,long sec,long since){
        boolean fast=!protect&&(focused(now)||intense()||(plan!=null&&plan.interval>0&&plan.interval<60));
        if(since>sec||(!fast&&(sec-since<60||now-lastLogAttempt<60000)))return policy.groups&7;
        if((policy.groups&56)!=0)lastLogAttempt=now;
        return policy.groups;
    }
    static boolean collected(int mask,Map<String,Integer> values){
        // An unreadable group was still attempted. Do not hold back the others.
        mask&=~values.getOrDefault("log_blind",0)|7;
        return values.containsKey("log_partial")&&(values.containsKey("log_blind")||(mask&56)!=0)&&
            ((mask&8)==0||values.containsKey("k_panic"))&&
            ((mask&16)==0||values.containsKey("rom_anr"))&&
            ((mask&32)==0||values.containsKey("chg_pd_err"));
    }
    void restore(long now,long end){
        if(end>now&&end-now<=300000)until=end;
    }
    boolean focused(long now){return until>0&&now<=until;}
    long focusedUntil(){return until;}
    int observe(Map<String,Integer> values,boolean plugged,long now,boolean scan){
        int delay=interval(plugged);
        if(!events||protect||once()){
            until=0;drops.peak=0;drops.burstUntil=0;
            capability(values,scan,now);
            values.put("scope",scope(plan));
            return delay;
        }
        drops.observe(policy,values,plugged,now);
        int current=plan==null?0:plan.matches(values);
        // Do not re-arm a persistent condition on a sample where the metric was not measured.
        int rising=current&~asserted;
        if(plan!=null){
            for(int i=0;i<plan.keys.length;i++){
                String key=plan.keys[i];
                if(key!=null&&values.containsKey(key))asserted=(asserted&~(1<<i))|(current&(1<<i));
            }
        }
        if(values.getOrDefault("drop",0)==1)rising|=256;
        // Local fallback for repeated errors applies only with event consent.
        boolean repeated=false;
        if(plan==null){
            for(String key:new String[]{"k_panic","k_oops","k_io","k_watchdog","rom_native","rom_crash","rom_anr","rom_watchdog","chg_pd_err","chg_cp_err"}){
                if(values.getOrDefault(key,0)>=2){repeated=true;break;}
            }
        }
        if(repeated&&now>=until){
            values.put("phase",2);
            until=now+post*1000L;
        }
        if(rising!=0){
            values.put("event",rising);values.put("phase",2);
            until=Math.max(until,now+1000L*((rising&256)!=0?Math.max(post,policy.duration):post));
        }else if(focused(now)&&!values.containsKey("phase"))values.put("phase",3);
        if(now<until)delay=Math.min(delay,Math.min(policy.burst,Math.max(5,(int)((until-now)/2000))));
        capability(values,scan,now);
        values.put("scope",scope(plan));
        return delay;
    }
}
