package com.idm.fotaagent.enabler.ui.userinit;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Strict scoped lookup in the official updater index. This is not a download URL parser. */
final class OtaPatchCatalogIndex {
    static final int LIMIT=KernelBundle.LIST_CAP;
    final String archive,digest;
    private OtaPatchCatalogIndex(String archive,String digest){this.archive=archive;this.digest=digest;}

    static OtaPatchCatalogIndex lookup(byte[] bytes,int installedCode,String installedName)throws IOException {
        if(bytes==null||bytes.length==0||bytes.length>LIMIT)throw new IOException("index_size");
        if(!OtaPatchCatalogCore.supported(installedCode,installedName))return null;
        try(JsonReader r=new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes),
                StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)))){
            r.setLenient(false);
            Set<String> root=new HashSet<>();
            Set<Integer> matchingCodes=new HashSet<>();
            OtaPatchCatalogIndex ref=null;
            r.beginObject();
            while(r.hasNext()){
                String key=r.nextName();unique(root,key);
                if(!"releases".equals(key)){skip(r,0);continue;}
                r.beginArray();int count=0;
                while(r.hasNext()){
                    if(++count>5000)throw new IOException("too_many_releases");
                    Set<String> seen=new HashSet<>();
                    String code=null,name=null,archive=null,digest=null;
                    r.beginObject();
                    while(r.hasNext()){
                        String k=r.nextName();unique(seen,k);
                        switch(k){
                            case "version_code":code=read(r,JsonToken.NUMBER);break;
                            case "version_name":name=read(r,JsonToken.STRING);break;
                            case "sha256":archive=read(r,JsonToken.STRING);break;
                            case "patch_catalog_sha256":digest=read(r,JsonToken.STRING);break;
                            default:skip(r,0);
                        }
                    }
                    r.endObject();
                    if(!OtaPatchCatalogCore.isCode(code)||Integer.parseInt(code)!=installedCode)continue;
                    if(!matchingCodes.add(installedCode)||!installedName.equals(name))throw new IOException("version_mismatch");
                    if(digest!=null){
                        if(!OtaPatchCatalogCore.isSha(archive)||!OtaPatchCatalogCore.isSha(digest))
                            throw new IOException("invalid_manifest_reference");
                        ref=new OtaPatchCatalogIndex(archive,digest);
                    }
                }
                r.endArray();
            }
            r.endObject();
            if(!root.contains("releases")||r.peek()!=JsonToken.END_DOCUMENT)throw new IOException("index_shape");
            return ref;
        }catch(IllegalStateException e){throw new IOException("index_type");}
    }

    private static String read(JsonReader r,JsonToken type)throws IOException {
        if(r.peek()!=type)throw new IOException("field_type");
        String s=r.nextString();
        if(s.length()>96)throw new IOException("oversize_field");
        return s;
    }
    private static void unique(Set<String> keys,String key)throws IOException {
        if(key.length()>96||keys.size()>=64||!keys.add(key))throw new IOException("invalid_key");
    }
    private static void skip(JsonReader r,int depth)throws IOException {
        if(depth>12)throw new IOException("index_depth");
        switch(r.peek()){
            case BEGIN_OBJECT:r.beginObject();while(r.hasNext()){r.nextName();skip(r,depth+1);}r.endObject();break;
            case BEGIN_ARRAY:r.beginArray();while(r.hasNext())skip(r,depth+1);r.endArray();break;
            case STRING:case NUMBER:case BOOLEAN:case NULL:r.skipValue();break;
            default:throw new IOException("index_value");
        }
    }
}
