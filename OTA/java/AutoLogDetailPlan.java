package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.interfaces.RSAPublicKey;
import java.util.*;
import java.util.regex.Pattern;

/** Only a KEY2 delegation can request a separately consented, one-off diagnostic. */
final class AutoLogDetailPlan {
    final String wire,id,kind,arg;
    final long issued,expires;
    final int minutes;
    final AutoLogSensorRule rule;
    private static final Pattern PATH=Pattern.compile("(?:/sys/class/thermal/thermal_zone(?:0|[1-9][0-9]?|1[01][0-9]|12[0-7])/temp|/sys/devices/system/cpu/cpu(?:[0-9]|1[0-5])/cpufreq/(?:scaling_cur_freq|scaling_min_freq|scaling_max_freq|cpuinfo_cur_freq)|/sys/class/power_supply/(?:usb|battery|main|bms|charge_pump_master|charge_pump_slave|dc|parallel|wireless|charger|ac|pc_port|usb_main|usb_pd|usbpd|cp_master|cp_slave|battery_main|battery_aux|pen|stylus|wls|pogo)(?:[-_]?[0-9]{1,2})?/(?:online|present|voltage_now|voltage_max|current_now|current_max|power_now|temp|capacity|input_current_limit|charge_counter|charge_full|constant_charge_current|constant_charge_voltage|usb_temp|connector_temp|charger_temp|pd_active|pd_current_max|pd_voltage_max|cp_enable|cp_isns|cp_die_temp))");
    private static final Set<String> TERMS=new HashSet<>(Arrays.asList("pen stylus wacom penfw activepen lenovopen touch touchscreen touchpanel input inputreader inputdispatcher goodix focaltech synaptics novatek nvt firmware fw flash update upgrade load download write read verify crc checksum i2c spi irq probe reset wifi wlan wlan0 cnss cnss2 wcnss qcacld ath11k ath10k wifinative wifivendorhal wificlientmodeimpl wifiservice scan connect disconnect association auth driver charge charging charger usb usbpd pd pps hvdcp smb5 smblib smb1398 battery batteryservice healthd thermal temperature overheat overtemp current voltage limit gpu kgsl adreno gmu drm dpu mdss surfaceflinger hwcomposer render fence display system kernel systemserver system_server watchdog am_anr am_crash anr crash panic oops bug ufs lockup bark bite reboot boot shutdown hang stuck stalled fatal error fail failed failure timeout timed out fault invalid mismatch reject rejected corrupt not found unavailable missing denied abort aborted overflow underflow retry retries failed_to unable to handle".split(" ")));
    static boolean path(String path){return path!=null&&path.length()<=128&&PATH.matcher(path).matches();}
    static boolean safeRow(String row){
        if(row==null||row.length()>200)return false;
        if(AutoLogSensorRule.row(row))return true;
        String[] p=row.split(" ",-1);
        if(p.length<2)return false;
        if(p[0].equals("error"))return p.length==2&&p[1].matches("denied|missing|unsupported|timeout|empty|invalid|unavailable|truncated");
        if(p[0].equals("path"))return p.length==2&&path(p[1]);
        if(p[0].equals("value"))return p.length==3&&path(p[1])&&p[2].matches("-?[0-9]{1,10}")&&Math.abs(Long.parseLong(p[2]))<=2147483647L;
        if(p.length>25||!p[0].matches("kernel|rom|boot")||!p[1].matches("[A-Za-z0-9_]+:?"))return false;
        for(int i=1;i<p.length;i++){
            String token=i==1?p[i].replace(":",""):p[i];
            if(!token.matches("[A-Za-z0-9_]+")||!TERMS.contains(token.toLowerCase(Locale.ROOT)))return false;
        }
        return true;
    }
    private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("detail");}
    private AutoLogDetailPlan(String text,String[] parts,String channel,long now)throws IOException{
        wire=text;
        require(parts.length==8&&(parts[0].equals("TBDIAG4")||parts[0].equals("TBDIAG5"))&&parts[1].matches("telemetry-[0-9a-f]{24}")&&parts[1].equals(channel));
        id=parts[2];
        require(id.matches("[0-9a-f]{32}")&&parts[3].matches("[1-9][0-9]{0,9}")&&parts[4].matches("[1-9][0-9]{0,9}")
            &&parts[5].matches("[1-9][0-9]?"));
        issued=Long.parseLong(parts[3]);expires=Long.parseLong(parts[4]);minutes=Integer.parseInt(parts[5]);
        require(minutes<=60&&expires-issued==3600L+minutes*60L&&issued<=now&&now<expires);
        kind=parts[6];arg=parts[7];
        if(parts[0].equals("TBDIAG5")){
            require(kind.equals("scan")||kind.equals("meter"));
            rule=kind.equals("meter")?AutoLogSensorRule.parse(arg):null;
            if(rule==null)require(AutoLogSensorRule.scopeName(arg));
            else require(rule.seconds<=minutes*60);
            return;
        }
        rule=null;
        if(kind.equals("sensor"))require(path(arg));
        else if(kind.equals("logs")||kind.equals("trigger"))require(arg.matches("pen|touch|wifi|charge|gpu|system|all"));
        else require(kind.matches("discover|boot|bundle")&&arg.equals("all"));
    }
    static AutoLogDetailPlan verify(String wire,String channel,long now)throws IOException{
        require(wire!=null&&wire.length()<=4096&&wire.matches("[ -~\\n]+"));
        String[] rows=wire.split("\n",-1);
        require(rows.length==5&&rows[4].isEmpty()&&rows[0].length()+rows[1].length()+2<=1536);
        try{
            String[] cert=rows[0].split("\\|",-1);
            require(cert.length==4&&cert[0].equals("TBDIAGKEY2")
                &&cert[1].matches("[1-9][0-9]{0,9}")&&cert[2].matches("[1-9][0-9]{0,9}"));
            RSAPublicKey issuer=AutoLogPlan.key(AutoLogPlan.DIAGNOSTIC_ISSUER);
            RSAPublicKey kernel=AutoLogPlan.key(KernelPins.SPKI);
            require(!AutoLogPlan.sameKey(issuer,kernel));
            AutoLogPlan.check(issuer,rows[0]+"\n",rows[1]);
            RSAPublicKey leaf=AutoLogPlan.key(cert[3]);
            require(!AutoLogPlan.sameKey(leaf,issuer)&&!AutoLogPlan.sameKey(leaf,kernel));
            AutoLogPlan.check(leaf,rows[2]+"\n",rows[3]);
            AutoLogDetailPlan plan=new AutoLogDetailPlan(wire,rows[2].split("\\|",-1),channel,now);
            long start=Long.parseLong(cert[1]),end=Long.parseLong(cert[2]);
            require(start<=plan.issued&&plan.expires<=end&&end-start<=90L*86400);
            return plan;
        }catch(GeneralSecurityException|IllegalArgumentException bad){throw new IOException("detail signature",bad);}
    }
}
