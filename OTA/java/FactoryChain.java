package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.*;


/** The native R10 system changes only the chained system descriptor. Never
 * accept a boot image, partition name, hash override or target from a client. */
final class FactoryChain {
    static final String[] TYPES={"stock","nonroot","ksu","ksunext","nonroot","ksunext","nonroot","ksunext"};
    private static volatile String[] actual;
    static boolean ready(){return actual!=null;}
    static String exported(){String[] a=actual;return a==null?"":String.join(",",a);}
    static String hash(byte[] top,byte[] sys)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        md.update(top);md.update(sys);
        StringBuilder b=new StringBuilder();
        for(byte v:md.digest())b.append(String.format(Locale.ROOT,"%02x",v&255));
        return b.toString();
    }
    static void header(byte[] b)throws Exception{
        ByteBuffer h=ByteBuffer.wrap(b);
        KernelBundle.need(h.getInt()==0x41564230);
        long auth=h.getLong(12),aux=h.getLong(20);
        KernelBundle.need(auth>0&&aux>0&&auth<=b.length&&aux<=b.length&&256+auth+aux==b.length);
    }
    static String compute(byte[] sys)throws Exception{
        KernelBundle.need(FactoryHeaders.DATA.length==TYPES.length&&FactoryHeaders.VBMETA.length==TYPES.length);
        header(sys);
        String[] out=new String[TYPES.length];
        for(int i=0;i<TYPES.length;i++){
            byte[] top=Base64.getDecoder().decode(FactoryHeaders.DATA[i]);
            header(top);
            KernelBundle.need(FactoryHeaders.VBMETA[i].equals(hash(Arrays.copyOf(top,65536),new byte[0])));
            out[i]=hash(top,sys);
        }
        return String.join(",",out);
    }
    static synchronized void bind(String csv,String digest,String version)throws Exception{
        KernelBundle.need(FactoryHeaders.VERSION.length==TYPES.length);
        String[] values=csv.split(",",-1);
        KernelBundle.need(values.length==TYPES.length && new HashSet<>(Arrays.asList(values)).size()==TYPES.length);
        boolean matched=false;
        for(int i=0;i<TYPES.length;i++){
            KernelBundle.need(values[i].matches("[a-f0-9]{64}"));
            if(values[i].equals(digest)&&FactoryHeaders.VERSION[i].equals(version))matched=true;
        }
        KernelBundle.need(matched && (actual==null||Arrays.equals(actual,values)));
        actual=values;
    }
    static void extend(KernelBundle.Index index)throws IOException{
        String[] values=actual;
        if(values==null)return;
        boolean needSynth=false;
        for(String v:values){if(!index.images.containsKey(v)){needSynth=true;break;}}
        if(!needSynth)return;
        for(int i=0;i<TYPES.length;i++){
            if(index.images.containsKey(values[i]))continue;
            KernelBundle.Image found=null;
            for(KernelBundle.Image src:index.images.values()){
                if(src.name.equals("r93") && src.variant.equals(TYPES[i])
                    && FactoryHeaders.VBMETA[i].equals(src.vbmeta)
                    && FactoryHeaders.BOOT[i].equals(src.boot)
                    && FactoryHeaders.VERSION[i].equals(src.version)){
                    KernelBundle.need(found==null);
                    found=src;
                }
            }
            if(found==null)continue;
            KernelBundle.Image im=new KernelBundle.Image(found,values[i]);
            index.images.put(im.digest,im);
            if(found.size>0)index.latest.put("r10."+im.variant,im);
        }
    }
    static boolean romWake(KernelBundle.Image im){
        if(im==null)return false;
        if(!"auto".equals(im.wake))return "yes".equals(im.wake);
        if("nonroot".equals(im.variant))return im.build>=18;
        if("ksunext".equals(im.variant))return im.build>=22||("r10".equals(im.name)&&im.build>=17);
        return false;
    }
    static boolean wake(KernelBundle.Image im){
        return im!=null&&"r10".equals(im.name)&&romWake(im);
    }
}
