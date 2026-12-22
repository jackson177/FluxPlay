package dev.fluxwave.play;

import android.animation.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

/** Only the currently selected hero can color Home, even if a different image finishes later. */
final class HomeArt extends ImageView {
    final Main host;
    Bitmap source;
    HomeArt(Main host){super(host);this.host=host;}
    @Override public void setImageBitmap(Bitmap b){
        super.setImageBitmap(b);source=b;
        if(host.selectedArt==this)update();
    }
    void select(){
        if(host.tab!=0)return;
        if(host.selectedArt!=null&&host.selectedArt!=this)host.selectedArt.stop();
        if(host.enabled("liveArt")&&host.motion()&&drift==null){
            drift=ValueAnimator.ofFloat(1,1.065f);drift.setDuration(11000);
            drift.setRepeatCount(ValueAnimator.INFINITE);drift.setRepeatMode(ValueAnimator.REVERSE);
            drift.addUpdateListener(a->{float z=(float)a.getAnimatedValue();setScaleX(z);setScaleY(z);});
            drift.start();
        }
        host.selectedArt=this;update();
    }
    ValueAnimator drift;
    void stop(){if(drift!=null){drift.cancel();drift=null;setScaleX(1);setScaleY(1);}}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    void update(){
        Bitmap b=source;
        if(b==null||b.isRecycled()||b.getConfig()==Bitmap.Config.HARDWARE||host.selectedArt!=this)return;
        int seed=swatch(b);
        if(host.p.getInt("colorMode",0)==2&&host.p.getInt("artSeed",0)!=seed){
            host.p.edit().putInt("artSeed",seed).apply();
            host.palette();
        }
        if(!host.enabled("immersive")&&host.p.getInt("colorMode",0)!=2)return;
        int target=Expressive.mix(host.bg,seed,host.light?.24f:.28f);
        if(host.wash!=null)host.wash.cancel();
        if(!host.motion()){paint(target);return;}
        host.wash=ValueAnimator.ofArgb(host.washTone,target);
        host.wash.setDuration(host.ms(320));
        host.wash.addUpdateListener(v->paint((int)v.getAnimatedValue()));
        host.wash.start();
    }
    void paint(int color){
        if(host.selectedArt!=this)return;
        host.washTone=color;
        GradientDrawable fade=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{color,Expressive.mix(color,host.bg,.78f),host.bg,host.bg});
        host.root.setBackground(fade);
    }
    static int swatch(Bitmap b){
        int[] weights=new int[18];
        float[] hsv=new float[3];
        int top=0;
        for(int y=0;y<16;y++)for(int x=0;x<24;x++){
            int pixel=b.getPixel((2*x+1)*b.getWidth()/48,(2*y+1)*b.getHeight()/32);
            Color.colorToHSV(pixel,hsv);
            if(Color.alpha(pixel)<120||hsv[1]<.15f||hsv[2]<.16f)continue;
            int bucket=Math.min(17,(int)(hsv[0]/20));
            weights[bucket]+=Math.round(100*hsv[1]*hsv[2]);
            if(weights[bucket]>weights[top])top=bucket;
        }
        if(weights[top]==0)return Color.GRAY;
        return Color.HSVToColor(new float[]{top*20+10,.7f,.87f});
    }
}
