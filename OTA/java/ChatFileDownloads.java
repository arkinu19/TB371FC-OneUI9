package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Private ticket documents. Requests never contain a caller-supplied URL. */
final class ChatFileDownloads {
    static final long MAX=100L*1024*1024;
    private final Activity host;
    private final Context app;
    private final Handler main;
    private final ExecutorService io=Executors.newFixedThreadPool(2);
    private final TextView bar;
    private final int accent;
    private final Locale locale;
    private AlertDialog dialog;
    private LinearLayout rows;
    private String ticket="", savingTicket="", savingId="";
    private boolean visible,closed,loading,retry,queued;
    private int epoch,percent;
    private long next;
    private List<Item> files=Collections.emptyList();
    private final Runnable later=()->refresh(false);

    ChatFileDownloads(Activity activity,Handler handler,int color,int background) {
        host=activity;app=host.getApplicationContext();main=handler;accent=color;
        locale=host.getResources().getConfiguration().getLocales().get(0);
        bar=new TextView(host);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setTextColor(accent);bar.setBackgroundColor(background);bar.setTextSize(14);
        bar.setPadding(dp(18),dp(6),dp(18),dp(6));bar.setMinHeight(dp(48));
        bar.setMaxLines(2);bar.setEllipsize(TextUtils.TruncateAt.END);
        bar.setVisibility(View.GONE);
        bar.setOnClickListener(v->{if(files.isEmpty())refresh(true);else showList();});
    }
    View view(){return bar;}
    private int dp(int n){return Math.round(host.getResources().getDisplayMetrics().density*n);}
    private String title(){return QaLocale.text(locale,"개발자가 보낸 파일","Files from developer","開発者からのファイル","开发者发来的文件","開發者傳來的檔案","Tệp từ nhà phát triển","Файлы от разработчика");}
    private String save(){return QaLocale.text(locale,"저장","Save","保存","保存","儲存","Lưu","Сохранить");}
    private String saved(){return QaLocale.text(locale,"다운로드 폴더에 저장됨","Saved to Downloads","ダウンロードに保存しました","已保存到下载文件夹","已儲存至下載資料夾","Đã lưu vào Tải xuống","Сохранено в «Загрузки»");}
    private String failed(){return QaLocale.text(locale,"저장 실패 · 다시 시도하세요","Could not save. Try again.","保存できませんでした。再試行してください","保存失败，请重试","儲存失敗，請重試","Không thể lưu. Hãy thử lại.","Не удалось сохранить. Повторите попытку.");}
    private String reload(){return QaLocale.text(locale,"파일 목록을 불러오지 못했습니다 · 다시 시도","Could not load files · Retry","ファイルを取得できません · 再試行","获取文件失败 · 重试","無法載入檔案 · 重試","Không tải được tệp · Thử lại","Не удалось получить файлы · Повторить");}

