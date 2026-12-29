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
 static final Pattern INLINE_STYLE=Pattern.compile("\\*\\*([^*\\n]+)\\*\\*|__([^_\\n]+)__|~~([^~\\n]+)~~|(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)");
 static SpannableStringBuilder inline(String text){
  if(text==null||text.isEmpty())return new SpannableStringBuilder();
  String raw=text.replaceAll("(?i)<br\\s*/?>","\n").replaceAll("(?i)</?(b|strong)>","**");
  SpannableStringBuilder out=new SpannableStringBuilder();
  String[] pair=new String[2];
  int len=raw.length(),plainStart=0,i=0;
  while(i<len){
   char c=raw.charAt(i);
   if(c=='`'&&!WebLinkParser.isEscaped(raw,i)){
    int close=raw.indexOf('`',i+1);
    int nl=raw.indexOf('\n',i+1);
    if(close>i+1&&(nl<0||close<nl)){
     appendStyled(out,raw.substring(plainStart,i));
     int start=out.length();
     out.append(WebLinkParser.decodeHtmlEntities(raw.substring(i+1,close)));
     out.setSpan(new TypefaceSpan("monospace"),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
     out.setSpan(new BackgroundColorSpan(0x22788897),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
     i=close+1;plainStart=i;continue;
    }
   }
   if(c=='!'&&i+1<len&&raw.charAt(i+1)=='['){
    int imgEnd=WebLinkParser.matchMarkdownImageEnd(raw,i);
    if(imgEnd>i){
     appendStyled(out,raw.substring(plainStart,i));
     out.append(WebLinkParser.decodeHtmlEntities(raw.substring(i,imgEnd)));
     i=imgEnd;plainStart=i;continue;
    }
   }
   if(c=='['){
    int mdEnd=WebLinkParser.matchMarkdownLinkEnd(raw,i,pair);
    if(mdEnd>i){
     appendStyled(out,raw.substring(plainStart,i));
     int start=out.length();
     appendStyledNoLinks(out,pair[0]);
     String safe=WebLinkParser.normalizeUrl(pair[1],true);
     if(safe!=null&&out.length()>start){
      out.setSpan(new OtaLinks.SafeUrlSpan(safe),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
     }
     i=mdEnd;plainStart=i;continue;
    }
   }
   if(c=='<'&&i+3<len&&(raw.charAt(i+1)=='a'||raw.charAt(i+1)=='A')){
    int aEnd=WebLinkParser.matchHtmlAnchorEnd(raw,i,pair);
    if(aEnd>i){
     appendStyled(out,raw.substring(plainStart,i));
     int start=out.length();
     appendStyledNoLinks(out,pair[0]);
     String safe=WebLinkParser.normalizeUrl(pair[1],true);
     if(safe!=null&&out.length()>start){
      out.setSpan(new OtaLinks.SafeUrlSpan(safe),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
     }
     i=aEnd;plainStart=i;continue;
    }
   }
   i++;
  }
  appendStyled(out,raw.substring(plainStart,len));
  return out;
 }
 private static void appendStyled(SpannableStringBuilder out,String segment){
  if(segment.isEmpty())return;
  int segBase=out.length();
  appendStyledNoLinks(out,segment);
  java.util.List<WebLinkParser.Span> bare=WebLinkParser.findBareLinks(out,segBase,out.length(),true);
  for(WebLinkParser.Span sp:bare){
   out.setSpan(new OtaLinks.SafeUrlSpan(sp.url),sp.start,sp.end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  }
 }
 private static void appendStyledNoLinks(SpannableStringBuilder out,String segment){
  if(segment.isEmpty())return;
  String decoded=WebLinkParser.decodeHtmlEntities(segment);
  Matcher m=INLINE_STYLE.matcher(decoded);int pos=0;
  while(m.find()){
   out.append(decoded,pos,m.start());
   int g=1;while(m.group(g)==null)g++;
   int start=out.length();out.append(m.group(g));pos=m.end();
   Object style=g==3?new StrikethroughSpan():new StyleSpan(g==4?Typeface.ITALIC:Typeface.BOLD);
   out.setSpan(style,start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  }
  out.append(decoded,pos,decoded.length());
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
    TextView v=new TextView(a);v.setTextColor(ink);
    v.setTextSize(14);v.setTextIsSelectable(true);v.setBackgroundColor(color);
    OtaLinks.apply(v,inline(j<fields.length?fields[j]:""),OtaSurface.accent(dark));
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
