package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.regex.Pattern;

/** Fixed measurement namespaces with typed driver attributes. Never a file API or expression evaluator. */
final class AutoLogSensorRule {
    static final String[] TYPES={"V mV uV","A mA uA","W mW uW","C mC","Hz kHz MHz","uWh Wh","uAh Ah","uJ J","Pa","rpm","%","state","ms","count","raw"};
    private static final String[][] TABLE={
        {"hwmon","mC","/sys/class/hwmon/hwmon[0-9]{1,3}/temp[0-9]{1,3}_(?:input|average)"},
        {"hwmon","rpm","/sys/class/hwmon/hwmon[0-9]{1,3}/fan[0-9]{1,3}_(?:input|average)"},
        {"hwmon","mV","/sys/class/hwmon/hwmon[0-9]{1,3}/in[0-9]{1,3}_(?:input|average)"},
        {"hwmon","mV","/sys/class/hwmon/hwmon[0-9]{1,3}/voltage[0-9]{1,3}_(?:input|average)"},
        {"hwmon","mA","/sys/class/hwmon/hwmon[0-9]{1,3}/curr[0-9]{1,3}_(?:input|average)"},
        {"hwmon","uW","/sys/class/hwmon/hwmon[0-9]{1,3}/power[0-9]{1,3}_(?:input|average)"},
        {"hwmon","uJ","/sys/class/hwmon/hwmon[0-9]{1,3}/energy[0-9]{1,3}_(?:input|average)"},
        {"hwmon","raw","/sys/class/hwmon/hwmon[0-9]{1,3}/humidity[0-9]{1,3}_(?:input|average)"},
        {"hwmon","Hz","/sys/class/hwmon/hwmon[0-9]{1,3}/freq[0-9]{1,3}_(?:input|average)"},
        {"hwmon","Pa","/sys/class/hwmon/hwmon[0-9]{1,3}/pressure[0-9]{1,3}_(?:input|average)"},
        {"hwmon","raw","/sys/class/hwmon/hwmon[0-9]{1,3}/[a-z][a-z_]{1,21}[0-9]{1,3}_(?:input|average)"},
        {"hwmon","state","/sys/class/hwmon/hwmon[0-9]{1,3}/[a-z][a-z_]{1,21}[0-9]{1,3}_(?:alarm|fault)"},
        {"thermal","mC","/sys/class/thermal/thermal_zone[0-9]{1,3}/temp"},
        {"cpu","kHz","/sys/devices/system/cpu/cpu[0-9]{1,3}/cpufreq/(?:scaling|cpuinfo)_(?:cur|min|max)_freq"},
        {"devfreq","Hz","/sys/class/devfreq/(?:[0-9a-f]{4,12}[.])?(?:kgsl-3d0|gpu|gmu|memlat|ddr|gpu-ddr|kgsl-busmon|gpu-bw|ddr-bw)[0-9]{0,2}/(?:cur|min|max)_freq"},
        {"power","uV","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?voltage_(?:now|avg|max|min|full|counter|limit|full_design)"},
        {"power","uA","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?current_(?:now|avg|max|min|full|counter|limit|full_design)"},
        {"power","uW","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?power_(?:now|avg|max|min|full|counter|limit|full_design)"},
        {"power","uWh","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?energy_(?:now|avg|max|min|full|counter|limit|full_design)"},
        {"power","uAh","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?charge_(?:now|avg|max|min|full|counter|limit|full_design)"},
        {"power","%","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/capacity"},
        {"power","state","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?(?:online|present|active|connected)"},
        {"power","raw","/sys/class/power_supply/[A-Za-z][A-Za-z0-9_-]{0,31}/(?:[a-z][a-z0-9_]{0,19}_)?(?:temp|temperature|temp_now|resistance|cycle_count|voltage|current|power|temp_max|temp_min)"},
    };
    private static final Pattern PRIVATE=Pattern.compile("(?:serial|imei|imsi|uuid|address|account|password|secret|token|key|macaddr|camera|audio|sound|microphone|mic_|light|prox|biomet|finger|face|pulse|heart|health|body|blood|motion|accel|gyro|location|gps|uv_index|[0-9]{13})|serial|identifier|imei|imsi|uuid|macaddr|bluetooth|credential|address|account|password|secret|token|finger|biomet|pulse|heart|blood|oxygen|spo2|ecg|ppg|body|health|iris|face|camera|video|sound|audio|microphone|speaker|headset|light|lumin|lux|optical|proxim|ambient|motion|accel|gyro|magnet|compass|orientation|position|stepcount|location|gps|gesture|touch|vibrat|movement|pedometer|(?:^|[/_.-])(?:id|uid|gid|pid|sid|sn|hid|mac|bt|mic|als|imu|uv|ir|hr|rgb|proximity|step|tilt|hall|nfc|mag|capid|chipid|deviceid|hwid|model)(?:[0-9_./-]|$)",Pattern.CASE_INSENSITIVE);
    private static final Pattern[] ROUTES=new Pattern[TABLE.length];
    static {for(int i=0;i<TABLE.length;i++)ROUTES[i]=Pattern.compile(TABLE[i][2]);}

