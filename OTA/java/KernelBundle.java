package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.zip.*;

final class KernelBundle {
    static final int ROM_CODE=ReleaseInfo.CODE;
    // Operational value omitted from the public source.
    static final String SOCKET="";
    static final String[] VARIANTS={"stock","nonroot","ksu","ksunext"};
    private static volatile Map<String,String> labels=Collections.emptyMap();
    static String series(String variant,int build){
        return labels.getOrDefault(variant+"."+build,"");
    }
    static void show(Index i){
        if(i.policy!=null)labels=Collections.unmodifiableMap(new HashMap<>(i.policy.labels));
    }
    // Only set by the local block reader or a root-authenticated socket response.
    private static volatile String live="";
    static String observed(){return live;}
    static synchronized void bind(String row,String digest,String version)throws IOException{
        String[] f=fields(row);
        need(f[1].equals(digest)&&f[4].equals(version)&&(live.isEmpty()||live.equals(row)));
        live=row;
    }
    // Legacy family bindings are omitted. Catalog rows without explicit family metadata are rejected.
    static String legacy(String name){
        return "";
    }
    static String[] fields(String row)throws IOException{
        String[] f=row.split("\\|",5);
        need(f.length==5 && f[0].matches("r5|r7|r93|rom|[a-f0-9]{64}") && f[4].matches("[ -~]{1,256}"));
        for(int i=1;i<=3;i++)need(f[i].matches("[0-9a-f]{64}"));
        return f;
    }
    static final class Image {
        final String name,variant,digest,boot,vbmeta,version,hash;
        final int build,size,minRom;
        final String status,wake,family;
        String kind="legacy",series="",tag="";
        boolean lz4,chargeWarning,wakeSupported;
        int moduleCode,keeperCode;
        void inherit(Image im){
            moduleCode=im.moduleCode;keeperCode=im.keeperCode;
            kind=im.kind;series=im.series;tag=im.tag;lz4=im.lz4;
            chargeWarning=im.chargeWarning;wakeSupported=im.wakeSupported;
        }
        boolean installable(){return !"revoked".equals(status)&&minRom<=ROM_CODE;}
        // A historical KMI can supply bytes, never replace current policy.
        Image(Image now,Image archive){
            inherit(now);
            family=now.family;name=now.name;variant=now.variant;build=now.build;version=now.version;
            digest=now.digest;boot=now.boot;vbmeta=now.vbmeta;explicitR10=now.explicitR10;
            status=now.status;minRom=now.minRom;wake=now.wake;hash=archive.hash;size=archive.size;
        }
        final boolean explicitR10;
        // Only derived from a verified signed image and the hardware-reported chain.
        Image(Image signed,String systemDigest) {
            inherit(signed);
            family=signed.family;name="r10"; variant=signed.variant; version=signed.version; build=signed.build;
            boot=signed.boot; vbmeta=signed.vbmeta; hash=signed.hash; size=signed.size;
            digest=systemDigest;
            status=signed.status;minRom=signed.minRom;wake=signed.wake;
            explicitR10=false;
        }
        Image(String[] f,Image match,String measuredFamily){
            if(match!=null)inherit(match);
            family=measuredFamily;
            name=f[0];digest=f[1];boot=f[2];vbmeta=f[3];version=f[4];
            variant=match==null?"unknown":match.variant;build=match==null?0:match.build;
            explicitR10=false;size=0;hash="-";
            status=match==null?"normal":match.status;minRom=match==null?0:match.minRom;
            wake=match==null?"auto":match.wake;
        }
        Image(String[] f)throws IOException {
            need((f.length==9||f.length==12||f.length==13) && f[0].matches("r[1-9][0-9]{0,7}") && Arrays.asList(VARIANTS).contains(f[1]));
            String pinned=legacy(f[0]);
            family=f.length==13?f[12]:pinned;
            need(family.matches("[0-9a-f]{64}")&&!family.matches("0{64}")&&(pinned.isEmpty()||family.equals(pinned)));
            name=f[0];variant=f[1];build=number(f[2],999999);
            explicitR10="r10".equals(name);
            status=f.length==9?"normal":f[9];
            minRom=f.length==9||"0".equals(f[10])?0:number(f[10],999999999);
            wake=f.length==9?"auto":f[11];
            need(status.matches("normal|recommended|test|revoked")&&wake.matches("yes|no|auto"));
            version=f[3];digest=f[4];boot=f[5];vbmeta=f[6];hash=f[7];
            need(version.startsWith("#"+build+" SMP PREEMPT ") && version.matches("[#A-Za-z0-9 +:.-]{20,120}"));
            for(String s:new String[]{digest,boot,vbmeta})need(s.matches("[a-f0-9]{64}"));
            if("-".equals(hash)){need(f[8].equals("0"));size=0;}
            else {need(hash.matches("[a-f0-9]{64}"));size=number(f[8],450000000);}
        }
        boolean matchesVersion(String s){return version.equals(s);}
        String filename(){return "TB371FC-"+(explicitR10?"r10-":"")+variant+".kota";}
    }
    static final class Index {
        final Map<String,Image> images=new LinkedHashMap<>();
        final Map<String,Image> latest=new LinkedHashMap<>();
        final String signed;
        final int revision;
        final KernelPolicy policy;
        final boolean hasDirectR10,hasPolicy,hasFamilies;
        final Map<String,String> proofs=new HashMap<>();
        String observation="";
        Index(String input,String measured)throws Exception{
            signed=input;
            need(input!=null&&input.length()<=LIST_CAP&&input.endsWith("\n")&&!input.contains("\r"));
            int start=input.lastIndexOf('\n',input.length()-2)+1;
            need(start>0&&input.matches("[\\x20-\\x7e\\n]+"));
            String body=input.substring(0,start);
            Signature sig=Signature.getInstance("SHA256withRSA");
            sig.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(KernelPins.SPKI))));
            sig.update(body.getBytes(StandardCharsets.US_ASCII));
            need(sig.verify(Base64.getDecoder().decode(input.substring(start,input.length()-1))));
            String[] lines=body.split("\n",-1);
            String[] head=lines[0].split("\\|",-1);
            need((head.length==4||head.length==7)&&"KOTA3".equals(head[0])&&"TB371FC".equals(head[1])&&"spinel".equals(head[2]));
            policy=head.length==4?null:new KernelPolicy(head);
            revision=number(head[3],999999999);
            need(revision>=KernelPins.MIN_REVISION);
            Map<String,String> files=new HashMap<>();
            boolean direct=false;
            int columns=lines[1].split("\\|",-1).length;
            hasFamilies=columns==13;hasPolicy=hasFamilies||columns==12;
            need(policy==null||hasFamilies);
            Map<String,String> families=new LinkedHashMap<>();
            Set<String> builds=new HashSet<>();
            Map<String,String> policyByPair=new HashMap<>();
            for(int i=1;i<lines.length-1;i++){
                String[] row=lines[i].split("\\|",-1);
                if(row[0].startsWith("@")){
                    need(policy!=null);
                    policy.read(row);
                    continue;
                }
                need(row.length==columns);
                Image im=new Image(row);
                String binding=families.put(im.name,im.family);
                need(binding==null||binding.equals(im.family));
                String rules=im.family+"|"+im.status+"|"+im.minRom+"|"+im.wake;
                String prevRules=policyByPair.put(im.boot+im.vbmeta,rules);
                need(prevRules==null||prevRules.equals(rules));
                need(images.put(im.digest,im)==null);
                if("r10".equals(im.name))direct=true;
                if(im.size>0){
                    String key=im.name+"."+im.variant;
                    Image prior=latest.get(key);
                    need(builds.add(key+"."+im.build)&&(hasFamilies||prior==null));
                    if(prior==null||prior.build<im.build)latest.put(key,im);
                    String id=im.hash+":"+im.size+":"+im.build;
                    String prev=files.put(im.filename()+(hasFamilies?"."+im.name+"."+im.build:""),id);
                    need(prev==null||prev.equals(id));
                }
            }
            need(!latest.isEmpty());
            hasDirectR10=direct;
            if(policy!=null)policy.bind(this);
            if(!measured.isEmpty()){
                String[] f=fields(measured);
                Image exact=images.get(f[1]);
                if(exact==null){
                    // A raw fingerprint is an authenticated service measurement, never a UI selection.
                    String family=f[0].length()==64?f[0]:legacy(f[0]);
                    String preferred=f[0].length()==64?"rom":f[0];
                    if(!families.containsKey(preferred)){
                        preferred="rom";
                        for(Map.Entry<String,String> entry:families.entrySet())
                            if(entry.getValue().equals(family)){preferred=entry.getKey();break;}
                    }
                    Image match=null;
                    for(Image im:images.values()){
                        if(im.family.equals(family) && im.boot.equals(f[2]) && im.vbmeta.equals(f[3]) && im.version.equals(f[4])){
                            if(match!=null)need(match.variant.equals(im.variant)&&match.build==im.build);
                            if(match==null||im.name.equals(preferred))match=im;
                        }
                    }
                    f[0]=match==null?preferred:match.name;
                    images.put(f[1],new Image(f,match,family));
                    observation=measured;
                }
            }
        }
        // Earlier catalogs prove only the package of an image still listed in
        // the current signed catalog. They never change the revision or source.
        void includeHistory(String proof,Set<String> available)throws IOException{
            Index prior=parseWith(proof,"");
            need(prior.revision<revision);
            for(Image old:prior.images.values()){
                if(old.size<=0)continue;
                Image now=images.get(old.digest);
                if(!available.contains(old.digest)||now==null||now.size>0||!now.name.equals(old.name)
                    ||!now.family.equals(old.family)||!now.variant.equals(old.variant)||!now.version.equals(old.version)
                    ||!now.boot.equals(old.boot)||!now.vbmeta.equals(old.vbmeta))continue;
                images.put(old.digest,new Image(now,old));
                proofs.put(old.digest,proof);
            }
        }
        void includeProof(String proof,String target)throws IOException{
            if(proof.isEmpty())return;
            includeHistory(proof,Collections.singleton(target));
            need(proof.equals(proofs.get(target)));
        }
        Image find(String digest)throws IOException{ Image i=images.get(digest);need(i!=null);return i; }
        Image current(String profile,String variant){return latest.get(profile+"."+variant);}
        Profile route(String from,String to)throws IOException{
            Image a=find(from);
            if("".equals(to))return new Profile(a,a,"",observation);
            Image b=find(to);
            String proof=proofs.getOrDefault(to,"");
            if(policy!=null)need(policy.allows(this,a,b));
            need(b!=a && b.installable() && !a.family.isEmpty() && a.family.equals(b.family) && b.size>0 &&
                (hasFamilies||b==current(b.name,b.variant)||!proof.isEmpty()) &&
                !(a.boot.equals(b.boot)&&a.vbmeta.equals(b.vbmeta)));
            Profile p=new Profile(a,b,proof,observation);
            if(policy!=null){
                KernelPolicy.Chain path=policy.destination(a,b);
                if(path!=null)p.expected=path.digest;
            }
            return p;
        }
    }
    static int number(String s,int limit)throws IOException{
        need(s.matches("[1-9][0-9]{0,8}"));int n=Integer.parseInt(s);need(n<=limit);return n;
    }
    static Index parse(String input)throws IOException{
        return parseWith(input,live);
    }
    static Index parseWith(String input,String measured)throws IOException{
        try{return new Index(input,measured);}catch(Exception e){throw new IOException("ASSET",e);}
    }
    static Profile resolve(String manifest,String source,String target)throws IOException{
        return parse(manifest).route(source,target);
    }
    static final class Profile {
        final String name,source,target,sourceBoot,sourceVbmeta,boot,vbmeta,hash,version,targetVersion,variant;
        final String assetName,family;
        final int size;
        final String history,observation,catalogTarget,targetName;
        final boolean unknown,trial;
        final String kind,sourceKind,tag;
        String expected="";
        Profile(Image from,Image to,String proof,String measured){
            kind=to.kind;sourceKind=from.kind;tag=to.tag;
            family=from.family;history=proof;observation=measured;catalogTarget=to.digest;targetName=to.name;
            unknown="unknown".equals(from.variant);trial="test".equals(to.status);
            name=from.name;source=from.digest;sourceBoot=from.boot;sourceVbmeta=from.vbmeta;version=from.version;
            target=to.digest;boot=to.boot;vbmeta=to.vbmeta;hash=to.hash;size=to.size;targetVersion=to.version;variant=to.variant;
            assetName=to.filename();
        }
        boolean sameBootBase(){
            return name.equals(targetName)||("r10".equals(name)&&"r93".equals(targetName)
                &&!expected.isEmpty()&&family.equals(legacy("r93")));
        }
        Profile(Profile p,String actual){
            kind=p.kind;sourceKind=p.sourceKind;tag=p.tag;expected=p.expected;
            family=p.family;name=p.name;source=p.source;sourceBoot=p.sourceBoot;sourceVbmeta=p.sourceVbmeta;version=p.version;
            target=actual;boot=p.boot;vbmeta=p.vbmeta;hash=p.hash;size=p.size;targetVersion=p.targetVersion;
            variant=p.variant;assetName=p.assetName;history=p.history;observation=p.observation;
            catalogTarget=p.catalogTarget;targetName=p.targetName;unknown=p.unknown;trial=p.trial;
        }
        boolean matchesVersion(String uname){return version.equals(uname);}
        String filename(){return assetName;}
        String entry(int i){return "assets/"+(i==0?boot:vbmeta)+".img";}
    }
    /** Cap for every signed or public text list. Lists above 60,000 bytes need their own URL: released apps refuse them. */
    static final int LIST_CAP=20*1024*1024;
    // DataOutputStream.writeUTF cannot carry more than 65,535 bytes.
    static void sendList(DataOutputStream out,String text)throws IOException{
        byte[] b=text.getBytes(StandardCharsets.US_ASCII);need(b.length<=LIST_CAP);
        out.writeInt(b.length);out.write(b);
    }
    static String readList(DataInputStream in)throws IOException{
        int n=in.readInt();need(n>=0&&n<=LIST_CAP);
        byte[] b=in.readNBytes(n);need(b.length==n);
        for(byte v:b)need(v>0);
        return new String(b,StandardCharsets.US_ASCII);
    }
    static void need(boolean ok)throws IOException{if(!ok)throw new IOException("ASSET");}
    static String hash(InputStream input,long length)throws Exception {
        try(InputStream in=input){
            byte[] buf=new byte[131072];MessageDigest md=MessageDigest.getInstance("SHA-256");
            while(length>0){
                int n=in.read(buf,0,(int)Math.min(length,buf.length));
                need(n>0);md.update(buf,0,n);length-=n;
            }
            need(in.read()==-1);
            StringBuilder result=new StringBuilder();
            for(byte b:md.digest())result.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
            return result.toString();
        }
    }
    static void verify(File file,Profile p)throws Exception {
        need(p.size>0&&file.isFile()&&file.length()==p.size&&p.hash.equals(hash(new FileInputStream(file),p.size)));
        try(ZipFile z=new ZipFile(file)){
            Set<String> seen=new HashSet<>();
            Enumeration<? extends ZipEntry> entries=z.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();
                need(e.getName().matches("assets/[0-9a-f]{64}\\.img")&&seen.add(e.getName()));
                need(e.getSize()==100663296L||e.getSize()==65536L);
            }
            need(seen.size()<=64);
            for(int i=0;i<2;i++){
                ZipEntry e=z.getEntry(p.entry(i));long size=i==0?100663296L:65536L;
                need(e!=null&&e.getSize()==size&&(i==0?p.boot:p.vbmeta).equals(hash(z.getInputStream(e),size)));
            }
        }
    }
    static void receive(InputStream in,File dest,int size,boolean requireEnd)throws IOException {
        boolean complete=false;
        try {
            try(FileOutputStream out=new FileOutputStream(dest)){
                byte[] buf=new byte[131072];
                while(size>0){
                    int n=in.read(buf,0,Math.min(size,buf.length));
                    need(n>0);out.write(buf,0,n);size-=n;
                }
                if(requireEnd)need(in.read()==-1);
                out.getFD().sync();
            }
            complete=true;
        }finally{if(!complete)dest.delete();}
    }
}
