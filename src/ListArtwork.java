package dev.fluxwave.play;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Clip the art to the grouped row shape and keep offscreen rows free of large bitmaps. */
final class ListArtwork extends FrameLayout implements ViewTreeObserver.OnScrollChangedListener {
    private final ImageView photo;
    private final Games.Game game;
    private final float[] radii;
    private final Path outline=new Path();
    private final Rect visible=new Rect();
    private final Runnable fetch=()->loadIfVisible();
    private final Runnable check=()->onScrollChanged();
    private boolean bound,waiting;
    private float ratio;
    ListArtwork(Main host,Games.Game game,int top,int bottom){
        super(host);this.game=game;
        float a=host.dp(top),b=host.dp(bottom);
        radii=new float[]{a,a,a,a,b,b,b,b};
        photo=host.put(this,new ImageView(host),-1,-1,Gravity.CENTER,0,0);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        View scrim=host.put(this,new View(host),-1,-1,Gravity.CENTER,0,0);
        boolean rtl=getResources().getConfiguration().getLayoutDirection()==LAYOUT_DIRECTION_RTL;
        scrim.setBackground(new GradientDrawable(rtl?GradientDrawable.Orientation.RIGHT_LEFT:GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0x99090c14,0xbf090c14,0x69090c14}));
    }
    void grid(float ratio){
        this.ratio=ratio;
        getChildAt(1).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x11000000,0x00000000,0x66000000}));
    }
    // A full-size bitmap must never decide the height of a wrap-content row.
    // Measure the foreground once, then constrain the art and shade to its bounds.
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        View content=getChildAt(getChildCount()-1);
        measureChild(content,widthSpec,heightSpec);
        int w=resolveSize(content.getMeasuredWidth(),widthSpec);
        int h=resolveSize(ratio>0?Math.max((int)(58*getResources().getDisplayMetrics().density),Math.round(w/ratio)):content.getMeasuredHeight(),heightSpec);
        if(ratio>0)content.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        setMeasuredDimension(w,h);
        for(int i=0;i<getChildCount()-1;i++){
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        outline.reset();outline.addRoundRect(0,0,w,h,radii,Path.Direction.CW);
        removeCallbacks(check);post(check);
    }
    @Override protected void dispatchDraw(Canvas canvas){
        int state=canvas.save();canvas.clipPath(outline);super.dispatchDraw(canvas);canvas.restoreToCount(state);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(this);
        scheduleChecks();
    }
    @Override protected void onDetachedFromWindow(){
        if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnScrollChangedListener(this);
        removeCallbacks(check);releaseImage();super.onDetachedFromWindow();
    }
    @Override public void onScrollChanged(){
        if(!isAttachedToWindow())return;
        // Keep a loaded cover while a row is outside the viewport. Clearing it
        // here races the asynchronous Online.cover callback and used to leave
        // blank rows after returning from the bottom of the library.
        if(!getGlobalVisibleRect(visible)){waiting=false;return;}
        if(!bound&&!waiting){waiting=true;postDelayed(fetch,65);}
    }
    private void loadIfVisible(){
        waiting=false;
        if(isAttachedToWindow()&&getGlobalVisibleRect(visible)){
            bound=true;Online.cover(photo,game);
        }
    }
    private void releaseImage(){
        removeCallbacks(fetch);waiting=false;bound=false;
        photo.animate().cancel();photo.setTag(null);photo.setAlpha(1);photo.setImageDrawable(null);
    }
    private void scheduleChecks(){
        removeCallbacks(check);
        post(check);
        postDelayed(check,55);
        postDelayed(check,180);
        postDelayed(check,420);
    }
}
