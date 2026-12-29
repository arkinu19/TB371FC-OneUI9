package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.idm.fotaagent.enabler.ui.userinit.KernelBundle.need;

/** Integrated installs require an exact signed route and the matching bundled payload. */
final class R14KernelPlan {
    static final String PREFIX="r14-kernel/", KMI=PREFIX+"kernel_families_v2.kmi";
    static final String DIRECT_KMI=PREFIX+"kernel_families_r10_v2.kmi";
    static String catalog(boolean direct){return direct?DIRECT_KMI:KMI;}
    static final boolean DUAL=ReleaseInfo.CODE==KernelSeed.ROM;
    final KernelBundle.Index index;
    final KernelBundle.Profile route;
    // A KOTA row names the canonical chain. LiveChain recomputes this R13 alias with the actual child.
    final String expected;
    private R14KernelPlan(KernelBundle.Index i,KernelBundle.Profile p,String digest){index=i;route=p;expected=digest;}
    static String read(InputStream input,int max)throws IOException{
        try(InputStream in=input){
            byte[] b=in.readNBytes(max+1);
            need(b.length>0&&b.length<=max);
            return new String(b,StandardCharsets.US_ASCII);
        }
    }
    static R14KernelPlan choose(KernelBundle.Index i,String digest,String version,boolean direct)throws IOException{
        need(i.policy!=null&&i.policy.current()&&i.hasFamilies&&i.hasDirectR10==direct&&i.observation.isEmpty());
        KernelPolicy.Path path=i.policy.integrated.get(digest);
        if(path==null)return null;
        KernelBundle.Image from=i.find(digest);
        need(from.matchesVersion(version));
        KernelBundle.Profile route=i.route(digest,path.target);
        need(!route.trial&&!route.unknown&&route.history.isEmpty()&&route.observation.isEmpty());
        return new R14KernelPlan(i,route,path.expected);
    }
    static boolean enough(int level,boolean charging,long space,int bytes){
        return level<=100&&(level>=35||charging&&level>=15)&&bytes>0&&space>=(384L<<20)+2L*bytes;
    }
    static boolean completed(String expected,KernelBundle.Image live,String version,String state){
        return live!=null&&live.digest.equals(expected)&&live.matchesVersion(version)
            &&("READY "+live.name).equals(state);
    }
    static boolean mayStart(String phase,boolean pending){
        return !pending&&("".equals(phase)||"wait".equals(phase)||"ready".equals(phase));
    }
    void verify(File out,InputStream in)throws Exception{
        boolean ok=false;
        try(InputStream stream=in){
            KernelBundle.receive(stream,out,route.size,true);
            KernelBundle.verify(out,route);
            ok=true;
        }finally{if(!ok)out.delete();}
    }
}
