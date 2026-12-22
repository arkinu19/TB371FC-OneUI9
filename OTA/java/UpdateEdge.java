package com.idm.fotaagent.enabler.ui.userinit;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

/** Foreground only. Keep the existing ripple, outline, padding and touch target. */
final class UpdateEdge extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF frame=new RectF();
    private final Matrix matrix=new Matrix();
    private final Runnable tick=this::invalidateSelf;
    private final float dp;
    private final boolean pill;
    private float period;
    private LinearGradient colors;

    private UpdateEdge(View view, boolean pill){
        dp=view.getResources().getDisplayMetrics().density;
        this.pill=pill;
        paint.setStyle(Paint.Style.STROKE);
    }
    static void show(View view,boolean on,boolean pill){
        if(view==null)return;
        Drawable current=view.getForeground();
        if(on && !(current instanceof UpdateEdge))view.setForeground(new UpdateEdge(view,pill));
        if(!on && current instanceof UpdateEdge){
            UpdateEdge old=(UpdateEdge)current;
            old.unscheduleSelf(old.tick);
            view.setForeground(null);
        }
    }
    @Override protected void onBoundsChange(Rect rect){
        frame.set(rect);
        frame.inset(dp*2,dp*2);
        period=Math.max(1,rect.width()*.85f);
        colors=new LinearGradient(0,0,period,0,new int[]{
            0xffff345a,0xffff9828,0xffffdf36,0xff26db80,0xff00cfff,
            0xff416aff,0xffad4cff,0xffff345a},null,Shader.TileMode.REPEAT);
        paint.setShader(colors);
    }
    @Override public void draw(Canvas canvas){
        if(colors==null||frame.isEmpty()||!isVisible())return;
        boolean move=ValueAnimator.areAnimatorsEnabled();
        long now=SystemClock.uptimeMillis();
        matrix.setTranslate(move?period*(now%4200)/4200f:0,0);
        colors.setLocalMatrix(matrix);
        float r=pill?frame.height()/2:dp*17;
        stroke(canvas,r,10,32);
        stroke(canvas,r,5,72);
        stroke(canvas,r,2,250);
        if(move)scheduleSelf(tick,now+33);
    }
    private void stroke(Canvas c,float r,float width,int alpha){
        paint.setStrokeWidth(dp*width);
        paint.setAlpha(alpha);
        c.drawRoundRect(frame,r,r,paint);
    }
    @Override public void setAlpha(int value){ }
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
