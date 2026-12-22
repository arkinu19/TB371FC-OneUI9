package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import android.content.Context;

/** Versioning is independent of the ROM manifest. Only the signed index chooses kernel targets. */
final class KernelIndex {
    // Feed locations and catalog file names are omitted from the public source.
    static final String API="",ROOT="",LEGACY_ROOT="";
    private static final String REFRESH_PREFS="kernel_catalog";
    private static final String LAST_ONLINE="last_online_ms";
    static final String DIRECT_NAME="catalog-direct.cache";
    static final String DIRECT_FEED="",FEED="",LEGACY_FEED="",NOTES="";
    // Optional full, signed catalogs. Separate URLs preserve legacy OTA clients.
    static final String FAMILIES="",DIRECT_FAMILIES="",POLICY="",DIRECT_POLICY="";
    static final String NAME="catalog.cache";
    KernelBundle.Index index;
    boolean online,invalidPolicy;
    String observationError="NO_OBSERVATION";
    private boolean nativeR10;
    static File folder(Context c)throws IOException{
        File root=c.getExternalFilesDir("kernel");
        if(root==null)throw new IOException("storage");
        return root;
    }
    static KernelBundle.Index read(InputStream stream)throws IOException{
        try(InputStream in=stream){
            byte[] b=new byte[60001];int n=0;
            while(n<b.length){int k=in.read(b,n,b.length-n);if(k<0)break;if(k==0)throw new IOException();n+=k;}
            KernelBundle.need(n<b.length);
            return KernelBundle.parse(new String(b,0,n,StandardCharsets.US_ASCII));
        }
    }
    static KernelBundle.Index select(KernelBundle.Index current,KernelBundle.Index next,boolean nativeR10)throws IOException{
        if((current.hasPolicy&&!next.hasPolicy)||(current.hasFamilies&&!next.hasFamilies))return current;
        if(next.hasDirectR10!=current.hasDirectR10){
            if(!nativeR10 || current.hasDirectR10)return current;
            // Dedicated R10 is a one-way migration, never an older revision.
            KernelBundle.need(next.revision>=current.revision);
            return next;
        }
        if(next.revision==current.revision)KernelBundle.need(next.signed.equals(current.signed));
        return next.revision>current.revision?next:current;
    }
    void consider(KernelBundle.Index next)throws IOException{
        index=select(index,next,nativeR10);
    }
    private void considerLocal(File file,Boolean direct){
        if(!file.isFile())return;
        try{
            KernelBundle.Index candidate=read(new FileInputStream(file));
            if(direct==null||candidate.hasDirectR10==direct)consider(candidate);
        }catch(IOException invalid){/* Keep last authenticated usable index. */}
    }
    private enum Remote { CURRENT,STALE,UNAVAILABLE,INVALID }
    private Remote get(String endpoint,boolean direct){
        if(endpoint.isEmpty())return Remote.UNAVAILABLE;
        HttpsURLConnection c=null;
        try{
            c=(HttpsURLConnection)new java.net.URL(endpoint).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(4200);c.setReadTimeout(5300);
            c.setUseCaches(false);
            c.setRequestProperty("Accept-Encoding","identity");
            if(c.getResponseCode()!=200)return Remote.UNAVAILABLE;
            try{
                KernelBundle.Index remote=read(c.getInputStream());
                if(remote.hasDirectR10!=direct)return Remote.INVALID;
                if((endpoint.equals(POLICY)||endpoint.equals(DIRECT_POLICY))&&!remote.hasPolicy)return Remote.INVALID;
                if((endpoint.equals(FAMILIES)||endpoint.equals(DIRECT_FAMILIES))&&!remote.hasFamilies)return Remote.INVALID;
                consider(remote);
                return remote.signed.equals(index.signed)?Remote.CURRENT:Remote.STALE;
            }catch(IOException invalid){return Remote.INVALID;}
        }catch(IOException unavailable){return Remote.UNAVAILABLE;}
        finally{if(c!=null)c.disconnect();}
    }
    static KernelIndex load(Context ctx,boolean refresh)throws Exception{
        return load(ctx,refresh,false);
    }
    static long lastOnlineRefresh(Context ctx){
        return ctx.getSharedPreferences(REFRESH_PREFS,0).getLong(LAST_ONLINE,0);
    }
    private static void recordOnlineRefresh(Context ctx){
        ctx.getSharedPreferences(REFRESH_PREFS,0).edit()
            .putLong(LAST_ONLINE,System.currentTimeMillis()).apply();
    }
    // Only enrich this UI instance. ROM, download and installation gates use load().
    static KernelIndex forDisplay(Context ctx,boolean refresh,boolean versions)throws Exception{
        KernelIndex feed=load(ctx,refresh,versions);
        if(!feed.index.images.containsKey(KernelIdentity.digest())){
            try{feed.index=KernelBundle.parseWith(feed.index.signed,KernelClient.displayChain());}
            catch(Exception unavailable){/* No display claim without a verified observation. */}
        }
        return feed;
    }
    static synchronized KernelIndex load(Context ctx,boolean refresh,boolean versions)throws Exception{
        KernelIndex feed=new KernelIndex();
        feed.nativeR10=KernelClient.factoryBase();
        feed.index=KernelBundle.parse(feed.nativeR10?KernelPins.R10_BASE:KernelPins.BASE);
        File parent=ctx.getNoBackupFilesDir();
        File legacyCache=new File(parent,NAME);
        File directCache=new File(parent,DIRECT_NAME);
        // Old app builds only read the legacy cache; keep the modern wire input
        // separate so legacy lists and installed clients remain untouched.
        if(feed.nativeR10)feed.considerLocal(directCache,true);
        if(!feed.index.hasDirectR10)feed.considerLocal(legacyCache,false);
        int before=feed.index.revision;
        feed.considerLocal(new File(folder(ctx),NAME),null);
        if(refresh){
            Remote families=feed.get(feed.nativeR10?DIRECT_FAMILIES:FAMILIES,feed.nativeR10);
            Remote policy=feed.index.hasFamilies?Remote.UNAVAILABLE:feed.get(feed.nativeR10?DIRECT_POLICY:POLICY,feed.nativeR10);
            Remote remote=!feed.index.hasFamilies&&feed.nativeR10?feed.get(DIRECT_FEED,true):Remote.UNAVAILABLE;
            if(remote==Remote.UNAVAILABLE && !feed.index.hasFamilies && !feed.index.hasDirectR10){
                remote=feed.get(FEED,false);
                if(remote==Remote.UNAVAILABLE)remote=feed.get(LEGACY_FEED,false);
            }
            // Invalid or stale direct content cannot trigger a network downgrade.
            feed.invalidPolicy=policy==Remote.INVALID||families==Remote.INVALID;
            feed.online=!feed.invalidPolicy&&(families==Remote.CURRENT||policy==Remote.CURRENT||remote==Remote.CURRENT);
            if(feed.online)recordOnlineRefresh(ctx);
        }
        if(KernelBundle.observed().isEmpty() && !feed.index.images.containsKey(KernelIdentity.digest())){
            try{
                KernelClient.loadObservation();
                feed.index=KernelBundle.parse(feed.index.signed);
            }catch(Exception unavailable){
                String code=unavailable.getMessage();
                if(code!=null&&code.matches("NO_SERVICE|AUTH|BOOT|BUSY|IO|BASE|SLOT|LAYOUT|PRIVATE|JOURNAL|BACKUP|PERMISSION|STOP_RESCUE"))
                    feed.observationError=code;
            }
        }
        if(refresh&&versions){
            int beforeHistory=feed.index.revision;
            KernelHistory.load(ctx,feed);
            if(feed.invalidPolicy)feed.online=false;
            if(feed.online&&feed.index.revision>beforeHistory)recordOnlineRefresh(ctx);
        }
        if(feed.index.revision>before){
            File cache=feed.index.hasDirectR10?directCache:legacyCache;
            File temp=File.createTempFile("kmi",".tmp",parent);
            try{
                try(FileOutputStream out=new FileOutputStream(temp)){
                    out.write(feed.index.signed.getBytes(StandardCharsets.US_ASCII));out.getFD().sync();
                }
                android.system.Os.rename(temp.getPath(),cache.getPath());
            }finally{temp.delete();}
        }
        return feed;
    }
}
