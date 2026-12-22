package com.idm.fotaagent.enabler.ui.userinit;

import org.json.JSONObject;

/** Only for a release selected by the user from the pinned, read-only TEST index. */
final class OtaTestInstallPolicy {
 static final String DIRECT="tb_direct_test_install";
 static final String GITHUB="";
 static boolean eligible(JSONObject row,int current,String fingerprint,boolean preview){
   if(GITHUB.isEmpty()||preview||row==null||!row.optBoolean("manual_only")||!row.optBoolean("in_app_install")
       ||row.optInt("version_code",0)>=0||!row.optString("target_model").equals("TB371FC")
       ||current<=0||row.optInt("required_base_version_code",-1)!=current||fingerprint.isEmpty()
       ||!fingerprint.equals(row.optString("required_base_fingerprint")))return false;
   String leaf=row.optString("file_name"),url=row.optString("download_url");
   long size=row.optLong("size_bytes",-1);
   if(!leaf.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,170}\\.zip")||!row.optString("sha256").matches("[A-Fa-f0-9]{64}")
       ||size<=0||size>2147483648L||!url.startsWith(GITHUB))return false;
   String rest=url.substring(GITHUB.length());
   return rest.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,100}/"+java.util.regex.Pattern.quote(leaf));
 }
 static boolean allowedRedirect(String address){
   try{
     java.net.URI u=new java.net.URI(address);
     return !GITHUB.isEmpty()&&"https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getRawFragment()==null
        && ("release-assets.githubusercontent.com".equals(u.getHost())||"objects.githubusercontent.com".equals(u.getHost()));
   }catch(Exception e){return false;}
 }
}
