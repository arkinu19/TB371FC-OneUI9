package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** The same measured, scrollable surface for settings and one-tap actions. */
final class OtaPicker {
    interface Pick { void select(int position); }
    private OtaPicker() {}
    static int dp(Activity a,int n){return OtaSurface.dp(a,n);}
    static void show(Activity a,View anchor,String title,CharSequence[] items,int selected,Pick action){
        choices(a,anchor,title,null,items,selected,action);
    }
    static PopupWindow choices(Activity a,View anchor,String title,String hint,CharSequence[] items,int selected,Pick action){
        if(a.isDestroyed()||a.isFinishing()||items.length==0)return null;
        boolean night=OtaSurface.night(a);
        LinearLayout list=new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        int p=dp(a,20);
        list.setPadding(p,0,p,p/2);
        if(hint!=null){
            TextView description=new TextView(a);
            description.setText(hint);description.setTextSize(14);description.setTextColor(OtaSurface.muted(night));
            description.setPadding(0,0,0,p/2);list.addView(description,-1,-2);
        }
        PopupWindow[] current={null};
        for(int i=0;i<items.length;i++){
            final int index=i;
            TextView item;
            if(selected>=0){
                RadioButton radio=new RadioButton(a);
                radio.setChecked(i==selected);
                radio.setButtonTintList(ColorStateList.valueOf(i==selected?OtaSurface.accent(night):OtaSurface.muted(night)));
                item=radio;
            }else item=new TextView(a);
            item.setText(items[i]);item.setTextSize(16);
            item.setTextColor(i==selected?OtaSurface.accent(night):OtaSurface.ink(night));
            item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            item.setPaddingRelative(dp(a,8),dp(a,10),dp(a,8),dp(a,10));
            item.setMinHeight(dp(a,50));item.setFocusable(true);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x305478b9),null,OtaSurface.shape(a,Color.WHITE,12,0)));
            item.setOnClickListener(v->{
                if(current[0]==null||!current[0].isShowing())return;
                current[0].dismiss();
                if(!a.isFinishing()&&!a.isDestroyed())action.select(index);
            });
            list.addView(item,-1,-2);
        }
        current[0]=open(a,anchor,list,title,360,-1,-1);
        return current[0];
    }

    static PopupWindow open(Activity a,View row,LinearLayout content,String title,int widthDp,int tx,int ty){
        if(!row.isAttachedToWindow()||a.isDestroyed()||a.isFinishing())return null;
        View root=row.getRootView();
        int[] origin=new int[2],at=new int[2];
        root.getLocationOnScreen(origin);row.getLocationOnScreen(at);
        Rect visible=new Rect();row.getWindowVisibleDisplayFrame(visible);
        WindowInsets in=root.getRootWindowInsets();
        Insets bars=in==null?Insets.NONE:in.getInsets(WindowInsets.Type.systemBars()
                |WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
        if(!visible.intersect(origin[0]+bars.left,origin[1]+bars.top,
                origin[0]+root.getWidth()-bars.right,origin[1]+root.getHeight()-bars.bottom))return null;
        int margin=Math.min(dp(a,10),Math.min(visible.width(),visible.height())/8);
        visible.inset(margin,margin);
        boolean n=OtaSurface.night(a);
        int top=Math.max(content.getPaddingTop(),dp(a,16));
        content.setPadding(content.getPaddingLeft(),top,content.getPaddingRight(),content.getPaddingBottom());
        TextView header=new TextView(a);header.setText(title);header.setTextSize(18);
        header.setTextColor(OtaSurface.ink(n));header.setTypeface(Typeface.create("sans-serif-medium",0));
        header.setAccessibilityHeading(true);header.setPadding(0,dp(a,3),0,dp(a,12));content.addView(header,0,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(a);scroll.setAccessibilityPaneTitle(title);
        scroll.setVerticalScrollBarEnabled(true);scroll.addView(content,new FrameLayout.LayoutParams(-1,-2));
        int width=Math.min(dp(a,widthDp),visible.width());
        scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(visible.height(),View.MeasureSpec.AT_MOST));
        int x=at[0]+(tx<0?row.getWidth()/2:tx), y=at[1]+(ty<0?row.getHeight()/2:ty);
        MenuBounds bounds=new MenuBounds(visible.width(),visible.height(),x-visible.left,y-visible.top,
                width,scroll.getMeasuredHeight(),dp(a,8));
        PopupWindow menu=new PopupWindow(scroll,bounds.width,bounds.height,true);
        menu.setBackgroundDrawable(OtaSurface.shape(a,OtaSurface.card(n),20,OtaSurface.border(n)));
        scroll.setBackground(OtaSurface.shape(a,OtaSurface.card(n),20,OtaSurface.border(n)));
        scroll.setClipToOutline(true);menu.setElevation(dp(a,12));menu.setOutsideTouchable(true);menu.setIsClippedToScreen(true);
        View.OnAttachStateChangeListener cleanup=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){menu.dismiss();}
        };
        row.addOnAttachStateChangeListener(cleanup);
        menu.setOnDismissListener(()->row.removeOnAttachStateChangeListener(cleanup));
        menu.showAsDropDown(row,visible.left+bounds.x-at[0],visible.top+bounds.y-at[1]-row.getHeight(),Gravity.LEFT);
        return menu;
    }
}
