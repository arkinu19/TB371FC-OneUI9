package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import org.json.JSONObject;
import java.net.URI;

/** The shared JSON or a kernel ROMREADY response alone is never ROM version authority. */
final class R11OtaAuthority {
    // The release origin is omitted from the public source.
    private static final String OFFICIAL="";
    private R11OtaAuthority() {}

    /** Why the last check failed. */
    static volatile String problem="";
    // The boot service was unpacked by the installed release. Its answer is the only authority.
    static int actual(int rendered) {
        // The privileged service exchange is omitted from the public source.
        problem="NO_SERVICE";
        return 0;
    }
    /** Like actual, but a wrong version marker does not stop the reinstall that replaces it. */
    static int running(JSONObject row,int installed){
        int current=actual(installed);
        if(current<=0&&"VERSION".equals(problem)&&RomRestore.forced(row,installed)){problem="";return installed;}
        return current;
    }
    static int productSourceVersion(int displayed) { return actual(displayed); }
    private static boolean officialAsset(JSONObject row){
        try{
            String url=row.optString("download_url"),file=row.optString("file_name");
            URI u=new URI(url);
            if(OFFICIAL.isEmpty()||!url.startsWith(OFFICIAL)||!"https".equals(u.getScheme())||!GithubOrigins.WEB_HOST.equals(u.getHost())
                    ||u.getRawUserInfo()!=null||u.getPort()!=-1||u.getRawQuery()!=null||u.getRawFragment()!=null)return false;
            if(!file.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,170}\\.zip"))return false;
            return url.substring(OFFICIAL.length()).matches("[A-Za-z0-9][A-Za-z0-9._-]{0,100}/"+java.util.regex.Pattern.quote(file))
                &&row.optLong("size_bytes",0)>0 && row.optLong("size_bytes",0)<=2147483648L
                &&row.optString("sha256").matches("[0-9A-Fa-f]{64}")&&!row.optBoolean("manual_only");
        }catch(Exception invalid){return false;}
    }
    static boolean publicTestMayShow(JSONObject row,int installed,String fingerprint){
        int current=actual(installed);
        return current>0&&row!=null&&ProductSystemOtaPolicy.legacy(row.has("install_kind"))
            &&OtaTestInstallPolicy.eligible(row,current);
    }
    static boolean allows(JSONObject row,int installed,String fingerprint){
        int current=running(row,installed);
        if(current<=0||row==null||!ProductSystemOtaPolicy.legacy(row.has("install_kind")))return false;
        if(row.optBoolean(OtaTestInstallPolicy.DIRECT))
            return OtaTestInstallPolicy.eligible(row,current);
        return officialAsset(row)&&(!R11ReleaseDecision.blocksTarget(current,row.optInt("version_code",0))
                || RomRestore.selected(row,current));
    }
    static String readUnavailable(Activity a){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),
            "확인 불가","Unavailable","確認できません","无法读取","無法讀取","Không thể đọc","Недоступно");
    }
    static String status(Activity a){
        return RomWords.reason(problem.isEmpty()?"OLDER":problem);
    }
}
