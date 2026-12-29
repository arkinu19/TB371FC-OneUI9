package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.SystemClock;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.json.*;

/** Associates signed archive manifests with the packages still published in their releases. */
final class KernelHistory {
    private static final int CAP=KernelBundle.LIST_CAP;
    private static final int CONNECT_TIMEOUT=1800;
    private static final int READ_TIMEOUT=2200;
    private static final long REFRESH_BUDGET=8000;
    private static final long CACHE_AGE=86400000;
    private static final String LEGACY_ASSET="TB371FC-(stock|nonroot|ksu|ksunext)\\.kota";
    private static final String DIRECT_ASSET="TB371FC-r10-(stock|nonroot|ksu|ksunext)\\.kota";

    static synchronized void load(Context context,KernelIndex feed){
        long deadline=SystemClock.elapsedRealtime()+REFRESH_BUDGET;
        File parent=context.getNoBackupFilesDir();
        boolean checkedLatest=false;
        for(int page=1;SystemClock.elapsedRealtime()<deadline;page++){
            JSONArray releases;
            try{
                releases=KernelAssets.releases(page,deadline,CONNECT_TIMEOUT,READ_TIMEOUT);
            }catch(IOException|JSONException unavailable){
                if(!checkedLatest)fallback(feed.index,deadline);
                return;
            }
            if(!checkedLatest){
                checkedLatest=true;
                // Release assets can arrive before the main-branch mirror.
                boolean direct=feed.index.hasDirectR10;
                String file=KernelIndex.routes(direct);
                int newest=0;
                for(int i=0;i<releases.length();i++){
                    JSONObject row=releases.optJSONObject(i);
                    int tag=KernelAssets.revision(row);
                    if(tag>newest&&hasPackage(row,java.util.regex.Pattern.quote(file)))newest=tag;
                }
                if(newest>0){
                    try{
                        // Release tag and policy revision advance independently.
                        KernelBundle.Index uploaded=readRelease("kernel-ota-"+newest,file,0,direct,deadline);
                        feed.consider(uploaded);
                        if(feed.index.signed.equals(uploaded.signed))feed.online=true;
                    }catch(Exception unavailable){/* Keep the verified main-branch result. */}
                }
            }
            KernelBundle.Index index=feed.index;
            for(int i=0;i<releases.length()&&SystemClock.elapsedRealtime()<deadline;i++){
                JSONObject release=releases.optJSONObject(i);
                int revision=KernelAssets.revision(release);
                if(revision<=0||revision>=index.revision)continue;
                if(index.hasDirectR10&&hasPackage(release,DIRECT_ASSET)){
                    include(parent,index,release,revision,true,deadline);
                }
                if(hasPackage(release,LEGACY_ASSET)){
                    include(parent,index,release,revision,false,deadline);
                }
            }
            if(releases.length()<KernelAssets.PAGE)return;
        }
    }

    // API throttling need not hide old releases. Checksums are only a discovery hint.
    // The current catalog, signed historical row and downloaded KOTA are all still verified.
    static void includeListed(KernelBundle.Index current,KernelBundle.Index archive,String sums)throws IOException{
        Set<String> available=new HashSet<>();
        for(KernelBundle.Image image:archive.images.values()){
            if(image.size>0&&KernelAssets.listed(sums,image.hash,image.filename()))available.add(image.digest);
        }
        if(!available.isEmpty())current.includeHistory(archive.signed,available);
    }
    private static void fallback(KernelBundle.Index current,long deadline){
        for(int n=current.revision-1;n>0&&SystemClock.elapsedRealtime()<deadline;n--){
            String sums;
            try{sums=KernelAssets.checksums(n,deadline);}
            catch(FileNotFoundException missing){continue;}
            catch(Exception offline){return;}
            for(boolean direct:new boolean[]{false,true}){
                String file=direct?KernelIndex.DIRECT_NAME:KernelIndex.NAME;
                if((direct&&!current.hasDirectR10)||!sums.contains("  "+file))continue;
                try{
                    KernelBundle.Index archive=readRelease("kernel-ota-"+n,file,n,direct,deadline);
                    includeListed(current,archive,sums);
                }catch(Exception unavailable){/* Only the missing archive is excluded. */}
            }
        }
    }
    private static boolean hasPackage(JSONObject release,String filenamePattern){
        JSONArray assets=release.optJSONArray("assets");
        if(assets==null)return false;
        for(int i=0;i<assets.length();i++){
            JSONObject asset=assets.optJSONObject(i);
            if(asset!=null&&"uploaded".equals(asset.optString("state"))&&asset.optString("name").matches(filenamePattern)){
                return true;
            }
        }
        return false;
    }

