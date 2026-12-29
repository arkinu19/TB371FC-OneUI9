package com.idm.fotaagent.enabler.ui.userinit;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** A test update starts only after the developer approves this one request in Discord. */
final class TestApproval{
    // The approval server address is omitted from the public source.
    static final String URL_TEXT="",HEADER="X-TB371FC-Approval";
    private static final String PREFS="tb371fc_test_approval_v1";
    private static final long POLL=4000,LIMIT=30*60000L;
    private static final class Http extends IOException{final int code;Http(int code){super("http_"+code);this.code=code;}}
    private static boolean open;

    private final UserInitEntryActivity a;
    private final JSONObject row;
    private final Runnable approved;
    private final String sha;
    private AlertDialog dialog;
    private volatile boolean done;

    private TestApproval(UserInitEntryActivity a,JSONObject row,Runnable approved){
        this.a=a;this.row=row;this.approved=approved;sha=row.optString("sha256").toLowerCase(Locale.US);
    }
    /** Runs action on the main thread only after an approval for exactly this file. */
    static void request(UserInitEntryActivity a,JSONObject row,Runnable action){
        if(open||!a.canStartPublicTest(row))return;
        open=true;new TestApproval(a,row,action).begin();
    }
    private String t(String... w){return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),w[0],w[1],w[2],w[3],w[4],w[5],w[6]);}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    private static String random(int n){
        byte[] b=new byte[n];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();
        for(byte x:b)s.append(Character.forDigit((x>>4)&15,16)).append(Character.forDigit(x&15,16));return s.toString();
    }
    /** The same request is used again after the app was closed, so the developer is asked once. */
    private static String[] ticket(Context c,String sha,boolean fresh)throws IOException{
        String saved=fresh?"":prefs(c).getString(sha,"");
        if(!saved.matches("[a-f0-9]{32}:[a-f0-9]{64}")){
            saved=random(16)+":"+random(32);
            if(!prefs(c).edit().clear().putString(sha,saved).commit())throw new IOException("save");
        }
        return saved.split(":");
    }
    static String body(String[] ticket,String sha,String user,int installed,boolean ask)throws Exception{
        JSONObject j=new JSONObject().put("id",ticket[0]).put("key",ticket[1]).put("sha256",sha);
        if(ask)j.put("user",user!=null&&user.matches("[A-Z0-9-]{1,32}")?user:"").put("installed",Integer.toString(installed));
        return j.toString();
    }
    static String state(String answer,String id,String sha)throws Exception{
        JSONObject j=new JSONObject(answer);String state=j.getString("state");
        if(!Boolean.TRUE.equals(j.opt("ok"))||!id.equals(j.optString("id"))||!sha.equals(j.optString("sha256"))
            ||!state.matches("pending|approved|denied|cancelled|expired|unknown"))throw new IOException("answer");
        return state;
    }
    private String call(String mode,String[] ticket)throws Exception{
        if(URL_TEXT.isEmpty())throw new IOException("NOT_CONFIGURED");
        byte[] data=body(ticket,sha,mode.equals("ask")?BugReportMeta.getOrCreateUserId(a):"",a.installedVersion(),mode.equals("ask")).getBytes(StandardCharsets.UTF_8);
        HttpsURLConnection c=(HttpsURLConnection)new URL(URL_TEXT).openConnection();
        try{
            c.setUseCaches(false);c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(25000);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(data.length);
            c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","TB371FC-TestApproval/1");
            c.setRequestProperty(HEADER,mode);
            try(OutputStream o=c.getOutputStream()){o.write(data);}
            int code=c.getResponseCode();if(code!=200)throw new Http(code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){
                byte[] q=new byte[512];for(int n;(n=in.read(q))!=-1;){if(b.size()+n>1024)throw new IOException("size");b.write(q,0,n);}
                return state(b.toString(StandardCharsets.UTF_8.name()),ticket[0],sha);
            }
        }finally{c.disconnect();}
    }
    private void begin(){
        dialog=OtaSurface.dialog(a).setTitle(t("설치 승인 대기","Waiting for approval","承認待ち","等待批准","等待核准","Đang chờ phê duyệt","Ожидание одобрения"))
            .setMessage(t("개발자에게 설치 승인을 요청하고 있습니다.","Asking the developer to approve this installation.","開発者にインストールの承認を依頼しています。","正在请求开发者批准安装。","正在請求開發者核准安裝。","Đang yêu cầu nhà phát triển phê duyệt cài đặt.","Запрашиваем у разработчика одобрение установки."))
            .setNegativeButton(android.R.string.cancel,(d,w)->cancel()).setCancelable(false).create();
        dialog.setOnDismissListener(d->{done=true;open=false;});
        dialog.show();
        new Thread(this::work,"test-approval").start();
    }
    private void work(){
        String state=null;int failure=0;
        try{
            String[] ticket=ticket(a,sha,false);
            state=call("ask",ticket);
            // An answered or ended request is not used twice.
            if(state.matches("denied|cancelled|expired")){ticket=ticket(a,sha,true);state=call("ask",ticket);}
            if(state.equals("pending"))ui(()->dialog.setMessage(t("개발자가 승인하면 자동으로 다운로드가 시작됩니다. 이 화면을 닫아도 요청은 24시간 동안 유지됩니다.","The download starts automatically once the developer approves. The request stays open for 24 hours if you leave this screen.","開発者が承認すると自動的にダウンロードが始まります。この画面を離れても依頼は24時間有効です。","开发者批准后将自动开始下载。离开此界面后，请求仍保留 24 小时。","開發者核准後會自動開始下載。離開此畫面後，請求仍保留 24 小時。","Quá trình tải xuống sẽ tự bắt đầu khi nhà phát triển phê duyệt. Yêu cầu vẫn có hiệu lực 24 giờ nếu bạn rời màn hình này.","Загрузка начнётся автоматически после одобрения. Если закрыть экран, запрос действует 24 часа.")));
            long end=android.os.SystemClock.elapsedRealtime()+LIMIT;int errors=0;
            while(state.equals("pending")&&!done&&!a.isDestroyed()&&android.os.SystemClock.elapsedRealtime()<end){
                Thread.sleep(POLL);if(done)return;
                try{state=call("state",ticket);errors=0;}catch(IOException e){if(++errors>=15)throw e;}
            }
        }catch(Http e){failure=e.code;state=null;}
        catch(Exception e){failure=-1;state=null;}
        final String result=state;final int code=failure;
        ui(()->finish(result,code));
    }
    private void ui(Runnable r){a.runOnUiThread(()->{if(!done&&!a.isFinishing()&&!a.isDestroyed())r.run();});}
    private void finish(String state,int code){
        dialog.dismiss();
        if("approved".equals(state)){
            prefs(a).edit().remove(sha).apply(); // one approval, one installation
            if(a.canStartPublicTest(row))approved.run();
            return;
        }
        String text="denied".equals(state)?t("개발자가 설치를 거부했습니다.","The developer declined this installation.","開発者がインストールを拒否しました。","开发者拒绝了此次安装。","開發者拒絕了此次安裝。","Nhà phát triển đã từ chối cài đặt.","Разработчик отклонил установку.")
            :"pending".equals(state)?t("아직 승인되지 않았습니다. 나중에 설치를 다시 누르면 같은 요청을 이어서 확인합니다.","Not approved yet. Press Install again later to check the same request.","まだ承認されていません。後でもう一度インストールを押すと、同じ依頼を確認します。","尚未批准。稍后再次点按安装即可继续查看同一请求。","尚未核准。稍後再次點選安裝即可繼續查看同一請求。","Chưa được phê duyệt. Nhấn Cài đặt lại sau để kiểm tra cùng yêu cầu.","Пока не одобрено. Нажмите «Установить» позже, чтобы проверить тот же запрос.")
            :code==404?t("이 항목은 현재 테스트 목록에 없습니다. 목록을 새로 열어 주세요.","This item is no longer in the test list. Open the list again.","この項目は現在のテスト一覧にありません。一覧を開き直してください。","此项目已不在测试列表中，请重新打开列表。","此項目已不在測試清單中，請重新開啟清單。","Mục này không còn trong danh sách thử nghiệm. Hãy mở lại danh sách.","Этого пункта больше нет в тестовом списке. Откройте список заново.")
            :code==429?t("요청이 많습니다. 잠시 후 다시 시도하세요.","Too many requests. Try again shortly.","依頼が多すぎます。しばらくしてからお試しください。","请求过多，请稍后再试。","請求過多，請稍後再試。","Quá nhiều yêu cầu. Hãy thử lại sau.","Слишком много запросов. Повторите позже.")
            :t("승인 서버에 연결하지 못했습니다. 설치하지 않았습니다.","Could not reach the approval server. Nothing was installed.","承認サーバーに接続できませんでした。インストールしていません。","无法连接批准服务器，未安装任何内容。","無法連線至核准伺服器，未安裝任何內容。","Không kết nối được máy chủ phê duyệt. Chưa cài đặt gì.","Не удалось связаться с сервером одобрения. Ничего не установлено.");
        OtaSurface.dialog(a).setTitle(OtaPublicFeed.testInstall(a)).setMessage(text).setPositiveButton(android.R.string.ok,null).show();
    }
    private void cancel(){
        done=true;
        new Thread(()->{try{
            String saved=prefs(a).getString(sha,"");
            if(saved.contains(":"))call("cancel",saved.split(":"));
        }catch(Exception ignored){}
        prefs(a).edit().remove(sha).apply();},"test-approval-cancel").start();
    }
}
