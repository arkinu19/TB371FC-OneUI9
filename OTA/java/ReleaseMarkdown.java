package com.idm.fotaagent.enabler.ui.userinit;
import android.app.Activity;
import android.graphics.Typeface;
import android.text.*;
import android.text.style.*;
import android.widget.*;
import android.view.View;
import java.util.regex.*;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;

final class ReleaseMarkdown {
 static int dp(Activity a,int n){return OtaSurface.dp(a,n);}
 static void bind(Activity a,LinearLayout box,JSONObject row,String version,String fallback,boolean test,BooleanSupplier visible,Runnable show){
  String ver=row==null?version:row.optString("version_name",version);
  String initial=fallback;
  Object token=new Object();box.setTag(token);
  BooleanSupplier valid=()->box.getTag()==token&&!a.isFinishing()&&!a.isDestroyed()&&visible.getAsBoolean();
  String root=OtaPublicFeed.base(test),doc="release-notes/"+ver+"/"+OtaPublicFeed.lang(a)+".md";
  box.removeAllViews();
  OtaNoticeMarkdown.render(a,box,initial==null?"":initial,root,doc,valid);
  if(ver!=null){
   OtaPublicFeed.fetchPublishedNotes(a,ver,test,md->{
    if(valid.getAsBoolean()&&md!=null&&md.length()<=196608&&!md.trim().isEmpty()&&!md.equals(initial)){
     show.run();box.removeAllViews();OtaNoticeMarkdown.render(a,box,md,root,doc,valid);
    }
   });
  }
 }
 static final Pattern INLINE=Pattern.compile("\\[([^\\]\\n]{1,300})\\]\\((https://[^\\s()<>]{1,1000})\\)|\\*\\*([^*\\n]+)\\*\\*|__([^_\\n]+)__|`([^`\\n]+)`|~~([^~\\n]+)~~|(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)");
 static SpannableStringBuilder inline(String text){
  String raw=text.replaceAll("(?i)<br\\s*/?>","\n").replaceAll("(?i)</?(b|strong)>","**").replace("&amp;","&").replace("&lt;","<").replace("&gt;",">");
  Matcher m=INLINE.matcher(raw);SpannableStringBuilder out=new SpannableStringBuilder();int pos=0;
  while(m.find()){
   out.append(raw,pos,m.start());int g=1;while(m.group(g)==null)g++;
   int start=out.length();out.append(m.group(g));pos=m.end();
   Object style;
   if(g==1){
    try{java.net.URI u=new java.net.URI(m.group(2));
     if(u.getHost()==null||u.getRawUserInfo()!=null||u.getPort()!=-1)continue;
     style=new URLSpan(m.group(2));
    }catch(Exception e){continue;}
   }else if(g==5)style=new TypefaceSpan("monospace");
   else if(g==6)style=new StrikethroughSpan();
   else style=new StyleSpan(g==7?Typeface.ITALIC:Typeface.BOLD);
   out.setSpan(style,start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
   if(g==5)out.setSpan(new BackgroundColorSpan(0x22788897),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  }
  out.append(raw,pos,raw.length());return out;
 }
 static String[] cells(String s){
  s=s.trim();if(s.startsWith("|"))s=s.substring(1);
  if(s.endsWith("|")&&!s.endsWith("\\|"))s=s.substring(0,s.length()-1);
  String[] v=s.split("(?<!\\\\)\\|",-1);
  for(int i=0;i<v.length;i++)v[i]=v[i].trim().replace("\\|","|");
  return v;
 }
 static boolean tableStart(String header,String sep){
  if(!header.contains("|")||!sep.contains("|"))return false;
  String[] v=cells(sep);
  if(v.length==0||v.length>12||v.length!=cells(header).length)return false;
  for(String x:v)if(!x.matches(":?-{3,}:?"))return false;
  return true;
 }
 static int table(Activity a,LinearLayout parent,String[] lines,int start,int ink,boolean dark){
  HorizontalScrollView sc=new HorizontalScrollView(a);sc.setFillViewport(true);
  TableLayout grid=new TableLayout(a);grid.setStretchAllColumns(true);
  grid.setBackgroundColor(OtaSurface.border(dark));grid.setPadding(1,1,1,1);
  String[] align=cells(lines[start+1]);int i=start;
  while(i<lines.length&&i<start+102&&lines[i].contains("|")){
   if(i==start+1){i++;continue;}
   String[] fields=cells(lines[i]);TableRow tr=new TableRow(a);
   int color=i==start?(dark?0xff283448:0xffeaf0f8):((i-start)%2==0?OtaSurface.card(dark):OtaSurface.page(dark));
   for(int j=0;j<align.length;j++){
    TextView v=new TextView(a);v.setText(inline(j<fields.length?fields[j]:""));v.setTextColor(ink);
    v.setTextSize(14);v.setTextIsSelectable(true);v.setBackgroundColor(color);
    v.setMaxWidth(dp(a,j==0?175:315));v.setPadding(dp(a,11),dp(a,9),dp(a,11),dp(a,9));
    if(align[j].endsWith(":"))v.setGravity(align[j].startsWith(":")?17:android.view.Gravity.END);
    if(i==start){v.setTypeface(Typeface.DEFAULT_BOLD);v.setAccessibilityHeading(true);}
    TableRow.LayoutParams lp=new TableRow.LayoutParams(-2,-1);lp.setMargins(1,1,1,1);tr.addView(v,lp);
   }
   grid.addView(tr);i++;
  }
  sc.addView(grid);parent.addView(sc,new LinearLayout.LayoutParams(-1,-2));return i-1;
 }
 static void rule(Activity a,LinearLayout box,boolean dark,int weight){
  View v=new View(a);v.setBackgroundColor(OtaSurface.border(dark));
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(a,weight));
  p.setMargins(0,dp(a,7),0,dp(a,10));box.addView(v,p);
 }
 static void code(Activity a,LinearLayout box,String text,int ink,boolean dark){
  TextView v=new TextView(a);v.setText(text);v.setTextIsSelectable(true);v.setTextColor(ink);
  v.setTypeface(Typeface.MONOSPACE);v.setTextSize(14);int p=dp(a,12);v.setPadding(p,p,p,p);
  HorizontalScrollView sc=new HorizontalScrollView(a);sc.setFillViewport(true);
  sc.setBackground(OtaSurface.shape(a,OtaSurface.page(dark),8,OtaSurface.border(dark)));sc.addView(v);box.addView(sc);
 }
}
