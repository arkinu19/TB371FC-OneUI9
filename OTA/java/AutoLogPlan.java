package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

/** Signed, declarative only. The app and the authenticated block service use the same parser. */
final class AutoLogPlan {
    public static final String DIAGNOSTIC_ISSUER="";
    static final String[] BASE="adapter_cc batt_mw batt_pct batt_status batt_temp_dc batt_ua batt_uv battery_dc battery_ma battery_mv battery_pct charge_disable charger_temp_dc chg_cp_err chg_hvdcp_err chg_io_err chg_pd_err chg_thermal cp_enable cp_status1 cp_status2 cp_switcher cp_temp_dc cp_ua cpu0_khz cpu4_khz cpu7_khz drop fcc_ua fv_uv gaps gpu_busy_pct gpu_hz hw_max_ua input_suspend k_avc k_io k_oom k_oops k_panic k_watchdog log_partial main_fcc_ua pd_active pd_max_ua pd_max_uv pd_min_uv plugged rom_anr rom_avc rom_crash rom_system rom_watchdog screen_on settled_ua thermal_icl_ua thermal_level thermal_state usb_max_ua usb_mw usb_online usb_present usb_type usb_ua usb_uv".split(" ");
    static final Map<String,Integer> GROUPS=new HashMap<>();
    static {
        for(String k:"usb_online usb_present usb_uv usb_ua usb_mw batt_uv batt_ua batt_mw batt_pct batt_status battery_pct battery_mv battery_ma plugged drop".split(" "))GROUPS.put(k,1);
        for(String k:"usb_type pd_active pd_min_uv pd_max_uv pd_max_ua usb_max_ua hw_max_ua settled_ua thermal_icl_ua adapter_cc charge_disable input_suspend fcc_ua fv_uv main_fcc_ua cp_enable cp_switcher cp_ua cp_status1 cp_status2".split(" "))GROUPS.put(k,2);
        for(String k:"batt_temp_dc cp_temp_dc charger_temp_dc thermal_level cpu0_khz cpu4_khz cpu7_khz gpu_hz gpu_busy_pct screen_on thermal_state battery_dc".split(" "))GROUPS.put(k,4);
        for(String k:"k_panic k_oops k_watchdog k_avc k_oom k_io".split(" "))GROUPS.put(k,8);
        for(String k:"rom_anr rom_crash rom_system rom_watchdog rom_avc".split(" "))GROUPS.put(k,16);
        for(String k:"chg_pd_err chg_hvdcp_err chg_cp_err chg_thermal chg_io_err".split(" "))GROUPS.put(k,32);
        GROUPS.put("log_partial",56);GROUPS.put("gaps",63);
    }
    private static final Set<String> POWER=new HashSet<>(Arrays.asList((
        "online present capacity voltage_now voltage_avg voltage_max voltage_min voltage_max_design voltage_min_design voltage_max_limit "+
        "current_now current_avg current_max current_max_limit input_current_now input_current_settled input_current_limit "+
        "input_voltage_limit input_suspend input_power_limit power_now power_avg charge_now charge_full charge_full_design "+
        "charge_counter charge_control_limit charge_control_limit_max charge_disable charging_enabled constant_charge_current "+
        "constant_charge_current_max constant_charge_voltage constant_charge_voltage_max temp temp_max temp_min charger_temp "+
        "connector_temp thermal_icl_limit hw_current_max pd_active pd_current_max pd_voltage_min pd_voltage_max "+
        "adapter_cc_mode cp_enable cp_switcher_en cp_isns cp_die_temp cp_status1 cp_status2 cp_ilim").split(" ")));
    static boolean powerAttribute(String name){return POWER.contains(name);}
    final String text,target,mode;
    final int upload,interval;
    final boolean delegated;
    final int revision,groups,charging,idle,percent,minimum,burst,duration,pre,post;
    final long issued,expires;
    final String[] sources=new String[16],keys=new String[8],ops=new String[8];
    final int[] limits=new int[8];
    static void require(boolean ok)throws IOException{if(!ok)throw new IOException("invalid diagnostic plan");}
    static int number(String s,int low,int high)throws IOException{
        require(s.matches("0|-?[1-9][0-9]{0,9}"));
        long n=Long.parseLong(s);require(n>=low&&n<=high);return (int)n;
    }
    static int sourceGroup(String source)throws IOException{
        String[] a=source.split(":",-1);
        if(a.length==3&&a[0].equals("power")){
            require(a[1].matches("usb|battery|main|bms|charge_pump_master|dc|parallel")&&powerAttribute(a[2]));
            return 2;
        }
        require(a.length==2);
        switch(a[0]){
            case "thermal":number(a[1],0,63);return 4;
            case "cpu":number(a[1],0,7);return 4;
            case "kernel":case "rom":
                require(a[1].matches("[a-z][a-z0-9_]{2,31}"));
                return a[0].equals("kernel")?8:16;
            default:throw new IOException("source");
        }
    }
    private AutoLogPlan(String wire,String body,String destination,long now,boolean delegated)throws IOException{
        text=wire;
        String[] lines=body.split("\n",-1),h=lines[0].split("\\|",-1);
        this.delegated=delegated;
        require(lines.length<=26&&(delegated?h.length==17&&h[0].equals("TBDIAG3"):h.length==14&&h[0].equals("TBDIAG2")));
        mode=delegated?h[15]:"tune";
        upload=delegated?number(h[14],300,10800):3600;
        interval=delegated?number(h[16],0,600):0;
        require(mode.matches("tune|focus|once|expand|reset|stop")&&(interval==0||interval>=5));
        target=h[1];
        require(!delegated||!target.equals("all"));
        require(target.matches("all|telemetry-[a-f0-9]{24}")&&target.equals(destination));
        revision=number(h[2],1,999999999);
        require(h[3].matches("[1-9][0-9]{0,9}")&&h[4].matches("[1-9][0-9]{0,9}"));
        issued=Long.parseLong(h[3]);expires=Long.parseLong(h[4]);
        require(issued<=now&&now<expires&&expires-issued<=86400);
        groups=number(h[5],1,63);charging=number(h[6],15,120);idle=number(h[7],60,600);
        percent=number(h[8],10,80);minimum=number(h[9],1000,30000);burst=number(h[10],5,30);
        duration=number(h[11],30,300);pre=number(h[12],0,300);post=number(h[13],10,300);
        boolean events=false;
        for(int i=1;i<lines.length-1;i++){
            String[] f=lines[i].split("\\|",-1);
            if(f[0].equals("S")){
                require(!events&&f.length==3);
                int slot=number(f[1],0,15);
                require(sources[slot]==null&&(groups&sourceGroup(f[2]))!=0);
                sources[slot]=f[2];
            }else{
                events=true;
                require(f[0].equals("E")&&f.length==5);
                int slot=number(f[1],0,7);
                require(keys[slot]==null&&f[3].matches("gt|ge|lt|le|eq"));
                if(f[2].startsWith("x"))require(sources[number(f[2].substring(1),0,15)]!=null);
                else require((GROUPS.getOrDefault(f[2],0)&groups)!=0);
                keys[slot]=f[2];ops[slot]=f[3];limits[slot]=number(f[4],-2147483647,2147483647);
            }
        }
    }
    static boolean isControl(String wire){
        return wire!=null&&(wire.startsWith("TBDIAGKEY1|")||wire.startsWith("TBDIAGKEY2|"));
    }
    static AutoLogPlan verify(String wire,String destination,long now)throws IOException{
        require(wire!=null&&wire.length()<=4096&&wire.endsWith("\n")&&wire.matches("[ -~\\n]+"));
        int i=wire.lastIndexOf('\n',wire.length()-2)+1;
        require(i>0);
        String body=wire.substring(0,i),sig=wire.substring(i,wire.length()-1);
        try{
            RSAPublicKey kernel=key(KernelPins.SPKI);
            RSAPublicKey signer=kernel;
            long first=0,last=Long.MAX_VALUE;
            boolean key2=wire.startsWith("TBDIAGKEY2|");
            boolean delegated=isControl(wire);
            if(delegated){
                RSAPublicKey diagnostic=diagnosticIssuer();
                if(key2){
                    require(diagnostic!=null&&!sameKey(diagnostic,kernel));
                    signer=diagnostic;
                }
                int line=body.indexOf('\n'),end=body.indexOf('\n',line+1);
                require(line>0&&end>line&&end<1536);
                check(signer,body.substring(0,line+1),body.substring(line+1,end));
                String[] parts=body.substring(0,line).split("\\|",-1);
                require(parts.length==4);
                RSAPublicKey leaf=key(parts[3]);
                require(!sameKey(leaf,kernel)&&!sameKey(leaf,diagnostic));
                require(parts[1].matches("[1-9][0-9]{0,9}")&&parts[2].matches("[1-9][0-9]{0,9}"));
                first=Long.parseLong(parts[1]);last=Long.parseLong(parts[2]);
                require(first<=now&&now<last&&last-first<=90L*86400);
                signer=leaf;
                body=body.substring(end+1);
                require(body.startsWith("TBDIAG3|"));
            }
            check(signer,body,sig);
            AutoLogPlan result=new AutoLogPlan(wire,body,destination,now,delegated);
            require(result.issued>=first&&result.expires<=last);
            return result;
        }catch(GeneralSecurityException|IllegalArgumentException invalid){throw new IOException("signature",invalid);}
    }
    private static RSAPublicKey diagnosticIssuer(){
        try{return key(DIAGNOSTIC_ISSUER);}
        catch(IOException|GeneralSecurityException|IllegalArgumentException invalid){return null;}
    }
    static RSAPublicKey key(String pin)throws IOException,GeneralSecurityException{
        PublicKey key=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pin)));
        require(key instanceof RSAPublicKey&&((RSAPublicKey)key).getModulus().bitLength()==3072);
        return (RSAPublicKey)key;
    }
    static boolean sameKey(RSAPublicKey first,RSAPublicKey second){
        return second!=null&&first.getModulus().equals(second.getModulus())
            &&first.getPublicExponent().equals(second.getPublicExponent());
    }
    static void check(PublicKey key,String body,String sig)throws IOException,GeneralSecurityException{
        byte[] bytes=Base64.getDecoder().decode(sig);
        require(Base64.getEncoder().encodeToString(bytes).equals(sig));
        Signature verifier=Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update(body.getBytes(StandardCharsets.US_ASCII));
        require(verifier.verify(bytes));
    }
    int matches(Map<String,Integer> sample){
        int bits=0;
        for(int i=0;i<keys.length;i++){
            if(keys[i]==null)continue;
            Integer v=sample.get(keys[i]);
            if(v==null)continue;
            int n=limits[i];
            boolean hit;
            switch(ops[i]){
                case "gt":hit=v>n;break;
                case "ge":hit=v>=n;break;
                case "lt":hit=v<n;break;
                case "le":hit=v<=n;break;
                default:hit=v==n;
            }
            if(hit)bits|=1<<i;
        }
        return bits;
    }
}
