package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.RecoverySystem;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.net.ssl.HttpsURLConnection;

/** User-mediated normal Recovery path. No privileged file operations or alternative installer. */
public final class DirectProductRecoveryActivity extends Activity {
    private static final String META="META-INF/com/android/metadata";
    private final ExecutorService serial=Executors.newSingleThreadExecutor();
    private TextView state;
    private Button action;
    private volatile File staged;
    private volatile boolean handedOff;
    private volatile byte[] signedApproval,approvalSignature;

    static PendingIntent prepare(Context context,ProductSystemOta.Release release,int trustedCode) throws Exception {
        Bundle row=release.review(trustedCode);
        DirectProductRecoveryPolicy.require(context,row);
        stagingDirectory();
        Intent review=new Intent(context,DirectProductRecoveryActivity.class);
        review.putExtras(row);
        return PendingIntent.getActivity(context,release.version,review,
            PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_CANCEL_CURRENT);
    }

    private static File stagingDirectory() throws Exception {
        // This is the existing labelled AOSP OTA directory in exact FZK2.
        // Never put the OTA in private app_data_file cache, add policy, or change directory privileges.
        File dir=new File("/data/ota_package");
        StructStat st=Os.lstat(dir.getPath());
        DirectProductRecoveryPolicy.check(dir.getPath().equals(dir.getCanonicalPath()) &&
            OsConstants.S_ISDIR(st.st_mode) && st.st_uid==1000 && (st.st_mode&07777)==0770 &&
            Os.access(dir.getPath(),OsConstants.W_OK|OsConstants.X_OK),
            "current Fota is not allowed to use the normal Recovery OTA staging directory");
        return dir;
    }

    @Override protected void onCreate(Bundle state0) {
        super.onCreate(state0);
        LinearLayout columns=new LinearLayout(this);
        columns.setPadding(32,32,32,32);
        columns.setOrientation(LinearLayout.VERTICAL);
        state=new TextView(this); action=new Button(this);
        columns.addView(state); columns.addView(action);
        setContentView(columns);
        try {
            DirectProductRecoveryPolicy.Rule approved=DirectProductRecoveryPolicy.require(this,getIntent().getExtras());
            state.setText("제품 시스템 업데이트 v"+approved.version+
                "\n사용자 데이터는 유지됩니다. 설치를 선택하면 복구 모드로 재부팅합니다.");
            action.setText("다운로드하고 검증");
            action.setOnClickListener((v)->fetch());
        }catch(Exception unavailable){
            fail("이 기기의 승인된 제품 업데이트를 확인할 수 없습니다.");
        }
    }

    private void fetch() {
        action.setEnabled(false);
        state.setText("다운로드 및 정식 복구 서명 확인 중");
        serial.execute(()->{
            try{
                DirectProductRecoveryPolicy.Rule r=DirectProductRecoveryPolicy.require(this,getIntent().getExtras());
                final byte[] approval=approvalAsset(r.url+".approval.json",16384);
                final byte[] signature=approvalAsset(r.url+".approval.sig",2048);
                DirectProductRecoveryPolicy.SignedRecovery recovery=
                    DirectProductRecoveryPolicy.authenticateApproval(r,approval,signature);
                signedApproval=approval; approvalSignature=signature;
                File dir=stagingDirectory();
                DirectProductRecoveryPolicy.check(dir.getUsableSpace()>r.length+128L*1024*1024,"not enough user storage");
                File dst=File.createTempFile("product-system-",".zip",dir);
                staged=dst;
                grab(r,dst);
                verify(r,recovery,dst);
                runOnUiThread(()->{
                    if(isFinishing() || isDestroyed()) return;
                    state.setText("정식 복구 서명과 현재 기기 버전을 확인했습니다. 설치하려면 재부팅합니다.");
                    action.setText("설치 검토"); action.setEnabled(true);
                    action.setOnClickListener(v->confirm());
                });
            }catch(Exception refused){runOnUiThread(()->fail("다운로드 또는 검증에 실패했습니다. 기기는 변경되지 않았습니다."));}
        });
    }