    private static void include(File parent,KernelBundle.Index index,JSONObject release,int revision,boolean direct,long deadline){
        String tag="kernel-ota-"+revision;
        String manifest=direct?KernelIndex.DIRECT_NAME:KernelIndex.NAME;
        AtomicFile cache=new AtomicFile(new File(parent,tag+"-"+manifest));
        try{
            KernelBundle.Index archive=readCached(cache,revision,direct);
            if(archive!=null&&includeMatched(index,archive,release))return;
            // A release tag can point at a commit older than its uploaded KMI.
            // Prefer the release asset and validate the signed revision in either case.
            try{
                archive=readRelease(tag,manifest,revision,direct,deadline);
            }catch(Exception missing){
                String url=(direct?KernelIndex.DIRECT_FEED:KernelIndex.FEED).replace("/main/","/"+tag+"/");
                archive=parse(KernelAssets.fetch(url,"text/plain",CAP,deadline,CONNECT_TIMEOUT,READ_TIMEOUT),revision,direct);
            }
            if(includeMatched(index,archive,release))writeCached(cache,archive.signed);
        }catch(IOException unavailable){/* One retired or unavailable release cannot hide other releases. */}
    }

    private static KernelBundle.Index readRelease(String tag,String manifest,int revision,boolean direct,long deadline)throws Exception{
        javax.net.ssl.HttpsURLConnection c=KernelClient.connectPinned(KernelIndex.ROOT,tag+"/"+manifest,
            Math.min(deadline,SystemClock.elapsedRealtime()+3500));
        try{return parse(KernelAssets.read(c.getInputStream(),CAP,deadline),revision,direct);}
        finally{c.disconnect();}
    }

    private static KernelBundle.Index parse(String signed,int revision,boolean direct)throws IOException{
        KernelBundle.Index archive=KernelBundle.parse(signed);
        KernelBundle.need(archive.hasDirectR10==direct&&(revision==0?
            archive.policy!=null&&archive.policy.current():archive.revision==revision));
        return archive;
    }

    private static boolean includeMatched(KernelBundle.Index index,KernelBundle.Index archive,JSONObject release)throws IOException{
        Set<String> available=new HashSet<>();
        for(KernelBundle.Image image:archive.images.values()){
            if(image.size>0&&KernelAssets.contains(release,image.filename(),image.size,image.hash,true)){
                available.add(image.digest);
            }
        }
        if(available.isEmpty())return false;
        index.includeHistory(archive.signed,available);
        return true;
    }

    private static KernelBundle.Index readCached(AtomicFile cache,int revision,boolean direct){
        File file=cache.getBaseFile();
        long age=System.currentTimeMillis()-file.lastModified();
        if(age<0||age>CACHE_AGE)return null;
        try{
            return parse(KernelAssets.read(cache.openRead(),CAP,Long.MAX_VALUE),revision,direct);
        }catch(IOException invalid){
            return null;
        }
    }

    private static void writeCached(AtomicFile cache,String signed){
        FileOutputStream out=null;
        try{
            out=cache.startWrite();
            out.write(signed.getBytes(StandardCharsets.US_ASCII));
            cache.finishWrite(out);
        }catch(IOException unavailable){
            if(out!=null)cache.failWrite(out);
        }
    }
}
