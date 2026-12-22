package com.idm.fotaagent.enabler.ui.userinit;

import java.net.URI;
import java.util.Locale;

/** Canonical raw GitHub paths within the exact approved repository and ref. */
final class NoticeMarkdownPath {
 private NoticeMarkdownPath(){}
 static String resolve(String feedRoot,String document,String input,boolean image){
   try{
     if(feedRoot==null||input==null||input.length()>380||!feedRoot.endsWith("/"))return null;
     URI root=new URI(feedRoot);
     if(!"https".equals(root.getScheme())||!"raw.githubusercontent.com".equals(root.getHost())
         ||root.getPort()!=-1||root.getRawUserInfo()!=null||!root.getRawPath().matches("/arkinu19/TB371FC-OneUI9-OTA(?:-Test)?/(?:main|[a-f0-9]{40})/"))return null;
     String path=input;
     if(input.startsWith(feedRoot))path=input.substring(feedRoot.length());
     else if(input.startsWith("https://github.com/")){
       String web="https://github.com"+root.getRawPath().replaceFirst("(/[^/]+/[^/]+/)([^/]+/)$","$1blob/$2");
       if(!input.startsWith(web))return null;
       path=input.substring(web.length());
     }else{
       if(input.startsWith("/"))path=input.substring(1);
       else if(input.startsWith("./"))path=input.substring(2);
       if(!input.startsWith("/")&&document!=null&&!document.isEmpty()){
         if(!validPath(document)||!document.toLowerCase(Locale.ROOT).endsWith(".md"))return null;
         int slash=document.lastIndexOf('/');
         if(slash>=0)path=document.substring(0,slash+1)+path;
       }
     }
     if(!validPath(path))return null;
     String lower=path.toLowerCase(Locale.ROOT);
     if(image?!lower.matches(".*\\.(png|jpe?g|webp)$"):!lower.endsWith(".md"))return null;
     return feedRoot+path;
   }catch(Exception bad){return null;}
 }
 private static boolean validPath(String value){
   if(value.length()==0||value.length()>380||!value.matches("[A-Za-z0-9._/-]+"))return false;
   String[] parts=value.split("/",-1);
   for(String part:parts)if(part.isEmpty()||part.equals(".")||part.equals(".."))return false;
   return parts.length<=20;
 }
}