    void bind(String id){
        if(Objects.equals(ticket,id))return;
        epoch++;main.removeCallbacks(later);
        if(dialog!=null)dialog.dismiss();
        files=Collections.emptyList();ticket=id;next=0;loading=retry=queued=false;
        render();refresh(false);
    }
    void resume(){visible=true;refresh(true);}
    void pause(){visible=false;main.removeCallbacks(later);}
    void destroy(){closed=true;pause();bind("");io.shutdownNow();}
    private String token(String id){
        String s=app.getSharedPreferences("tb371fc_report_relay_v1",0).getString("ticket/"+id,"");
        return s!=null&&s.matches("[0-9a-fA-F]{64}")?s:"";
    }
    void refresh(boolean event){
        if(closed||!visible||ticket.isEmpty())return;
        final String id=ticket,cap=token(id);
        if(cap.isEmpty()){files=Collections.emptyList();retry=false;render();return;}
        if(loading){queued|=event;return;}
        long now=SystemClock.elapsedRealtime();
        if(now<next){
            if(event){main.removeCallbacks(later);main.postDelayed(later,next-now);}
            return;
        }
        // Poll as a fallback every minute. Pushes, resume and manual refresh coalesce.
        main.removeCallbacks(later);next=now+3000;loading=true;
        int scope=epoch;
        io.execute(()->{
            List<Item> result=null;
            try {result=list(id,cap);}catch(Exception ignored){}
            List<Item> answer=result;
            main.post(()->{
                if(closed||scope!=epoch)return;
                loading=false;
                if(!cap.equals(token(id))){files=Collections.emptyList();retry=false;}
                else {retry=answer==null;if(!retry)files=answer;}
                render();
                if(queued){queued=false;refresh(true);}
            });
        });
    }
    void poll(){
        if(SystemClock.elapsedRealtime()>=next+57000)refresh(false);
    }
    private void showList(){
        if(dialog!=null||closed||host.isFinishing())return;
        ScrollView scroll=new ScrollView(host);
        rows=new LinearLayout(host);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);
        dialog=new AlertDialog.Builder(host).setTitle(title()).setView(scroll)
            .setNegativeButton(android.R.string.cancel,null).create();
        dialog.setOnDismissListener(d->{if(d==dialog){dialog=null;rows=null;}});
        render();dialog.show();
    }
    private void render(){
        boolean busy=ticket.equals(savingTicket)&&!savingId.isEmpty();
        bar.setVisibility(files.isEmpty()&&!retry&&!busy?View.GONE:View.VISIBLE);
        bar.setText(files.isEmpty()&&retry&&!busy?reload():title()+"  ("+files.size()+")   "+(busy?percent+"%":"›"));
        if(rows==null||dialog==null)return;
        rows.removeAllViews();
        if(retry||files.isEmpty()){
            TextView again=new TextView(dialog.getContext());
            again.setText(retry?reload():title()+" (0)");again.setPadding(dp(22),dp(18),dp(22),dp(18));
            again.setOnClickListener(v->refresh(true));rows.addView(again);
        }
        for(Item item:files){
            LinearLayout row=new LinearLayout(dialog.getContext());row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(22),dp(6),dp(12),dp(6));
            TextView name=new TextView(dialog.getContext());name.setTextSize(15);
            name.setText(item.name+"\n"+Formatter.formatFileSize(app,item.size));
            row.addView(name,new LinearLayout.LayoutParams(0,-2,1f));
            TextView action=new TextView(dialog.getContext());action.setGravity(Gravity.CENTER);
            action.setMinHeight(dp(48));action.setMinWidth(dp(56));action.setPadding(dp(8),0,dp(8),0);
            action.setTextColor(accent);action.setText(busy&&savingId.equals(item.id)?percent+"%":save());
            action.setContentDescription(action.getText()+" "+item.name);
            action.setOnClickListener(v->download(item));action.setEnabled(savingId.isEmpty());
            action.setAlpha(action.isEnabled()?1f:0.6f);row.addView(action);rows.addView(row);
        }
    }
    private void download(Item file){
        if(closed||!savingId.isEmpty()||!files.contains(file))return;
        final String id=ticket,cap=token(id);
        if(cap.isEmpty()){refresh(true);return;}
        savingId=file.id;savingTicket=id;percent=0;render();
        io.execute(()->{
            boolean ok=false;
            try{store(id,cap,file);ok=true;}catch(Exception ignored){}
            boolean success=ok;
            main.post(()->{
                if(closed)return;
                savingId=savingTicket="";render();
                if(ticket.equals(id))Toast.makeText(app,success?saved():failed(),Toast.LENGTH_LONG).show();
            });
        });
    }

    static String safeName(String raw){
        String name=raw.replaceAll("[\\p{C}/\\\\:*?\"<>|]","_").trim().replaceAll("^\\.+|[. ]+$","");
        if(name.isEmpty())return "download.bin";
        if(name.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?"))name="_"+name;
        if(name.getBytes(StandardCharsets.UTF_8).length>180){
            int dot=name.lastIndexOf('.');
            String suffix=dot>0&&name.substring(dot).matches("\\.[A-Za-z0-9]{1,12}")?name.substring(dot):"";
            int cut=name.offsetByCodePoints(0,Math.min(40,name.codePointCount(0,name.length())));
            name=name.substring(0,cut)+suffix;
        }
        return name;
    }
    static final class Item {
        final String id,name;final long size;
        Item(String key,String raw,long length)throws IOException{
            if(!key.matches("[0-9]{1,20}")||length<0||length>MAX)throw new IOException();
            id=key;name=safeName(raw);size=length;
        }
    }
    private HttpURLConnection open(String id,String cap,String fileId)throws Exception {
        URL url=BugReportRelay.endpoint(app);
        if(!"https".equalsIgnoreCase(url.getProtocol())||url.getUserInfo()!=null)throw new IOException();
        JSONObject request=new JSONObject().put("ticket_id",id).put("capability",cap);
        if(fileId!=null)request.put("file_id",fileId);
        byte[] body=request.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(15000);c.setReadTimeout(45000);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(body.length);
            c.setRequestProperty("X-TB371FC-Files",fileId==null?"list":"get");
            c.setRequestProperty("Content-Type","application/json");
            c.setRequestProperty("Accept-Encoding","identity");
            try(OutputStream out=c.getOutputStream()){out.write(body);}
            if(c.getResponseCode()!=200)throw new IOException();
            return c;
        }catch(Exception e){c.disconnect();throw e;}
    }
    private List<Item> list(String id,String cap)throws Exception{
        HttpURLConnection c=open(id,cap,null);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int count;
            while((count=in.read(buf))!=-1){
                if(out.size()+count>131072)throw new IOException();
                out.write(buf,0,count);
            }
            JSONArray data=new JSONObject(out.toString("UTF-8")).getJSONArray("files");
            List<Item> result=new ArrayList<>();Set<String> seen=new HashSet<>();
            for(int i=0;i<Math.min(20,data.length());i++){
                JSONObject item=data.getJSONObject(i);
                Object n=item.get("size");
                if(!(n instanceof Integer||n instanceof Long))continue;
                long size=((Number)n).longValue();
                String key=item.getString("id");
                if(size<0||size>MAX||!key.matches("[0-9]{1,20}")||!seen.add(key))continue;
                result.add(new Item(key,item.getString("name"),size));
            }
            return result;
        }finally{c.disconnect();}
    }
    interface Progress {void update(int value);}
    static void transfer(InputStream in,OutputStream out,long size,Progress report)throws IOException{
        if(size<0||size>MAX)throw new IOException();
        byte[] buf=new byte[65536];long total=0;int last=0;
        for(int n;(n=in.read(buf))!=-1;){
            if(Thread.currentThread().isInterrupted()||n>size-total)throw new IOException();
            out.write(buf,0,n);total+=n;
            int value=(int)(100*total/Math.max(size,1));
            if(value>=last+5){report.update(value);last=value;}
        }
        if(total!=size)throw new IOException();
    }
    private void store(String id,String cap,Item file)throws Exception{
        HttpURLConnection c=open(id,cap,file.id);
        ContentResolver resolver=app.getContentResolver();
        Uri pending=null;
        try{
            String type=c.getContentType();
            long length=c.getContentLengthLong();
            if(type==null||!"application/octet-stream".equalsIgnoreCase(type.split(";",2)[0].trim())
                    ||(length>=0&&length!=file.size))throw new IOException();
            ContentValues values=new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME,file.name);
            values.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/");
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            pending=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(pending==null)throw new IOException();
            try(InputStream in=c.getInputStream();OutputStream out=resolver.openOutputStream(pending,"w")){
                if(out==null)throw new IOException();
                transfer(in,out,file.size,value->main.post(()->{if(!closed){percent=value;render();}}));
            }
            if(Thread.currentThread().isInterrupted()||!cap.equals(token(id)))throw new IOException();
            values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(resolver.update(pending,values,null,null)!=1)throw new IOException();
            pending=null;
        }finally{
            c.disconnect();
            if(pending!=null)resolver.delete(pending,null,null);
        }
    }
}