    final String path,token,unit,scale,op,threshold;
    final int seconds;

    private static String field(String path,int index){
        if(path==null||path.length()>128||PRIVATE.matcher(path).find())return null;
        for(int i=0;i<ROUTES.length;i++)if(ROUTES[i].matcher(path).matches())return TABLE[i][index];
        return null;
    }
    static String scope(String path){return field(path,0);}
    static String unit(String path){return field(path,1);}
    static boolean path(String path){return unit(path)!=null;}
    static boolean scopeName(String key){return key!=null&&key.matches("all|thermal|cpu|power|devfreq|hwmon");}
    private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("sensor rule");}
    private static boolean compatible(String raw,String output){
        if(output.equals("raw"))return true;
        for(String set:TYPES){
            java.util.List<String> words=Arrays.asList(set.split(" "));
            if(raw.equals("raw")){
                if(words.contains(output))return true;
            }else if(words.contains(raw))return words.contains(output);
        }
        return false;
    }
    private AutoLogSensorRule(String[] p)throws IOException{
        require(p.length==7);
        path=p[0];token=p[1];unit=p[3];scale=p[4];op=p[5];threshold=p[6];
        require(path(path)&&token.matches("[0-9a-f]{24}")&&p[2].matches("[1-9][0-9]{0,2}"));
        seconds=Integer.parseInt(p[2]);
        require(seconds>=5&&seconds<=600&&compatible(unit(path),unit));
        require(scale.matches("(?:0|[1-9][0-9]{0,6})(?:[.][0-9]{1,6})?"));
        BigDecimal factor=new BigDecimal(scale);
        require(factor.signum()>0&&factor.compareTo(BigDecimal.valueOf(1000000))<=0);
        require(op.matches("none|lt|le|eq|ge|gt")&&threshold.matches("-?(?:0|[1-9][0-9]{0,12})(?:[.][0-9]{1,6})?"));
        require(new BigDecimal(threshold).abs().compareTo(BigDecimal.valueOf(1000000000000L))<=0);
        require(!op.equals("none")||threshold.equals("0"));
    }
    static AutoLogSensorRule parse(String arg)throws IOException{
        require(arg!=null&&arg.length()<=230);
        return new AutoLogSensorRule(arg.split(",",-1));
    }
    static boolean row(String row){
        if(row==null||row.length()>200)return false;
        String[] p=row.split(" ",-1);
        if(p.length==2&&p[0].equals("error"))
            return p[1].matches("denied|missing|unsupported|timeout|empty|invalid|unavailable|truncated|rescan|changed");
        if(p.length==4&&p[0].equals("node"))
            return p[3].equals(unit(p[1]))&&p[2].matches("[0-9a-f]{24}");
        return p.length==3&&p[0].equals("reading")&&p[1].matches("[0-9a-f]{24}")
            &&p[2].matches("0|-?[1-9][0-9]{0,15}")&&Math.abs(Long.parseLong(p[2]))<=9007199254740991L;
    }
}
