package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.regex.*;
import org.json.JSONObject;

/** Native rendering of a deliberately small, non-executable GitHub Markdown subset. */
final class OtaNoticeMarkdown {
 private static final int MAX_MD=196608,MAX_IMAGE=1500000,MAX_PICTURES=4;
 private static final long MAX_PIXELS=4000000L;
 private static final Executor IO=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"OTA-Notice-Markdown");t.setDaemon(true);return t;});
 private static final Pattern HEAD=Pattern.compile("^(#{1,6})[ \\t]+(.+)$");
 private static final Pattern ITEM=Pattern.compile("^(?:[-+*]|([0-9]{1,4})[.)])[ \\t]+(.+)$");
 private static final Pattern PHOTO=Pattern.compile("^!\\[([^\\]\\r\\n]{0,150})\\]\\(([^() \\t]{1,380})\\)$");
 private static final Pattern CALLOUT=Pattern.compile("^>\\s*\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\]\\s*$");
 private static final Pattern INLINE=Pattern.compile("\\*\\*([^*\\r\\n]+)\\*\\*|__([^_\\r\\n]+)__|`([^`\\r\\n]+)`");
 private OtaNoticeMarkdown(){}
 private static int dp(Activity a,int n){return OtaSurface.dp(a,n);}
 private static String local(Activity a,String ko,String en,String ja,String cn,String tw,String vi,String ru){
   return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),ko,en,ja,cn,tw,vi,ru);
 }
 private static byte[] read(String address,int max,boolean img)throws IOException{
   HttpsURLConnectionGuard guard=new HttpsURLConnectionGuard(address);
   HttpURLConnection c=guard.connection;
   try{
    int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);
    String type=c.getContentType();
    if(img&&(type==null||!type.toLowerCase(Locale.ROOT).startsWith("image/")))throw new IOException("not raster");
    if(c.getContentLengthLong()>max)throw new IOException("too large");
    try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
      byte[] buf=new byte[8192];int n;while((n=input.read(buf))!=-1){if(out.size()+n>max)throw new IOException("too large");out.write(buf,0,n);}return out.toByteArray();
    }
   }finally{c.disconnect();}
 }
 private static final class HttpsURLConnectionGuard{
  final HttpURLConnection connection;
  HttpsURLConnectionGuard(String url)throws IOException{
   URL target=new URL(url);
   if(!"https".equals(target.getProtocol())||!"raw.githubusercontent.com".equals(target.getHost()))throw new IOException("unexpected origin");
   connection=(HttpURLConnection)target.openConnection();
   connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(7500);connection.setReadTimeout(9000);
   connection.setRequestProperty("Cache-Control","no-store");
  }
 }
 static void show(Activity a,LinearLayout view,JSONObject row,String fallback,String root,BooleanSupplier active){
   String path=OtaPublicFeed.localized(row,"body_path",OtaPublicFeed.lang(a));
   String document=NoticeMarkdownPath.resolve(root,null,path,false);
   if(document==null){render(a,view,fallback,root,null,active);return;}
   TextView loading=paragraph(a,OtaPublicFeed.label(a,10),15,OtaSurface.muted(OtaSurface.night(a)));
   view.addView(loading);
   IO.execute(()->{
    String markdown=null;
    try{markdown=new String(read(document,MAX_MD,false),StandardCharsets.UTF_8);}catch(Exception ignored){}
    final String parsed=markdown;
    a.runOnUiThread(()->{
      if(!active.getAsBoolean())return;
      view.removeAllViews();
      if(parsed==null){view.addView(paragraph(a,OtaPublicFeed.label(a,7),14,OtaSurface.muted(OtaSurface.night(a))));}
      render(a,view,parsed==null?fallback:parsed,root,parsed==null?null:document.substring(root.length()),active);
    });
   });
 }
 private static TextView paragraph(Activity a,String text,int size,int color){
   TextView v=new TextView(a);v.setText(ReleaseMarkdown.inline(text));v.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());v.setTextSize(size);v.setTextColor(color);
   v.setPadding(0,dp(a,4),0,dp(a,4));v.setLineSpacing(dp(a,3),1);v.setTextIsSelectable(true);
   return v;
 }
 private static int color(String type,boolean dark){
   switch(type){
    case "TIP":return dark?0xff57ab5a:0xff1a7f37;
    case "IMPORTANT":return dark?0xffa371f7:0xff7846d0;
    case "WARNING":return dark?0xffd29922:0xff885600;
    case "CAUTION":return dark?0xfff85149:0xffcf222e;
    default:return dark?0xff58a6ff:0xff0969da;
   }
 }
 private static String alertLabel(Activity a,String type){
   switch(type){
     case "TIP":return local(a,"팁","Tip","ヒント","提示","提示","Mẹo","Совет");
     case "IMPORTANT":return local(a,"중요","Important","重要","重要","重要","Quan trọng","Важно");
     case "WARNING":return local(a,"경고","Warning","警告","警告","警告","Cảnh báo","Предупреждение");
     case "CAUTION":return local(a,"주의","Caution","注意","注意","注意","Thận trọng","Осторожно");
     default:return local(a,"안내","Note","補足","说明","說明","Ghi chú","Примечание");
   }
 }
 static void render(Activity a,LinearLayout view,String raw,String root,String doc,BooleanSupplier active){
   boolean dark=OtaSurface.night(a);int ink=OtaSurface.ink(dark);
   String limited=raw.length()>MAX_MD?raw.substring(0,MAX_MD):raw;
   String[] lines=limited.split("\\r?\\n",-1);
   StringBuilder body=new StringBuilder();int pictures=0;
   for(int i=0;i<lines.length&&i<600;i++){
    String line=lines[i],trim=line.trim();
    if(trim.startsWith("```")||trim.startsWith("~~~")){
      flush(a,view,body,ink);String delimiter=trim.substring(0,3);
      StringBuilder code=new StringBuilder();
      while(++i<lines.length&&!lines[i].trim().startsWith(delimiter)){
        if(code.length()>0)code.append('\n');code.append(lines[i]);
      }
      ReleaseMarkdown.code(a,view,code.toString(),ink,dark);continue;
    }
    if(i+1<lines.length&&ReleaseMarkdown.tableStart(line,lines[i+1])){
      flush(a,view,body,ink);i=ReleaseMarkdown.table(a,view,lines,i,ink,dark);continue;
    }
    if(trim.matches("-{3,}|_{3,}|\\*{3,}")){
      flush(a,view,body,ink);ReleaseMarkdown.rule(a,view,dark,2);continue;
    }
    if(trim.startsWith(">")&&!CALLOUT.matcher(trim).matches()){
      flush(a,view,body,ink);
      TextView quote=paragraph(a,trim.substring(1).trim(),15,OtaSurface.muted(dark));
      quote.setPadding(dp(a,12),dp(a,6),dp(a,8),dp(a,6));
      quote.setBackgroundColor(dark?0xff29323b:0xffeff3f7);view.addView(quote);continue;
    }
    Matcher mark=CALLOUT.matcher(trim),head=HEAD.matcher(trim),item=ITEM.matcher(trim),photo=PHOTO.matcher(trim);
    if(mark.matches()){
      flush(a,view,body,ink);String type=mark.group(1);StringBuilder message=new StringBuilder();
      while(i+1<lines.length&&i+1<600&&lines[i+1].trim().startsWith(">")&&!CALLOUT.matcher(lines[i+1].trim()).matches()){
        if(message.length()>0)message.append('\n');message.append(lines[++i].trim().substring(1).trim());
      }
      LinearLayout callout=new LinearLayout(a);callout.setOrientation(LinearLayout.HORIZONTAL);int accent=color(type,dark);
      GradientDrawable border=OtaSurface.shape(a,OtaSurface.page(dark),10,OtaSurface.border(dark));callout.setBackground(border);
      View stripe=new View(a);stripe.setBackgroundColor(accent);callout.addView(stripe,new LinearLayout.LayoutParams(dp(a,4),-1));
      LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(a,10),dp(a,6),dp(a,8),dp(a,6));
      TextView tag=paragraph(a,alertLabel(a,type),14,accent);tag.setTypeface(Typeface.DEFAULT_BOLD);tag.setAccessibilityHeading(true);box.addView(tag);
      box.addView(paragraph(a,message.toString(),16,ink));callout.addView(box,new LinearLayout.LayoutParams(0,-2,1));
      LinearLayout.LayoutParams margin=new LinearLayout.LayoutParams(-1,-2);margin.setMargins(0,dp(a,6),0,dp(a,6));view.addView(callout,margin);
    }else if(head.matches()){
      flush(a,view,body,ink);TextView h=paragraph(a,head.group(2),Math.max(16,30-3*head.group(1).length()),ink);
      h.setTypeface(Typeface.DEFAULT_BOLD);h.setAccessibilityHeading(true);h.setPadding(0,dp(a,14),0,dp(a,6));view.addView(h);if(head.group(1).length()<=2)ReleaseMarkdown.rule(a,view,dark,1);
    }else if(photo.matches()){
      flush(a,view,body,ink);picture(a,view,photo.group(1),pictures++<MAX_PICTURES?NoticeMarkdownPath.resolve(root,doc,photo.group(2),true):null,active);
    }else if(item.matches()){
      flush(a,view,body,ink);TextView row=paragraph(a,(item.group(1)==null?"• ":item.group(1)+". ")+item.group(2).replaceFirst("^\\[ \\] ","☐ ").replaceFirst("^\\[[xX]\\] ","☑ "),16,ink);
      row.setPadding(dp(a,10+Math.min(36,(line.length()-trim.length())*5)),dp(a,4),0,dp(a,4));view.addView(row);
    }else if(trim.isEmpty())flush(a,view,body,ink);
    else{if(body.length()>0)body.append('\n');body.append(line);}
   }
   flush(a,view,body,ink);
 }
 private static void flush(Activity a,LinearLayout view,StringBuilder body,int ink){
   if(body.length()==0)return;view.addView(paragraph(a,body.toString(),16,ink));body.setLength(0);
 }
 private static void picture(Activity a,LinearLayout view,String alt,String address,BooleanSupplier active){
   String name=alt.isEmpty()?local(a,"공지 이미지","Notice image","お知らせの画像","公告图片","公告圖片","Ảnh thông báo","Изображение объявления"):alt;
   String missing=local(a,"이미지를 표시할 수 없습니다","Image unavailable","画像を表示できません","无法显示图片","無法顯示圖片","Không hiển thị được ảnh","Не удалось показать изображение");
   TextView status=paragraph(a,address==null?name+" · "+missing:name+" · "+OtaPublicFeed.label(a,10),14,OtaSurface.muted(OtaSurface.night(a)));view.addView(status);
   if(address==null)return;
   IO.execute(()->{
      Bitmap decoded=null;
      try{
        byte[] bytes=read(address,MAX_IMAGE,true);BitmapFactory.Options dimensions=new BitmapFactory.Options();
        dimensions.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,dimensions);
        if(dimensions.outWidth>0&&dimensions.outHeight>0&&(long)dimensions.outWidth*dimensions.outHeight<=MAX_PIXELS
            &&dimensions.outMimeType!=null&&dimensions.outMimeType.matches("image/(png|jpeg|webp)")){
           BitmapFactory.Options opts=new BitmapFactory.Options();
           while(Math.max(dimensions.outWidth,dimensions.outHeight)/(Math.max(1,opts.inSampleSize))>1280)
                opts.inSampleSize=opts.inSampleSize<=1?2:opts.inSampleSize*2;
           decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        }
      }catch(Exception|OutOfMemoryError ignored){}
      final Bitmap bitmap=decoded;
      a.runOnUiThread(()->{
        if(!active.getAsBoolean()){if(bitmap!=null)bitmap.recycle();return;}
        if(bitmap==null){status.setText(name+" · "+missing);return;}
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setAdjustViewBounds(true);image.setMaxHeight(dp(a,320));
        image.setImageBitmap(bitmap);image.setContentDescription(name);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        int i=view.indexOfChild(status);if(i<0)return;view.removeView(status);
        view.addView(image,i,new LinearLayout.LayoutParams(-1,-2));
      });
   });
 }
}
