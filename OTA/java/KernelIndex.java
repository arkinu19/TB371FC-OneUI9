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
    static String routes(boolean direct){
        return "kernel_routes_"+(direct?"r10_":"")+"v1_v"+ReleaseInfo.CODE+".kmi";
    }
    static final String DIRECT_NAME="catalog-direct.cache";
    static final String DIRECT_FEED="",FEED="",NOTES="";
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
            byte[] b=in.readNBytes(KernelBundle.LIST_CAP+1);
            KernelBundle.need(b.length<=KernelBundle.LIST_CAP);
            return KernelBundle.parse(new String(b,StandardCharsets.US_ASCII));
        }
    }
    static KernelBundle.Index select(KernelBundle.Index current,KernelBundle.Index next,boolean nativeR10)throws IOException{
        if(next.policy!=null&&!next.policy.current())throw new IOException("VERSION");
        if(current.policy!=null && next.policy==null)return current;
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
                if(remote.policy==null||remote.hasDirectR10!=direct)return Remote.INVALID;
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
        // A menu opened while an online refresh is in flight may read the
        // last committed signed catalog. It never commits a cache or starts a fetch.
        KernelIndex feed=refresh?load(ctx,true,versions):readIndex(ctx,false,versions,false);
        if(!feed.index.images.containsKey(KernelIdentity.digest())){
            try{feed.index=KernelBundle.parseWith(feed.index.signed,KernelClient.displayChain());}
            catch(Exception unavailable){/* No display claim without a verified observation. */}
        }
        return feed;
    }
    static synchronized KernelIndex load(Context ctx,boolean refresh,boolean versions)throws Exception{
        return readIndex(ctx,refresh,versions,true);
    }
    private static KernelIndex readIndex(Context ctx,boolean refresh,boolean versions,boolean commit)throws Exception{
        KernelIndex feed=new KernelIndex();
        feed.nativeR10=KernelClient.factoryBase();
        // Signed offline seed plus the newest verified GitHub revision, even after reboot.
        String file=routes(feed.nativeR10);
        try{
            feed.index=read(ctx.getAssets().open(R14KernelPlan.catalog(feed.nativeR10)));
            KernelBundle.need(feed.index.policy!=null&&feed.index.policy.current()&&feed.index.hasDirectR10==feed.nativeR10);
        }catch(IOException missing){
            feed.index=KernelBundle.parse(KernelSeed.text(feed.nativeR10));
        }
        File parent=ctx.getNoBackupFilesDir();
        File cache=new File(parent,file);
        feed.considerLocal(cache,feed.nativeR10);
        int before=feed.index.revision;
        feed.considerLocal(new File(folder(ctx),file),feed.nativeR10);
        if(refresh){
            Remote result=feed.get(feed.nativeR10?DIRECT_FEED:FEED,feed.nativeR10);
            feed.invalidPolicy=result==Remote.INVALID;
            feed.online=result==Remote.CURRENT;
            if(feed.online)recordOnlineRefresh(ctx);
        }
        if(KernelBundle.observed().isEmpty()&&!feed.index.images.containsKey(KernelIdentity.digest())){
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
        KernelBundle.show(feed.index);
        if(commit && feed.index.revision>before){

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
