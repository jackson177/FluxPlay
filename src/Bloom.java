package dev.fluxwave.play;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** A lobed silhouette cached at the actual bounds of the control. */
final class Bloom extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final int petals;
    Bloom(int color,int count){paint.setColor(color);petals=count;}
    @Override protected void onBoundsChange(Rect b){
        path.rewind();
        for(int i=0;i<180;i++){
            double angle=i*Math.PI/90;
            double radius=Math.min(b.width(),b.height())*(.468+.031*Math.cos(angle*petals));
            float x=b.exactCenterX()+(float)(radius*Math.cos(angle));
            float y=b.exactCenterY()+(float)(radius*Math.sin(angle));
            if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
        }
        path.close();
    }
    @Override public void draw(Canvas c){c.drawPath(path,paint);}
    @Override public void setAlpha(int a){paint.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    static void pop(Main a,View v){
        if(!a.motion())return;
        v.animate().cancel();
        v.setRotation(-16);v.setScaleX(.72f);v.setScaleY(.72f);
        v.animate().rotation(0).scaleX(1).scaleY(1).setDuration(a.ms(430))
            .setInterpolator(new android.view.animation.OvershootInterpolator(2.1f)).start();
    }
}