    private void confirm() {
        new AlertDialog.Builder(this).setTitle("제품 시스템 업데이트")
            .setMessage("사용자 데이터를 보존하며 복구 모드로 재부팅합니다. 지금 설치하시겠습니까?")
            .setNegativeButton("취소",null).setPositiveButton("설치 및 재부팅",(d,i)->install()).show();
    }

    private void install() {
        action.setEnabled(false);state.setText("재부팅 전 최종 검증 중");
        serial.execute(()->{
            try{
                DirectProductRecoveryPolicy.Rule r=DirectProductRecoveryPolicy.require(this,getIntent().getExtras());
                DirectProductRecoveryPolicy.check(signedApproval!=null && approvalSignature!=null,"review approval unavailable");
                DirectProductRecoveryPolicy.SignedRecovery recovery=
                    DirectProductRecoveryPolicy.authenticateApproval(r,signedApproval,approvalSignature);
                File file=staged;
                DirectProductRecoveryPolicy.check(file!=null && file.getParentFile().equals(stagingDirectory()) &&
                  !isDestroyed() && !isFinishing(),"review was closed or the approved stage changed");
                verify(r,recovery,file);
                DirectProductRecoveryPolicy.check(!Thread.currentThread().isInterrupted() && !isDestroyed() &&
                  !isFinishing(),"cancelled");
                DirectProductRecoveryPolicy.require(this,getIntent().getExtras());
                handedOff=true;
                try {
                    RecoverySystem.installPackage(getApplicationContext(),file);
                } catch (Exception failure) {
                    handedOff=false;
                    throw failure;
                }
            }catch(Exception refused){runOnUiThread(()->fail("정식 복구 설치 인계를 완료하지 못했습니다."));}
        });
    }

