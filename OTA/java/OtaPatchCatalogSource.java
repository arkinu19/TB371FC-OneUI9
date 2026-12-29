package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.SystemClock;
import android.util.AtomicFile;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;

/** Reads only the fixed public official repository; no credentials/device request content. */
final class OtaPatchCatalogSource {
    private static final String BASE=GithubOrigins.OTA_RAW_MAIN;
    private static final long CACHE_MS=7L*24*60*60*1000;
    static final class Ref {
        final String status;
        final OtaPatchCatalogCore catalog;
        Ref(String s,OtaPatchCatalogCore c){status=s;catalog=c;}
    }
    private static final class Reject extends IOException {}
    private static final class Absent extends IOException {}
    static Ref lookup(Context context,OtaVersionIdentity version){
        if(!version.known())return new Ref("version_unknown",null);
        if(!OtaPatchCatalogCore.supported(version.code,version.name))return new Ref("no_baseline",null);
        long deadline=SystemClock.elapsedRealtime()+30000;
        try {
            byte[] manifest=download(BASE+"ota_manifest.json",OtaPatchCatalogIndex.LIMIT,deadline);
            OtaPatchCatalogIndex ref;
            try{ref=OtaPatchCatalogIndex.lookup(manifest,version.code,version.name);}
            catch(IOException malformed){return new Ref("baseline_rejected",null);}
            if(ref==null){clearCacheFor(context,version);return new Ref("no_baseline",null);}
            byte[] file;
            try{file=download(BASE+"patch-catalogs/"+version.code+".txt",OtaPatchCatalogCore.LIMIT,deadline);}
            catch(Absent unresolved){return new Ref("baseline_rejected",null);}
            OtaPatchCatalogCore c=OtaPatchCatalogCore.parse(file,version.code,version.name,ref.archive,ref.digest,localV5Pins(version.code,version.name));
            if(c==null)return new Ref("baseline_rejected",null);
            save(context,file,ref);
            return new Ref("official_online",c);
        }catch(Reject | Absent integrity){return new Ref("baseline_rejected",null);}
        catch(IOException outage){
            Ref valid=cached(context,version);
            return valid.catalog!=null?valid:new Ref("network_unavailable",null);
        }catch(RuntimeException unexpected){return new Ref("baseline_rejected",null);}
    }
    private static byte[] download(String address,int limit,long deadline)throws IOException {
        if(BASE.isEmpty()||address==null||!address.startsWith("https://"))throw new IOException("source");
        long remaining=deadline-SystemClock.elapsedRealtime();
        if(remaining<=0)throw new IOException("deadline");
        HttpsURLConnection h=(HttpsURLConnection)new URL(address).openConnection();
        int ms=(int)Math.min(3000,remaining);
        h.setConnectTimeout(ms);h.setReadTimeout(ms);
        h.setInstanceFollowRedirects(false);h.setUseCaches(false);
        h.setRequestMethod("GET");h.setRequestProperty("Accept-Encoding","identity");
        h.setRequestProperty("User-Agent","TB371FC-OneUI9-PatchCatalog/1");
        try{
            int status=h.getResponseCode();
            if(status==404||status==410)throw new Absent();
            if(status==408||status==429||status>=500)throw new IOException("network");
            if(status!=200)throw new Reject();
            long length=h.getContentLengthLong();
            if(length==0||length>limit)throw new Reject();
            String encode=h.getContentEncoding();
            if(encode!=null&&!"identity".equalsIgnoreCase(encode))throw new Reject();
            try(InputStream stream=h.getInputStream()){
                return bounded(stream,limit,deadline,length);
            }
        }finally{h.disconnect();}
    }
    private static byte[] bounded(InputStream in,int limit,long deadline,long want)throws IOException {
        byte[] buffer=new byte[4096];
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        int n;
        while((n=in.read(buffer))>=0){
            if(SystemClock.elapsedRealtime()>=deadline)throw new IOException("deadline");
            if(n>limit-bytes.size())throw new Reject();
            bytes.write(buffer,0,n);
        }
        if(bytes.size()==0||want>=0&&bytes.size()!=want)throw new Reject();
        return bytes.toByteArray();
    }
    private static AtomicFile cache(Context c){return new AtomicFile(new File(c.getFilesDir(),"tb371fc-verified-official-patch-catalog.v1"));}
    static Ref cached(Context c,OtaVersionIdentity version){
        if(!version.known())return new Ref("version_unknown",null);
        if(!OtaPatchCatalogCore.supported(version.code,version.name))return new Ref("no_baseline",null);
        AtomicFile af=cache(c);long age=System.currentTimeMillis()-af.getBaseFile().lastModified();
        if(age<0||age>CACHE_MS)return new Ref("no_baseline",null);
        try(InputStream in=af.openRead()){
            byte[] data=bounded(in,OtaPatchCatalogCore.LIMIT+130,SystemClock.elapsedRealtime()+500,-1);
            if(data.length<=130||data[64]!='\n'||data[129]!='\n')return new Ref("no_baseline",null);
            String archive=new String(data,0,64,StandardCharsets.US_ASCII);
            String digest=new String(data,65,64,StandardCharsets.US_ASCII);
            byte[] body=java.util.Arrays.copyOfRange(data,130,data.length);
            OtaPatchCatalogCore baseline=OtaPatchCatalogCore.parse(body,version.code,version.name,archive,digest,localV5Pins(version.code,version.name));
            return baseline==null?new Ref("no_baseline",null):new Ref("verified_cache",baseline);
        }catch(IOException e){return new Ref("no_baseline",null);}
    }
    private static void save(Context c,byte[] bytes,OtaPatchCatalogIndex ref){
        AtomicFile af=cache(c);FileOutputStream out=null;
        try{
            out=af.startWrite();
            out.write((ref.archive+"\n"+ref.digest+"\n").getBytes(StandardCharsets.US_ASCII));
            out.write(bytes);
            af.finishWrite(out);
        }catch(IOException e){if(out!=null)af.failWrite(out);}
    }
    private static void clearCacheFor(Context c,OtaVersionIdentity v){if(cached(c,v).catalog!=null)cache(c).delete();}
    private static Map<String,String> localV5Pins(int code,String name){
        if(code<37||!ReleaseInfo.matches(code,name))return null;
        Map<String,String> pins=new LinkedHashMap<>();
        for(String[] item:R14Files.EXTRAS)pins.put(item[0],item[1]);
        return pins;
    }
}
