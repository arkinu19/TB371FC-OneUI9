package com.idm.fotaagent.enabler.ui.userinit;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

/** Shared presentation for OTA-owned screens. Never intercepts navigation or actions. */
final class OtaSurface {
 static boolean night(Context c){return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;}
 static int page(boolean n){return n?0xff151922:0xffeef2f7;}
 static int card(boolean n){return n?0xff202632:Color.WHITE;}
 static int ink(boolean n){return n?0xfff4f6fc:0xff0f172a;}
 static int muted(boolean n){return n?0xffb0bbce:0xff475569;}
 static int border(boolean n){return n?0xff2e3748:0xffd6dfec;}
 static int divider(boolean n){return n?0xff353d4c:0xffdce3ee;}
 static int accent(boolean n){return n?0xff9bc3ff:0xff1d4ed8;}
 static int dp(Context c,int x){return Math.round(c.getResources().getDisplayMetrics().density*x);}
 static GradientDrawable shape(Context c,int color,int radius,int line){
   GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));
   if(line!=0)d.setStroke(dp(c,1),line);return d;
 }
 static void panel(Window w,Context c){if(w!=null)w.setDimAmount(.40f);}
 static void header(TextView view,boolean n){
   view.setTextSize(22);view.setTextColor(ink(n));
   view.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));view.setAccessibilityHeading(true);
 }
 static void control(View view,CharSequence label,boolean n){
   Context c=view.getContext();view.setMinimumWidth(dp(c,44));view.setMinimumHeight(dp(c,44));
   view.setFocusable(true);view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
   if(label!=null)view.setContentDescription(label);
   view.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x335478b9),shape(c,card(n),24,border(n)),null));
 }
 static AlertDialog.Builder dialog(Context c){return new Builder(c);}
 private static final class Builder extends AlertDialog.Builder {
   Builder(Context c){super(c,android.R.style.Theme_DeviceDefault_Dialog_Alert);}
   @Override public AlertDialog create(){
     AlertDialog d=super.create();Window w=d.getWindow();if(w==null)return d;
     View decor=w.getDecorView();
     decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
       @Override public void onViewAttachedToWindow(View v){v.post(()->{if(d.isShowing())decorate(d);});}
       @Override public void onViewDetachedFromWindow(View v){}
     });
     return d;
   }
 }
 private static void decorate(AlertDialog d){
   Context c=d.getContext();boolean n=night(c);Window w=d.getWindow();if(w==null)return;
   panel(w,c);
   w.setBackgroundDrawable(new InsetDrawable(shape(c,card(n),28,border(n)),dp(c,8)));
   View decor=w.getDecorView();
   int androidTitle=c.getResources().getIdentifier("alertTitle","id","android");
   View title=androidTitle==0?null:decor.findViewById(androidTitle);
   if(title instanceof TextView){
     header((TextView)title,n);
   }
   View message=decor.findViewById(android.R.id.message);
   if(message instanceof TextView){TextView m=(TextView)message;m.setTextColor(ink(n));m.setLineSpacing(dp(c,2),1f);}
   for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
     Button b=d.getButton(which);if(b==null)continue;
     b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{muted(n),accent(n)}));
   }
   ListView list=d.getListView();
   if(list!=null){list.setDivider(new android.graphics.drawable.ColorDrawable(divider(n)));list.setDividerHeight(dp(c,1));list.setClipToPadding(false);}
 }
}
