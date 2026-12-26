package dev.fluxwave.play;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.animation.PathInterpolator;

final class Expressive {
    static final PathInterpolator SETTLE = new PathInterpolator(.22f,.82f,.19f,1f);
    static GradientDrawable corners(Main a,int color,int tl,int tr,int br,int bl){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);
        d.setCornerRadii(new float[]{a.dp(tl),a.dp(tl),a.dp(tr),a.dp(tr),a.dp(br),a.dp(br),a.dp(bl),a.dp(bl)});
        return d;
    }
    static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
            Math.round(Color.green(a)*(1-t)+Color.green(b)*t),Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
    static class Toggle extends View {
        final Main host;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path check=new Path();
        float progress;
        ValueAnimator motion;
        Toggle(Main host,boolean checked){
            super(host);this.host=host;progress=checked?1:0;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void change(boolean checked){
            if(motion!=null)motion.cancel();
            float end=checked?1:0;
            if(host.enabled("reduce")||!ValueAnimator.areAnimatorsEnabled()){progress=end;invalidate();return;}
            motion=ValueAnimator.ofFloat(progress,end);
            motion.setDuration(190);motion.setInterpolator(new PathInterpolator(.18f,0,.12f,1));
            motion.addUpdateListener(a->{progress=(float)a.getAnimatedValue();invalidate();});motion.start();
        }
        protected void onDetachedFromWindow(){if(motion!=null)motion.cancel();super.onDetachedFromWindow();}
        protected void onDraw(Canvas c){
            c.save();c.scale(getWidth()/52f,getHeight()/32f);
            if(getLayoutDirection()==LAYOUT_DIRECTION_RTL){c.translate(52,0);c.scale(-1,1);}
            float t=progress;
            int border=mix(host.surface,host.sub,.72f);
            paint.setStyle(Paint.Style.FILL);paint.setColor(mix(border,host.tint,t));
            c.drawRoundRect(0,0,52,32,16,16,paint);
            paint.setColor(mix(host.card,host.tint,t));c.drawRoundRect(2,2,50,30,14,14,paint);
            float x=16+20*t;
            paint.setColor(mix(border,host.on,t));c.drawCircle(x,16,8+4*t,paint);
            if(t>.42f){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.3f);
                paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(host.tint);paint.setAlpha(Math.round(255*(t-.42f)/.58f));
                if(getLayoutDirection()==LAYOUT_DIRECTION_RTL)c.scale(-1,1,x,16);
                check.rewind();check.moveTo(x-5,16);check.lineTo(x-1,20);check.lineTo(x+5.5f,12.5f);c.drawPath(check,paint);
            }
            c.restore();
        }
    }

    static class Meter extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF arc=new RectF();
        final int color,track;
        final float ratio;
        Meter(Main a,int color,int track,float ratio){
            super(a);this.color=color;this.track=track;this.ratio=Math.max(0,Math.min(1,ratio));
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStyle(Paint.Style.STROKE);
        }
        protected void onDraw(Canvas c){
            float r=Math.min(getWidth(),getHeight())/2f,stroke=r*.18f;
            c.save();c.translate(getWidth()*.5f,getHeight()*.5f);
            paint.setStrokeWidth(stroke);
            r-=stroke*.6f;arc.set(-r,-r,r,r);
            paint.setColor(track);c.drawCircle(0,0,r,paint);
            if(ratio>0){paint.setColor(color);c.drawArc(arc,-90,360*ratio,false,paint);}
            c.restore();
        }
    }
}
