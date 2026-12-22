package com.idm.fotaagent.enabler.ui.userinit;
import android.app.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Public metadata only. No connection to installer, OTA settings, or package URLs. */
final class OtaPublicFeed {
 static final String[][] words={
 {"공지사항 및 패치노트","Notices and patch notes","お知らせと変更履歴","公告与更新说明","公告與更新說明","Thông báo và ghi chú bản vá","Новости и изменения"},
 {"공식 GitHub · 최신순","Official GitHub · newest first","公式 GitHub・新しい順","官方 GitHub · 最新优先","官方 GitHub · 最新優先","GitHub chính thức · mới nhất trước","Официальный GitHub · сначала новые"},
 {"테스트 업데이트 목록 보기","View test updates","テスト更新の一覧","查看测试更新","查看測試更新","Xem bản cập nhật thử nghiệm","Тестовые обновления"},
 {"개발자의 지시 없이 절대 설치하지 마세요.","Never install a test update unless directed by the developer.","開発者からの指示がない限り、絶対にインストールしないでください。","没有开发者指示，切勿安装测试更新。","沒有開發者指示，切勿安裝測試更新。","Tuyệt đối không cài nếu không có chỉ dẫn của nhà phát triển.","Никогда не устанавливайте без указания разработчика."},
 {"비루팅 커널","Non-root kernels","非ルートカーネル","非 Root 内核","非 Root 核心","Nhân không root","Ядра без root"},
 {"루팅 커널","Root kernels","ルートカーネル","Root 内核","Root 核心","Nhân root","Ядра с root"},
 {"공개된 내역이 없습니다.","No published entries.","公開された項目はありません。","暂无公开条目。","暫無公開項目。","Chưa có mục công khai.","Опубликованных записей нет."},
 {"목록을 불러오지 못했습니다.","Could not load the list.","一覧を取得できませんでした。","无法加载列表。","無法載入清單。","Không tải được danh sách.","Не удалось загрузить список."},
 {"공지사항","Notices","お知らせ","公告","公告","Thông báo","Объявления"},
 {"패치노트","Patch notes","変更履歴","更新说明","更新說明","Ghi chú bản vá","Изменения"},
 {"불러오는 중…","Loading…","読み込み中…","正在加载…","載入中…","Đang tải…","Загрузка…"}
 };
 static String label(Activity a,int i){String[] w=words[i];return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),w[0],w[1],w[2],w[3],w[4],w[5],w[6]);}
 static final String RELEASE_FEED="", TEST_FEED="";
 static String base(boolean test){return test?TEST_FEED:RELEASE_FEED;}
 static boolean withinFeed(String url,boolean test){String prefix=base(test);return !prefix.isEmpty()&&url.startsWith(prefix);}
 static String read(String url,boolean optional)throws Exception{URL endpoint=new URL(url);if(!"https".equals(endpoint.getProtocol())||!"raw.githubusercontent.com".equals(endpoint.getHost())||endpoint.getUserInfo()!=null||endpoint.getPort()!=-1||endpoint.getRef()!=null||(!withinFeed(url,false)&&!withinFeed(url,true)))throw new IOException("source");HttpURLConnection c=(HttpURLConnection)endpoint.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(9000);c.setReadTimeout(12000);try{int rc=c.getResponseCode();if(optional&&rc==404)return null;if(rc!=200)throw new IOException("HTTP "+rc);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>4*1024*1024)throw new IOException("limit");out.write(buf,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}}
 static void open(Activity a,android.view.View row,boolean test){
   if(test){
     OtaPicker.choices(a,row,label(a,2),label(a,3),
         new String[]{a.getString(android.R.string.cancel),a.getString(android.R.string.ok)},-1,
         index->{if(index==1)list(a,2);});
   }else OtaPicker.show(a,row,label(a,0),new String[]{label(a,8),label(a,9)},-1,i->list(a,i));
 }
 static String localized(JSONObject j,String key,String lang){JSONObject tr=j.optJSONObject(key+"_i18n");if(tr!=null){String x=tr.optString(lang,tr.optString("en",""));if(!x.isEmpty())return x;}return j.optString(key,"");}
 static String lang(Activity a){return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),"ko","en","ja","zh-CN","zh-TW","vi","ru");}
 static String noticeRoot(){return base(false);}
 static void list(Activity a,int mode){
   int rev=UpdateSignals.prefs(a).getInt(UpdateSignals.NOTICE,0);
   String baseline=UpdateSignals.baseline(a);
   OtaFeedPanel panel=new OtaFeedPanel(a,mode);panel.show();
   new Thread(()->{try{
     String raw=read(mode==0?noticeRoot()+"announcements.json":base(mode==2)+"ota_manifest.json",mode==0);
     JSONArray arr=raw==null?new JSONArray():new JSONObject(raw).getJSONArray(mode==0?"announcements":"releases");
     ArrayList<JSONObject> rows=new ArrayList<>();
     for(int i=0;i<arr.length();i++){
       JSONObject row=arr.optJSONObject(i);
       if(row!=null&&(mode!=2||row.optBoolean("manual_only")||row.optInt("version_code",0)<0))rows.add(row);
     }
     Collections.sort(rows,(l,r)->r.optString("release_date",r.optString("published_at")).compareTo(l.optString("release_date",l.optString("published_at"))));
     String fingerprint=mode==0?UpdateSignals.fingerprint(arr):"";
     a.runOnUiThread(()->{if(panel.active()){
       panel.list(rows);
       if(mode==0&&!rows.isEmpty())UpdateSignals.feed(a,fingerprint,true,rev,baseline,true);
     }});
   }catch(Exception e){a.runOnUiThread(()->{if(panel.active())panel.status(label(a,7));});}},"ota-public-feed").start();
 }
 static void fetchPublishedNotes(Activity a,String ver,boolean test,java.util.function.Consumer<String> result){
   String lang=lang(a);
   if(!ver.matches("R[0-9]+(\\.[0-9]+)*")||!lang.matches("ko|en|ja|ru|vi|zh-CN|zh-TW"))return;
   new Thread(()->{
     String value=null;try{value=read(base(test)+"release-notes/"+ver+"/"+lang+".md",true);}catch(Exception ignored){}
     final String body=value;a.runOnUiThread(()->result.accept(body));
   },"ota-public-notes").start();
 }
 static String testInstall(Activity a){
   Locale locale=a.getResources().getConfiguration().getLocales().get(0);
   return QaLocale.text(locale,"설치","Install","インストール","安装","安裝","Cài đặt","Установить");
 }
 static String testUnavailable(Activity a){
   Locale locale=a.getResources().getConfiguration().getLocales().get(0);
   return QaLocale.text(locale,"설치 불가: 개발자 승인 또는 현재 기기의 호환 베이스를 확인할 수 없습니다.","Unavailable: developer approval or a matching device base could not be verified.","インストール不可：開発者の許可または対応するベースを確認できません。","无法安装：未能验证开发者批准或兼容的底包。","無法安裝：未能驗證開發者核准或相容的底包。","Không thể cài: chưa xác minh được phê duyệt hoặc bản nền tương thích.","Установка недоступна: разрешение разработчика или совместимая база не подтверждены.");
 }
 static void confirmTest(UserInitEntryActivity a,JSONObject row,Runnable beforeDownload){
   if(!a.canStartPublicTest(row))return;
   Locale locale=a.getResources().getConfiguration().getLocales().get(0);
   String confirm=QaLocale.text(locale,"개발자에게 이 시험판 설치 지시를 받았나요? 다운로드 후 재부팅 전에 다시 확인합니다.","Did the developer ask you to install this test update? Confirm again before reboot after downloading.","開発者からこのテスト更新を入れるよう指示されましたか？再起動前にもう一度確認します。","开发者已指示安装此测试更新吗？下载后会在重启前再次确认。","開發者已指示安裝此測試更新嗎？下載後會在重新啟動前再次確認。","Nhà phát triển đã yêu cầu cài bản thử này? Tải xuống xong sẽ xác nhận lại trước khi khởi động lại.","Разработчик попросил установить эту тестовую сборку? После загрузки потребуется подтвердить перезагрузку.");
   OtaSurface.dialog(a).setTitle(testInstall(a)).setMessage(confirm)
      .setNegativeButton(android.R.string.cancel,null)
      .setPositiveButton(android.R.string.ok,(d,which)->{
        if(a.canStartPublicTest(row)){beforeDownload.run();a.startPublicTest(row);}
      }).show();
 }
}
