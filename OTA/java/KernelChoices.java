package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Channel and build decide updates. The signed catalog revision is an anti-rollback counter. */
final class KernelChoices {
    private static boolean allowed(KernelBundle.Index index,KernelBundle.Image from,KernelBundle.Image to) {
        return index.policy!=null && index.policy.current() && index.policy.allows(index,from,to);
    }
    static List<KernelBundle.Profile> list(KernelBundle.Index index,KernelBundle.Image installed,boolean updates) {
        List<KernelBundle.Profile> result=new ArrayList<>();
        if(installed==null||index.images.get(installed.digest)!=installed)return result;
        boolean unknown="unknown".equals(installed.variant);
        List<KernelBundle.Image> targets=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(String variant:KernelBundle.VARIANTS){
            targets.clear();
            for(KernelBundle.Image target:index.images.values()){
                if(!target.installable()||!allowed(index,installed,target)||target.size<=0||!target.variant.equals(variant)
                    ||target.digest.equals(installed.digest)
                    ||(target.boot.equals(installed.boot)&&target.vbmeta.equals(installed.vbmeta)))continue;
                if(updates&&!unknown&&(!variant.equals(installed.variant)||target.build<=installed.build))continue;
                targets.add(target);
            }
            targets.sort(Comparator.comparingInt((KernelBundle.Image target)->target.build).reversed()
                .thenComparingInt(t->t.name.equals(installed.name)?0:1));
            for(KernelBundle.Image target:targets){
                String pair=target.boot+target.vbmeta;
                if(seen.contains(pair))continue;
                try{
                    result.add(index.route(installed.digest,target.digest));
                    seen.add(pair);
                }catch(IOException unavailable){/* The signed route is unavailable. */}
            }
        }
        // Original lines can end at their factory image. Preserve the matching optimized fallback.
        if(updates&&result.isEmpty()){
            String next="stock".equals(installed.variant)?"nonroot":
                        "ksu".equals(installed.variant)?"ksunext":null;
            if(next!=null){
                KernelBundle.Profile best=null;
                int build=0;
                for(KernelBundle.Profile path:list(index,installed,false)){
                    KernelBundle.Image target=index.images.get(path.catalogTarget);
                    if(next.equals(target.variant)&&target.build>build){
                        best=path;build=target.build;
                    }
                }
                if(best!=null)result.add(best);
            }
        }
        result.sort(Comparator.comparingInt(p->{
            String state=index.images.get(p.target).status;
            return "recommended".equals(state)?0:"test".equals(state)?2:1;
        }));
        return result;
    }
    // The selected release specifies a build, never a replacement for the measured device identity.
    static List<KernelBundle.Profile> manual(KernelBundle.Index index,KernelBundle.Image installed,String name){
        List<KernelBundle.Profile> result=new ArrayList<>();
        if(index==null||installed==null||index.images.get(installed.digest)!=installed||"rom".equals(installed.name))return result;
        List<KernelBundle.Profile> compatible=list(index,installed,false);
        Set<String> offered=new HashSet<>();
        for(KernelBundle.Image choice:index.images.values()){
            boolean shared=installed.name.equals(name)&&index.policy!=null&&index.policy.sameBase(installed,choice);
            if((!choice.name.equals(name)&&!shared)||!choice.installable()||!allowed(index,installed,choice)||samePair(installed,choice))continue;
            KernelBundle.Profile target=null;
            try{target=index.route(installed.digest,choice.digest);}
            catch(IOException unavailable){
                // A different base may package its own boot/vbmeta for the very same release.
                for(KernelBundle.Profile path:compatible){
                    KernelBundle.Image im=index.images.get(path.catalogTarget);
                    if(im.build==choice.build&&im.version.equals(choice.version)&&im.variant.equals(choice.variant)){
                        target=path;
                        if(im.name.equals(installed.name))break;
                    }
                }
            }
            if(target!=null&&offered.add(target.boot+target.vbmeta))result.add(target);
        }
        return result;
    }
    private static boolean samePair(KernelBundle.Image a,KernelBundle.Image b){
        return b!=null&&a.boot.equals(b.boot)&&a.vbmeta.equals(b.vbmeta);
    }
    static boolean current(KernelBundle.Index index,KernelBundle.Image installed){
        return installed!=null && samePair(installed,index.current(installed.name,installed.variant))
            && list(index,installed,true).isEmpty();
    }
}
