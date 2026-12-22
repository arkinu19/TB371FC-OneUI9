package com.idm.fotaagent.enabler.ui.userinit;
import java.io.*;
import java.nio.charset.StandardCharsets;
final class KernelPins {
 static final int MIN_REVISION=1;
 // The catalog key, embedded catalogs and cache paths are omitted. Without a key, no catalog is accepted.
 static final String SPKI="";
 static final String BASE="";
 static final String R10_BASE="";
 static KernelBundle.Index bestFor(String digest)throws IOException{
  KernelBundle.Index best=null;
  String[] embedded={BASE,R10_BASE};
  for(String raw:embedded){
   try{
    KernelBundle.Index idx=KernelBundle.parse(raw);
    if(digest!=null&&idx.images.containsKey(digest)&&(best==null||idx.revision>best.revision))best=idx;
   }catch(IOException ignored){}
  }
  String[] cached={};
  for(String path:cached){
   File f=new File(path);
   if(!f.isFile()||f.length()<=0||f.length()>60000)continue;
   try(FileInputStream in=new FileInputStream(f)){
    byte[] b=in.readAllBytes();
    KernelBundle.Index idx=KernelBundle.parse(new String(b,StandardCharsets.US_ASCII));
    if(digest!=null&&idx.images.containsKey(digest)&&(best==null||idx.revision>best.revision))best=idx;
   }catch(IOException ignored){}
  }
  return best!=null?best:KernelBundle.parse(BASE);
 }
}
