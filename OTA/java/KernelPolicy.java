package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.util.*;

/** Parsed only after the complete KMI has passed the pinned signature check. */
final class KernelPolicy {
    private static void need(boolean ok)throws IOException{KernelBundle.need(ok);}
    final int base,rom;
    int keeperCode;
    final Map<String,Integer> modules=new HashMap<>();
    boolean current(){return rom==KernelBundle.ROM_CODE;}
    final Map<String,Rule> builds=new LinkedHashMap<>();
    final Map<String,Chain> chains=new LinkedHashMap<>();
    boolean supportsBase(int code){return code>=base&&code<=rom;}
    static String bootBase(String name){
        return "r10".equals(name)?"r93":name;
    }
    static String upgradeVariant(String name){
        if("stock".equals(name))return "nonroot";
        if("ksu".equals(name))return "ksunext";
        return name;
    }
    final Map<String,Chain> packages=new HashMap<>();
    final Map<String,Path> integrated=new HashMap<>();
    final Map<String,String> labels=new HashMap<>();
    static final class Rule {
        final String series,kind,wake,tag;
        final boolean lz4,charge;
        Rule(String[] f)throws IOException {
            need(f.length==9 && f[3].matches("-|v[1-9][0-9]{0,4}([.][0-9]{1,4}){0,2}")
                && f[4].matches("standard|closed|arm64|dual") && f[5].matches("yes|no|factory")
                && f[6].matches("[01]") && f[7].matches("[01]") && f[8].matches("-|kernel-ota-[1-9][0-9]{0,8}"));
            series=f[3].equals("-")?"":f[3];kind=f[4];wake=f[5];
            lz4="1".equals(f[6]);charge="1".equals(f[7]);tag="-".equals(f[8])?"":f[8];
        }
    }
    // A chain describes one measured image, never a whitelist of upgrade pairs.
    static final class Chain {
        final String digest,system,asset;
        final boolean bundled;
        Chain(String[] f)throws IOException{
            need(f.length==5 && f[2].matches("[a-f0-9]{64}") && f[4].matches("[01]"));
            digest=f[1];system=f[2];asset=f[3];bundled="1".equals(f[4]);
            need(!bundled||!"-".equals(asset));
        }
    }
    static final class Path {
        final String target,expected;
        Path(Chain chain){target=chain.asset;expected=chain.digest;}
    }
    KernelPolicy(String[] head)throws IOException{
        need(head.length==7 && "chains1".equals(head[4]));
        rom=KernelBundle.number(head[5],999999);
        base=KernelBundle.number(head[6],999999);
        need(base<=rom);
    }
    void read(String[] f)throws IOException{
        if("@build".equals(f[0])){
            Rule rule=new Rule(f);
            need(Arrays.asList(KernelBundle.VARIANTS).contains(f[1]));
            String key=f[1]+"."+KernelBundle.number(f[2],999999);
            need(builds.put(key,rule)==null);
            labels.put(key,rule.series);
        }else if("@module".equals(f[0])){
            need(f.length==3&&modules.put(f[1],KernelBundle.number(f[2],999999))==null);
        }else if("@companion".equals(f[0])){
            need(f.length==4&&keeperCode==0&&f[1].matches("[0-9a-f]{64}"));
            if(current())need(!KernelSeed.MANAGER_SHA.isEmpty()&&KernelSeed.MANAGER_SHA.equals(f[1])&&KernelSeed.MANAGER_CODE==KernelBundle.number(f[2],999999999));
            keeperCode=KernelBundle.number(f[3],999999999);
        }else{
            need("@chain".equals(f[0]));
            Chain c=new Chain(f);
            need(chains.put(c.digest,c)==null);
        }
    }
    void bind(KernelBundle.Index i)throws IOException{
        need(keeperCode>0);
        for(String digest:modules.keySet())need("ksunext".equals(i.find(digest).variant)&&!"no".equals(i.find(digest).wake));
        Set<String> found=new HashSet<>();
        for(KernelBundle.Image a:i.images.values()){
            String key=a.variant+"."+a.build;
            Rule rule=builds.get(key);
            need(rule!=null);
            found.add(key);
            a.kind=rule.kind;a.series=rule.series;a.lz4=rule.lz4;
            a.chargeWarning=rule.charge;a.tag=rule.tag;
            a.moduleCode=modules.getOrDefault(a.digest,0);
            a.keeperCode=keeperCode;
            a.wakeSupported="yes".equals(a.wake) || ("auto".equals(a.wake) &&
                ("yes".equals(rule.wake)||("factory".equals(rule.wake)&&a.explicitR10)));
        }
        need(found.equals(builds.keySet()));
        Map<String,Chain> bundles=new HashMap<>();
        for(Chain c:chains.values()){
            KernelBundle.Image z=i.find(c.digest);
            if("-".equals(c.asset))continue;
            KernelBundle.Image b=i.find(c.asset);
            need(b.size>0 && b.minRom<=rom && b.status.matches("normal|recommended")
                && b.name.equals(z.name)&&b.family.equals(z.family)&&b.variant.equals(z.variant)&&b.build==z.build
                && b.version.equals(z.version)&&b.boot.equals(z.boot)&&b.vbmeta.equals(z.vbmeta)
                && b.status.equals(z.status)&&b.minRom==z.minRom&&b.wake.equals(z.wake)
                && b.kind.matches("arm64|dual"));
            need(packages.put(c.system+":"+c.asset,c)==null);
            if(c.bundled)need("dual".equals(b.kind)&&bundles.put(c.system+":"+b.name+":"+b.variant,c)==null);
        }
        for(Chain source:chains.values()){
            KernelBundle.Image a=i.find(source.digest);
            Chain offer=bundles.get(source.system+":"+bootBase(a.name)+":"+upgradeVariant(a.variant));
            if(offer==null)continue;
            KernelBundle.Image b=i.find(offer.asset);
            if(a.build<b.build&&compatible(a,b))integrated.put(a.digest,new Path(offer));
        }
    }
    Chain destination(KernelBundle.Image a,KernelBundle.Image b){
        Chain origin=chains.get(a.digest);
        return origin==null?null:packages.get(origin.system+":"+b.digest);
    }
    // Native R10's eight signed sources use the R9.3 boot family.
    // Only an explicitly measured source with its own signed destination
    // can enter the shared family. No family inference for an unknown boot.
    boolean sameBase(KernelBundle.Image a,KernelBundle.Image b){
        if(a.name.equals(b.name))return true;
        return a.explicitR10&&bootBase(a.name).equals(b.name)&&a.family.equals(b.family)
            &&destination(a,b)!=null;
    }
    private boolean compatible(KernelBundle.Image a,KernelBundle.Image b){
        return a.status.matches("normal|recommended")&&a.minRom<=rom
            &&a.family.equals(b.family)&&sameBase(a,b)
            &&!(a.boot.equals(b.boot)&&a.vbmeta.equals(b.vbmeta))
            &&destination(a,b)!=null;
    }
    boolean allows(KernelBundle.Index i,KernelBundle.Image a,KernelBundle.Image b){
        if(b==null||a==null||!b.installable()||"revoked".equals(a.status))return false;
        if("standard".equals(b.kind))return true;
        return i.observation.isEmpty() && !i.proofs.containsKey(b.digest) && compatible(a,b);
    }
}
