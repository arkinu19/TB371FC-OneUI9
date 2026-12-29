package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/** The privileged reader only returns fixed event codes and bounded counts. */
final class V8Snapshot {
    final String state;
    final Map<String,Integer> snapshot=new java.util.TreeMap<>();
    private static int limit(String scope,String key){
        if(!supports(scope)&&!"session".equals(scope))return -1;
        if(key.matches("log_wrap|log_corrupt|log_cut|log_head"))return 1;
        boolean full="full_r91".equals(scope);
        if(full){
            switch(key){
                case "boot_state":return 3;
                case "boot_reason":case "boot_last":return 8;
                case "boot_link":return 1;
                case "boot_errors":return 60000;
                case "boot_ota":return 4;
            }
        }
        if(full||"usb_mtp".equals(scope)){
            if(key.equals("usb_uv"))return 30000000;
            if(key.equals("usb_ua"))return 20000000;
        }
        if(full||"usb_mtp".equals(scope)||"session".equals(scope)){
            switch(key){
                case "usb_cc":return 2;
                case "usb_speed_kbps":return 40000000;
                case "usb_transport":case "ntfs_mode":return 3;
            }
        }
        return -1;
    }
    final EnumMap<V8Event,Integer> counts=new EnumMap<>(V8Event.class);
    V8Snapshot(String state){this.state=state;}

    static V8Snapshot decode(String scope,String wire)throws IOException{
        if(wire==null||wire.length()>2048)throw new IOException("length");
        String[] fields=wire.split(" ",-1);
        if(fields.length<2||!fields[0].equals("K8")||!fields[1].matches("ok|partial|unavailable|empty"))throw new IOException("header");
        V8Snapshot r=new V8Snapshot(fields[1]);
        int total=0;
        for(int i=2;i<fields.length;i++){
            String[] pair=fields[i].split("=",-1);
            if(pair.length==2&&pair[0].startsWith("@")&&pair[1].matches("0|[1-9][0-9]{0,7}")){
                String key=pair[0].substring(1);
                int number=Integer.parseInt(pair[1]);
                if(number>limit(scope,key)||number==0&&(key.equals("usb_speed_kbps")||key.equals("usb_transport")||key.startsWith("log_"))
                        ||key.startsWith("log_")&&!r.state.equals("partial")||r.snapshot.put(key,number)!=null)throw new IOException("sample");
                continue;
            }
            if(r.state.equals("unavailable")||r.state.equals("empty")||pair.length!=2||!pair[1].matches("[1-9][0-9]{0,4}"))throw new IOException("count");
            V8Event event;
            try{event=V8Event.valueOf(pair[0]);}catch(IllegalArgumentException unknown){throw new IOException("event");}
            int value=Integer.parseInt(pair[1]);
            total+=value;
            if(!event.allowed(scope)||total>60000||r.counts.put(event,value)!=null)throw new IOException("scope");
        }
        return r;
    }
    static V8Snapshot read(String scope,long from,long to){
        // The privileged service exchange is omitted from the public source.
        return new V8Snapshot("unavailable");
    }
    static boolean supports(String profile){
        return "full_r91".equals(profile)||"usb_mtp".equals(profile)||"wqdb_battery".equals(profile)||"zram_mem".equals(profile);
    }
    static void append(StringBuilder report,String profile){
        if(supports(profile))report.append(read(profile,0,0).report());
    }
    String report(){
        StringBuilder b=new StringBuilder("\n=== TB371FC_KERNEL_V8 ===\nsource=kmsg window=retained status=").append(state).append('\n');
        for(Map.Entry<V8Event,Integer> e:counts.entrySet()){
            b.append(e.getKey().fault()?"failure.":"observed.").append(e.getKey().name()).append('=').append(e.getValue()).append('\n');
        }
        for(Map.Entry<String,Integer> e:snapshot.entrySet())
            b.append(e.getKey().startsWith("boot_")?"previous.":"sample.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        return b.toString();
    }
}
