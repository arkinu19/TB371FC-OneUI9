package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.Context;
import android.util.AtomicFile;
import android.view.View;
import android.widget.TextView;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Optional settings label. Neither catalog nor probe may grant an action. */
final class TestKernelDisplay {
    // Operational value omitted from the public source.
    private static final String DIR="",FEED="",KEY="",LEAF="";
    private static final ExecutorService WORKER=new ThreadPoolExecutor(0,1,8,TimeUnit.SECONDS,
        new ArrayBlockingQueue<Runnable>(1),r->{Thread t=new Thread(r,"test-kernel-display");t.setDaemon(true);return t;},
        new ThreadPoolExecutor.DiscardOldestPolicy());
    static long deadline(){return System.nanoTime()+TimeUnit.SECONDS.toNanos(8);}
    static long now(){return System.currentTimeMillis()/1000;}
    static URI endpoint(byte[] bytes)throws Exception {
        TestKernelCatalog.require(!LEAF.isEmpty());
        String s=new String(bytes,StandardCharsets.US_ASCII);
        if(s.endsWith("\n"))s=s.substring(0,s.length()-1);
        TestKernelCatalog.require(s.matches("https://[A-Za-z0-9.-]+(?:/[A-Za-z0-9._~-]+)*/"+java.util.regex.Pattern.quote(LEAF)));
        URI u=new URI(s);
        TestKernelCatalog.require(u.getHost()!=null && u.getUserInfo()==null && u.getQuery()==null &&
                u.getPort()==-1 && u.getFragment()==null && u.normalize().equals(u));
        return u;
    }
    static RSAPublicKey testPin(byte[] der)throws Exception {
        // Enforce separate signing domains even if deployment accidentally reuses the KMI public pin.
        TestKernelCatalog.require(!Arrays.equals(der,java.util.Base64.getDecoder().decode(KernelPins.SPKI)));
        return TestKernelCatalog.key(der);
    }
    private static byte[] asset(Context ctx,String name,int max)throws Exception {
        try(InputStream in=ctx.getAssets().open(DIR+name)){return TestKernelCatalog.bounded(in,max,deadline());}
    }
    private static String evidence()throws Exception {
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    // Do not fall back to cached positives when offline. Persist the signed high-water mark even
    // when an accepted catalog contains no matching digest. Cache damage fails closed.
    private static synchronized TestKernelCatalog fetch(Context ctx)throws Exception {
        TestKernelCatalog.require(!FEED.isEmpty() && !KEY.isEmpty());
        URI u=endpoint(asset(ctx,FEED,512));
        RSAPublicKey pin=testPin(asset(ctx,KEY,640));
        File path=new File(ctx.getNoBackupFilesDir(),"test-display-highwater-v1");
        AtomicFile floor=new AtomicFile(path);
        TestKernelCatalog before=null;
        try(InputStream in=floor.openRead()){
            before=TestKernelCatalog.verify(TestKernelCatalog.bounded(in,TestKernelCatalog.MAX,deadline()),pin);
        }catch(FileNotFoundException first){
            TestKernelCatalog.require(!path.exists() && !new File(path+".bak").exists());
        }
        long end=deadline();
        HttpsURLConnection c=(HttpsURLConnection)u.toURL().openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(2500);c.setReadTimeout(2500);
            c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","TB371FC-TestDisplay/1");
            c.setRequestProperty("Cookie","");
            TestKernelCatalog.require(c.getResponseCode()==200 && c.getContentLengthLong()<=TestKernelCatalog.MAX &&
                (c.getContentEncoding()==null || "identity".equals(c.getContentEncoding())));
            byte[] wire;
            try(InputStream in=c.getInputStream()){wire=TestKernelCatalog.bounded(in,TestKernelCatalog.MAX,end);}
            TestKernelCatalog latest=TestKernelCatalog.accept(before,TestKernelCatalog.verify(wire,pin),now());
            if(before==null || latest.sequence!=before.sequence){
                FileOutputStream out=floor.startWrite();
                try{out.write(wire);out.getFD().sync();floor.finishWrite(out);}
                catch(Exception failed){floor.failWrite(out);throw failed;}
                // Android AtomicFile may only log rename failure. Do not display before readback.
                try(InputStream in=floor.openRead()){
                    TestKernelCatalog.require(Arrays.equals(wire,TestKernelCatalog.bounded(in,TestKernelCatalog.MAX,deadline())));
                }
            }
            return latest;
        }finally{c.disconnect();}
    }
    static void attach(Activity a,TextView label,Locale locale){
        Context ctx=a.getApplicationContext();
        WORKER.execute(()->{
            try{
                TestKernelCatalog catalog=fetch(ctx);
                if(catalog.labels.isEmpty())return;
                String name=catalog.lookup(evidence());
                if(name==null)return;
                String prefix=QaLocale.text(locale,"확인 시 활성 슬롯에 저장된 테스트 이미지: ",
                    "Test image on active slot at check: ","確認時のアクティブスロットのテストイメージ: ",
                    "检查时活动槽位中的测试映像：","檢查時作用中槽位的測試映像：",
                    "Ảnh thử nghiệm trên khe đang hoạt động khi kiểm tra: ","Тестовый образ в активном слоте на момент проверки: ");
                a.runOnUiThread(()->{
                    long time=now();
                    if(a.isFinishing()||a.isDestroyed()||!label.isAttachedToWindow()||
                       time<catalog.issued||time>=catalog.expires)return;
                    label.setText(prefix+name);label.setVisibility(View.VISIBLE);
                    // Never retain an expired or detached label in this view's next use.
                    label.postDelayed(()->label.setVisibility(View.GONE),Math.min(60000,(catalog.expires-time)*1000));
                });
            }catch(Exception unavailable){/* Unknown, missing configuration or untrusted: preserve original view. */}
        });
    }
}
