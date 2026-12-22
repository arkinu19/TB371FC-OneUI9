package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import android.content.Context;

final class KernelIdentity {
    enum Kind { ORIGINAL, KSU, NONROOT, UNKNOWN }
    final Kind kind;
    final boolean wakeSupported, online;
    final KernelBundle.Index index;
    final KernelBundle.Image image;
    final String state;
    KernelIdentity(KernelBundle.Index index,KernelBundle.Image image,boolean online,String state){
        this.index=index;this.image=image;this.online=online;this.state=state;
        kind=image==null||"unknown".equals(image.variant)?Kind.UNKNOWN:"stock".equals(image.variant)?Kind.ORIGINAL:
            "nonroot".equals(image.variant)?Kind.NONROOT:Kind.KSU;
        wakeSupported=supportsWake(image);
    }
    static boolean supportsWake(KernelBundle.Image im){
        if(im==null||"no".equals(im.wake))return false;
        if(FactoryChain.romWake(im))return true;
        // Build-specific image digests are omitted from the public source.
        return false;
    }
    boolean optimized(){
        return image!=null && ("ksunext".equals(image.variant)||"nonroot".equals(image.variant));
    }
    static String key(String variant){
        switch(variant){
            case "stock":return "ORIGINAL";
            case "nonroot":return "NONROOT";
            case "ksu":return "KSU";
            case "ksunext":return "KSU_OPTIMIZED";
            default:return "UNKNOWN";
        }
    }
    String displayKey(){return image==null?"UNKNOWN":key(image.variant);}
    static String digest()throws Exception{
        Process p=new ProcessBuilder("/system/bin/getprop","ro.boot.vbmeta.digest").start();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()))){
            String s=r.readLine();
            if(s==null||r.readLine()!=null||p.waitFor()!=0)throw new IOException("BASE");
            return s;
        }
    }
    static KernelIdentity inspect(Context ctx,boolean refresh,boolean check)throws Exception{
        return inspectMode(ctx,refresh,check?"check":null);
    }
    static KernelIdentity romCheck(Context ctx)throws Exception{
        return inspectMode(ctx,false,"romcheck");
    }
    // Read signed releases and history without touching the recovery journal.
    static KernelIdentity catalog(Context ctx)throws Exception{
        return inspectMode(ctx,true,"catalog");
    }
    static KernelIdentity sync(Context ctx,boolean refresh)throws Exception{
        KernelIdentity result=inspectMode(ctx,refresh,"sync");
        if(!"JOURNAL".equals(result.state)||result.index==null)return result;
        // This identity is never passed to download, apply, restore or confirmation.
        try{
            String row=KernelClient.verifiedCurrent();
            KernelBundle.Index live=KernelBundle.parseWith(result.index.signed,row);
            KernelBundle.Image im=live.find(digest());
            String[] fields=KernelBundle.fields(row);
            if(im.installable() && !"unknown".equals(im.variant) && im.matchesVersion(fields[4])
                    && im.boot.equals(fields[2]) && im.vbmeta.equals(fields[3]))
                return new KernelIdentity(live,im,result.online,"LIVE_VERIFIED "+im.name);
        }catch(Exception unavailable){/* Preserve the recovery failure. */}
        return result;
    }
    private static KernelIdentity inspectMode(Context ctx,boolean refresh,String mode)throws Exception{
        KernelReleaseNotes.prime(ctx);
        boolean catalog="catalog".equals(mode);
        KernelIndex feed=catalog||mode==null?KernelIndex.forDisplay(ctx,refresh,catalog):KernelIndex.load(ctx,refresh,"sync".equals(mode));
        String live=digest();
        // A cleared cache can predate the installed kernel. Only refresh in
        // the background ROM preflight, never during an active kernel switch.
        if(!refresh && "romcheck".equals(mode) && (!feed.index.images.containsKey(live)||"unknown".equals(feed.index.find(live).variant))
            && !ctx.getSharedPreferences("stock16",0).getBoolean("pending",false)
            && android.os.Looper.myLooper()!=android.os.Looper.getMainLooper())
            feed=KernelIndex.load(ctx,true);
        if("sync".equals(mode)&&!feed.index.images.containsKey(live))
            return new KernelIdentity(feed.index,null,feed.online,feed.observationError);
        KernelBundle.Image im=feed.index.find(live);
        if(im==null || !im.matchesVersion(android.system.Os.uname().version))throw new IOException("BASE");
        String state=catalog?(feed.invalidPolicy?"REVISION":"CATALOG"):
            mode!=null?KernelClient.request(mode,feed.index,null,null):"";
        if(feed.invalidPolicy&&"sync".equals(mode)&&state.startsWith("READY "))state="REVISION";
        return new KernelIdentity(feed.index,im,feed.online,state);
    }
    static KernelIdentity read(Context c){
        try{return inspect(c,false,false);}catch(Exception ignored){return new KernelIdentity(null,null,false,"BASE");}
    }
}