    private static boolean redirect(URI u, String exact) {
        if(!"https".equals(u.getScheme()) || u.getHost()==null || u.getPort()!=-1 || u.getUserInfo()!=null ||
            u.getFragment()!=null || u.toString().length()>3000)return false;
        if("github.com".equals(u.getHost())) return u.toString().equals(exact);
        return "release-assets.githubusercontent.com".equals(u.getHost()) ||
            "objects.githubusercontent.com".equals(u.getHost());
    }
    private static byte[] approvalAsset(String exact,int max)throws Exception {
        URI current=new URI(exact);
        for(int hop=0;hop<4;hop++){
            DirectProductRecoveryPolicy.check(redirect(current,exact),"approved asset origin");
            HttpsURLConnection c=(HttpsURLConnection)new URL(current.toString()).openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(12000); c.setReadTimeout(25000);
            c.setRequestProperty("Accept-Encoding","identity");
            try {
                final int n=c.getResponseCode();
                if(n==301||n==302||n==303||n==307||n==308) {
                    String next=c.getHeaderField("Location");
                    DirectProductRecoveryPolicy.check(next!=null && next.length()<=3000,"approval redirect");
                    current=current.resolve(next); continue;
                }
                DirectProductRecoveryPolicy.check(n==200 && (c.getContentLengthLong()==-1 || c.getContentLengthLong()<=max),
                    "approval asset size");
                try(InputStream in=c.getInputStream()){return DirectProductRecoveryPolicy.bounded(in,max);}
            }finally{c.disconnect();}
        }
        throw new IOException("too many approval redirects");
    }
    private static void grab(DirectProductRecoveryPolicy.Rule r, File f) throws Exception {
        URI current=new URI(r.url);
        for(int hop=0;hop<4;hop++){
            DirectProductRecoveryPolicy.check(redirect(current,r.url),"official asset origin");
            HttpsURLConnection c=(HttpsURLConnection)new URL(current.toString()).openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(12000); c.setReadTimeout(25000);
            c.setRequestProperty("Accept-Encoding","identity");
            try {
                final int n=c.getResponseCode();
                if(n==301||n==302||n==303||n==307||n==308) {
                    String next=c.getHeaderField("Location");
                    DirectProductRecoveryPolicy.check(next!=null && next.length()<=3000,"official asset redirect");
                    current=current.resolve(next);
                    continue;
                }
                DirectProductRecoveryPolicy.check(n==200 && (c.getContentLengthLong()==-1 || c.getContentLengthLong()==r.length),"asset length");
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(f)){
                    byte[] buf=new byte[65536];int read;long total=0;
                    while((read=in.read(buf))!=-1){
                        DirectProductRecoveryPolicy.check(!Thread.currentThread().isInterrupted() && read>0 &&
                            (total+=read)<=r.length,"download stopped or oversize");
                        digest.update(buf,0,read);out.write(buf,0,read);
                    }
                    DirectProductRecoveryPolicy.check(total==r.length && r.hash.equals(DirectProductRecoveryPolicy.hex(digest.digest())),"release hash");
                    out.getFD().sync();
                }
                return;
            }finally{c.disconnect();}
        }
        throw new IOException("too many official redirects");
    }

    private void verify(DirectProductRecoveryPolicy.Rule r, DirectProductRecoveryPolicy.SignedRecovery recovery,
                        File f) throws Exception {
        StructStat stat=Os.lstat(f.getPath());
        DirectProductRecoveryPolicy.check(f.getParentFile().equals(stagingDirectory()) && OsConstants.S_ISREG(stat.st_mode) &&
          stat.st_nlink==1 && stat.st_uid==android.os.Process.myUid() && (stat.st_mode&0022)==0 && stat.st_size==r.length &&
          f.getCanonicalPath().equals(f.getAbsolutePath()),"staged asset identity");
        try(InputStream i=new FileInputStream(f)){
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            byte[] buf=new byte[1<<20];int n;
            while((n=i.read(buf))!=-1) {
                DirectProductRecoveryPolicy.check(!Thread.currentThread().isInterrupted(),"verification interrupted");
                d.update(buf,0,n);
            }
            DirectProductRecoveryPolicy.check(r.hash.equals(DirectProductRecoveryPolicy.hex(d.digest())),"staged asset hash");
        }
        File trusted=DirectProductRecoveryPolicy.trustFile(getCacheDir());
        try { RecoverySystem.verifyPackage(f,null,trusted); } finally { trusted.delete(); }
        try(ZipFile zip=new ZipFile(f)){
            ZipEntry i=zip.getEntry(META);
            DirectProductRecoveryPolicy.check(i!=null && !i.isDirectory() && i.getSize()>0 && i.getSize()<=65536,
                                   "signed Recovery metadata");
            Map<String,String> m;
            try (InputStream in=zip.getInputStream(i)){m=DirectProductRecoveryPolicy.props(in);}
            DirectProductRecoveryPolicy.check("AB".equals(m.get("ota-type")) && recovery.device.equals(m.get("pre-device")) &&
              recovery.source.equals(m.get("pre-build")) && recovery.target.equals(m.get("post-build")) &&
              recovery.incremental.equals(m.get("pre-build-incremental")),"signed Recovery A/B transition");
            ZipEntry payload=zip.getEntry("payload.bin"), props=zip.getEntry("payload_properties.txt");
            DirectProductRecoveryPolicy.check(payload!=null && !payload.isDirectory() && payload.getSize()>24 &&
                                               props!=null && !props.isDirectory() && 0<props.getSize() &&
                                               props.getSize()<=65536,"signed A/B payload package");
            for(String key:new String[]{"ota-wipe","ota-downgrade","spl-downgrade","ota-retrofit-dynamic-partitions"}){
                String state=m.get(key);
                DirectProductRecoveryPolicy.check(state==null||state.equals("false")||state.equals("no"),"non-preserving recovery");
            }
        }
    }

    private void fail(String message) {
        if(isFinishing() || isDestroyed())return;
        state.setText(message); action.setText("닫기");action.setEnabled(true);
        action.setOnClickListener(v->finish());
    }

    @Override protected void onDestroy(){
        serial.shutdownNow();
        final File f=staged;
        if(!handedOff && f!=null) f.delete();
        super.onDestroy();
    }
}


