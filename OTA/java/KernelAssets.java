package com.idm.fotaagent.enabler.ui.userinit;

import android.os.SystemClock;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Asset discovery only. No URL or filename from a remote response is ever opened. */
final class KernelAssets {
    private static final Pattern TAG=Pattern.compile("kernel-ota-([1-9][0-9]{0,8})");
    static final int PAGE=20;

    static int revision(JSONObject release){
        if(release==null||release.optBoolean("draft",true)||release.optBoolean("prerelease",true))return 0;
        Matcher tag=TAG.matcher(release.optString("tag_name"));
        return tag.matches()?Integer.parseInt(tag.group(1)):0;
    }
    static boolean contains(JSONObject release,String filename,int size,String hash,boolean allowMissingDigest){
        JSONArray assets=release.optJSONArray("assets");
        if(assets==null)return false;
        for(int n=0;n<assets.length();n++){
            JSONObject asset=assets.optJSONObject(n);
            if(asset==null||!"uploaded".equals(asset.optString("state"))||!filename.equals(asset.optString("name"))
                ||size!=asset.optLong("size",-1))continue;
            return ("sha256:"+hash).equals(asset.optString("digest"))||(allowMissingDigest&&asset.isNull("digest"));
        }
        return false;
    }
    static String select(JSONArray releases,int revision,KernelBundle.Profile route){
        for(int i=0;i<releases.length();i++){
            JSONObject release=releases.optJSONObject(i);
            int tag=revision(release);
            if(tag>0&&tag<=revision&&contains(release,route.filename(),route.size,route.hash,false))return "kernel-ota-"+tag;
        }
        return null;
    }
    static String read(InputStream input,int cap,long deadline)throws IOException{
        try(InputStream in=input;ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];
            while(SystemClock.elapsedRealtime()<deadline){
                int size=in.read(buffer);
                if(size==-1)return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
                if(size==0||bytes.size()+size>cap)throw new IOException("ASSET");
                bytes.write(buffer,0,size);
            }
            throw new IOException("TIMEOUT");
        }
    }
    private static String read(HttpsURLConnection c,int cap,long deadline)throws IOException{
        try{return read(c.getInputStream(),cap,deadline);}
        finally{c.disconnect();}
    }
    static String fetch(String url,String accept,int cap,long deadline,int connectTimeout,int readTimeout)throws IOException{
        if(url==null||!url.startsWith("https://"))throw new IOException("NOT_CONFIGURED");
        long remaining=deadline-SystemClock.elapsedRealtime();
        if(remaining<=0)throw new IOException("TIMEOUT");
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept",accept);
        c.setRequestProperty("User-Agent","TB371FC-Kernel-OTA");
        c.setConnectTimeout((int)Math.min(connectTimeout,remaining));
        c.setReadTimeout((int)Math.min(readTimeout,remaining));
        return read(c,cap,deadline);
    }
    static JSONArray releases(int page,long deadline,int connectTimeout,int readTimeout)throws IOException,JSONException{
        return new JSONArray(fetch(KernelIndex.API+"?per_page="+PAGE+"&page="+page,"application/vnd.github+json",
            KernelBundle.LIST_CAP,deadline,connectTimeout,readTimeout));
    }
    private static String github(int revision,KernelBundle.Profile p)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+12000;
        for(int page=1;SystemClock.elapsedRealtime()<deadline;page++){
            JSONArray rows=releases(page,deadline,4500,6000);
            String tag=select(rows,revision,p);
            if(tag!=null||rows.length()<PAGE)return tag;
        }
        return null;
    }
    static String checksums(int revision,long deadline)throws Exception{
        long limit=Math.min(deadline,SystemClock.elapsedRealtime()+3000);
        return read(KernelClient.connectPinned(KernelIndex.ROOT,"kernel-ota-"+revision+"/SHA256SUMS.txt",limit),KernelBundle.LIST_CAP,limit);
    }
    static boolean listed(String checks,String hash,String filename){
        for(String line:checks.split("\\r?\\n"))
            if(line.equals(hash+"  "+filename))return true;
        return false;
    }
    static String path(KernelBundle.Index index,KernelBundle.Profile request)throws Exception{
        KernelBundle.Profile p=index.route(request.source,request.target);
        KernelBundle.need(p.hash.equals(request.hash)&&p.size==request.size&&p.filename().equals(request.filename())
            &&p.history.equals(request.history));
        if(!p.history.isEmpty()){
            // History comes from an authenticated manifest and an asset matched in its release.
            return "kernel-ota-"+KernelBundle.parse(p.history).revision+"/"+p.filename();
        }
        if(!p.tag.isEmpty())return p.tag+"/"+p.filename();
        String tag=null;
        try{tag=github(index.revision,p);}catch(IOException|JSONException unavailable){/* try release checksums */}
        if(tag!=null)return tag+"/"+p.filename();
        // Public API rate limits must not force unchanged packages into a newer release.
        long deadline=SystemClock.elapsedRealtime()+10000;
        for(int n=index.revision;n>0&&SystemClock.elapsedRealtime()<deadline;n--){
            tag="kernel-ota-"+n;
            try{
                if(listed(checksums(n,deadline),p.hash,p.filename()))return tag+"/"+p.filename();
            }catch(FileNotFoundException absent){/* earlier generation */}catch(IOException unavailable){break;}
        }
        // A new signed release may precede GitHub API indexing or lack
        // checksum metadata. KernelBundle still verifies hash, length and both images.
        return "kernel-ota-"+index.revision+"/"+p.filename();
    }
}
