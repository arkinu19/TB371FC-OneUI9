package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.net.URI;

/** The shared JSON or a kernel ROMREADY response alone is never ROM version authority. */
final class R11OtaAuthority {
    private static final int CAP=4096;
    // Operational paths and the release origin are omitted from the public source.
    private static final String ROOT="";
    private static final String RECORD="";
    private static final String ANDROID_BACKING="";
    private static final String OFFICIAL="";
    private R11OtaAuthority() {}

    private static JSONObject read(String path,boolean protectedRecord)throws Exception{
        FileDescriptor fd=Os.open(path,OsConstants.O_RDONLY|OsConstants.O_NOFOLLOW|OsConstants.O_NONBLOCK|OsConstants.O_CLOEXEC,0);
        try(FileInputStream in=new FileInputStream(fd);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            StructStat a=Os.fstat(fd);
            if(!OsConstants.S_ISREG(a.st_mode)||a.st_size<2||a.st_size>CAP||a.st_nlink!=1
                    ||(protectedRecord&&(a.st_uid!=0||(a.st_mode&0022)!=0)))throw new IOException("identity");
            byte[] b=new byte[1024];int n;
            while((n=in.read(b))!=-1){if(n==0||out.size()+n>CAP)throw new IOException("limit");out.write(b,0,n);}
            StructStat z=Os.lstat(path);
            if(a.st_dev!=z.st_dev||a.st_ino!=z.st_ino||a.st_uid!=z.st_uid||a.st_mode!=z.st_mode
                    ||a.st_size!=z.st_size||a.st_mtime!=z.st_mtime||a.st_ctime!=z.st_ctime||out.size()!=a.st_size)
                throw new IOException("changed");
            return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
        }
    }
    private static void protectedParent(String path)throws Exception{
        StructStat s=Os.lstat(path);
        if(!OsConstants.S_ISDIR(s.st_mode)||s.st_uid!=0||(s.st_mode&0022)!=0)throw new IOException("owner");
    }
    static int actual(int rendered) {
        try{
            if(ROOT.isEmpty()||RECORD.isEmpty()||ANDROID_BACKING.isEmpty())return 0;
            protectedParent(ROOT);
            JSONObject trusted=read(RECORD,true);
            if(trusted.optInt("protocol",-1)!=1||!trusted.optBoolean("complete")
                    ||!android.os.Build.FINGERPRINT.equals(trusted.optString("fingerprint")))return 0;
            final int code=trusted.getInt("version_code");
            final OtaVersionIdentity visible=OtaLocalVersion.read();
            final JSONObject backing=read(ANDROID_BACKING,false);
            return R11ReleaseDecision.agreed(code,visible.known()?visible.code:0,
                    backing.getInt("version_code"),rendered)?code:0;
        }catch(Exception noAuthority){
            // The privileged service fallback is omitted from the public source.
            return 0;
        }
    }
    static int productSourceVersion(int displayed) { return actual(displayed); }
    private static boolean officialAsset(JSONObject row){
        try{
            String url=row.optString("download_url"),file=row.optString("file_name");
            URI u=new URI(url);
            if(OFFICIAL.isEmpty()||!url.startsWith(OFFICIAL)||!"https".equals(u.getScheme())||!"github.com".equals(u.getHost())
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
            &&OtaTestInstallPolicy.eligible(row,current,fingerprint,false);
    }
    static boolean allows(JSONObject row,int installed,String fingerprint){
        int current=actual(installed);
        if(current<=0||row==null||!ProductSystemOtaPolicy.legacy(row.has("install_kind")))return false;
        if(row.optBoolean(OtaTestInstallPolicy.DIRECT))
            return OtaTestInstallPolicy.eligible(row,current,fingerprint,false);
        return officialAsset(row)&&(!R11ReleaseDecision.blocksTarget(current,row.optInt("version_code",0))
                || RomRestore.selected(row,current));
    }
    static String readUnavailable(Activity a){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),
            "확인 불가","Unavailable","確認できません","无法读取","無法讀取","Không thể đọc","Недоступно");
    }
    static String status(Activity a){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),
            "설치된 버전이나 이 업데이트의 적용 권한을 확인할 수 없습니다. 내역만 볼 수 있습니다.",
            "The installed version or permission to install this update could not be verified. History is still available.",
            "インストール済みの版または更新権限を確認できません。履歴は閲覧できます。",
            "无法验证已安装版本或更新权限。仍可查看历史记录。",
            "無法驗證已安裝版本或更新權限。仍可檢視歷史記錄。",
            "Không xác minh được phiên bản đã cài hoặc quyền cập nhật. Bạn vẫn có thể xem lịch sử.",
            "Не удалось подтвердить установленную версию или право обновления. История доступна.");
    }
}
