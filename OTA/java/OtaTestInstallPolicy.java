package com.idm.fotaagent.enabler.ui.userinit;

import org.json.JSONObject;

/** Only for a release selected by the user from the pinned, read-only TEST index. */
final class OtaTestInstallPolicy {
 static final String DIRECT="tb_direct_test_install";
 static final String GITHUB=GithubOrigins.TEST_OTA_RELEASE_DOWNLOAD;
 /** The list only offers. After the download LocalPackage decides by the signature in the file. */
 static boolean eligible(JSONObject row,int current){
   if(GITHUB.isEmpty()||row==null||current<=0||!row.optBoolean("in_app_install")||!row.optString("target_model").equals("TB371FC"))return false;
   boolean patch=row.optString("package").equals("patch");
   if(!patch&&!row.optString("package").equals("full")||patch!=row.has("patch_id"))return false;
   if(patch?!LocalPackage.fits(row,current):row.optInt("version_code",0)<current)return false;
   String leaf=row.optString("file_name"),url=row.optString("download_url");
   long size=row.optLong("size_bytes",-1);
   if(!leaf.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,130}\\.zip")||!row.optString("sha256").matches("[A-Fa-f0-9]{64}")
       ||size<=0||size>2147483647L||!url.startsWith(GITHUB))return false;
   String rest=url.substring(GITHUB.length());
   return rest.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,100}/"+java.util.regex.Pattern.quote(leaf));
 }
 static boolean allowedRedirect(String address){
   try{
     java.net.URI u=new java.net.URI(address);
     return !GITHUB.isEmpty()&&"https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getRawFragment()==null
        && GithubOrigins.isReleaseAssetRedirectHost(u.getHost());
   }catch(Exception e){return false;}
 }
}
