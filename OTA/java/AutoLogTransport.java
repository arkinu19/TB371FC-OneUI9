package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** The relay alone holds Discord credentials. No redirect, cookies, account or ticket metadata. */
final class AutoLogTransport {
    private static final String URL_BASE="";
    static boolean send(Context c,String group,AutoLogQueue.Packet packet)throws Exception{
        JSONObject ack=new JSONObject(request(c,group,packet.data,null,false,null,null));
        return Boolean.TRUE.equals(ack.opt("ok"))&&packet.id.equals(ack.opt("id"));
    }
    static String plan(Context c,String group,String target,boolean control,String detailState)throws Exception{
        if(!target.equals("all")&&!target.equals(AutoLogData.channel(group)))throw new IOException("target");
        return request(c,group,null,target,control,null,detailState);
    }
    static void sendDetail(Context c,String g,String disclosedState)throws Exception{
        byte[] payload=AutoLogDetail.outbound(c,g);
        if(payload==null)return;
        String id=new JSONObject(new String(payload,StandardCharsets.UTF_8)).getString("id");
        if(!(id+"|ready").equals(disclosedState))return;
        JSONObject ack=new JSONObject(request(c,g,payload,null,false,id,null));
        if(Boolean.TRUE.equals(ack.opt("ok"))&&id.equals(ack.opt("id")))AutoLogDetail.sent(c,g,id);
    }
    private static String request(Context context,String group,byte[] data,String target,boolean control,
            String detail,String detailState)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(URL_BASE+(data==null?"-profile":"")).openConnection();
        c.setUseCaches(false);c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(5000);c.setReadTimeout(10000);
        c.setRequestProperty("Accept",data==null?"text/plain":"application/json");
        if(target!=null){
            c.setRequestProperty("X-TB371FC-Plan",target);
            if(control&&!target.equals("all")){
                c.setRequestProperty("X-TB371FC-Status",AutoLog.status(context,group));
                c.setRequestProperty("X-TB371FC-Issuer","2");
                c.setRequestProperty("X-TB371FC-Detail","4|"+detailState);
                c.setRequestProperty("X-TB371FC-Sensors","1");
            }
        }
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("User-Agent","TB371FC-AutoLog/1");
        c.setRequestProperty("Cookie","");
        if(!(detail==null?AutoLog.attach(context,group,c):AutoLog.attachDetail(context,group,c,detail)))throw new IOException("disabled");
        try{
            if(data!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                c.setFixedLengthStreamingMode(data.length);
                try(OutputStream out=c.getOutputStream()){
                    for(int i=0;i<data.length;i+=8192){
                        if(!AutoLog.live(context,group))throw new IOException("disabled");
                        if(detail!=null&&!(detail+"|ready").equals(AutoLogDetail.status(context,group)))throw new IOException("cancelled");
                        out.write(data,i,Math.min(8192,data.length-i));
                    }
                }
            }
            if(!AutoLog.live(context,group))throw new IOException("disabled");
            int response=c.getResponseCode();
            // A control GET with no offer can still deliver the device's ready state.
            if(response==404&&control&&data==null&&target!=null&&!target.equals("all"))return "";
            if(response!=200)throw new IOException("http_"+response);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){
                byte[] buf=new byte[512];
                for(int n;(n=in.read(buf))!=-1;){
                    if(n<=0||b.size()+n>(data==null?4096:2048))throw new IOException("size");
                    b.write(buf,0,n);
                }
                return b.toString(StandardCharsets.UTF_8.name());
            }
        }finally{AutoLog.detach(c);c.disconnect();}
    }
}
