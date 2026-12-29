package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** patch.json of a single patch package. The same source builds into the app and the boot service. */
final class PatchMeta {
    static final int LIMIT=4096;
    String id,version,title;
    int min,max;
    private PatchMeta(){}
    private static String text(String json,String key,String pattern)throws IOException{
        Matcher m=Pattern.compile("\"" + key + "\"\\s*:\\s*\"(" + pattern + ")\"").matcher(json);
        if(!m.find())throw new IOException("patch "+key);
        return m.group(1);
    }
    private static int number(String json,String key)throws IOException{
        Matcher m=Pattern.compile("\"" + key + "\"\\s*:\\s*([1-9][0-9]{0,8})\\s*[,}]").matcher(json);
        if(!m.find())throw new IOException("patch "+key);
        return Integer.parseInt(m.group(1));
    }
    static PatchMeta parse(String json)throws IOException{
        PatchMeta p=new PatchMeta();
        p.id=text(json,"patch_id","[a-z0-9][a-z0-9-]{0,39}");
        p.version=text(json,"patch_version","[0-9]{1,4}(?:[.][0-9]{1,4}){0,3}");
        p.title=text(json,"title","[^\"\\\\\\p{Cntrl}]{1,80}");
        p.min=number(json,"base_min");
        p.max=number(json,"base_max");
        if(p.max<p.min)throw new IOException("patch base");
        return p;
    }
    /** Null when this is not a patch package. Throws when it is one that must not be installed. */
    static PatchMeta read(ZipFile zip)throws IOException{
        ZipEntry meta=zip.getEntry("patch.json");
        if(meta==null)return null;
        if(zip.getEntry("ota_meta.json")!=null||meta.getSize()<2||meta.getSize()>LIMIT)throw new IOException("patch metadata");
        byte[] raw=new byte[(int)meta.getSize()];
        try(DataInputStream in=new DataInputStream(zip.getInputStream(meta))){in.readFully(raw);}
        PatchMeta p=parse(new String(raw,StandardCharsets.UTF_8));
        Set<String> seen=new HashSet<>();
        int files=0;
        for(Enumeration<? extends ZipEntry> all=zip.entries();all.hasMoreElements();){
            ZipEntry e=all.nextElement();
            String name=e.getName();
            if(!seen.add(name))throw new IOException("duplicate "+name);
            if(name.equals("patch.json")||e.isDirectory()&&name.matches("(?:[A-Za-z0-9_+@-][A-Za-z0-9_.+@-]*/)+"))continue;
            if(!name.matches("(?:system|vendor|product|system_ext|odm)(?:/[A-Za-z0-9_+@-][A-Za-z0-9_.+@-]*)+")
                    ||name.equals("system/bin/x810-ota-apply")||name.startsWith("system/priv-app/FotaAgent/"))
                throw new IOException("patch path "+name);
            files++;
        }
        if(files<1||files>500)throw new IOException("patch files");
        return p;
    }
    String file(){return "TB371FC_PATCH_"+id+"_"+version+".zip";}
}
