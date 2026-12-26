package dev.fluxwave.play;

import android.animation.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.*;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import java.util.List;

final class CoverDeck extends ViewGroup {
    private final Main host;
    private final int gap,slop,count;
    private int peek;
    private final Rect[] bounds;
    private final int radius;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean motion;
    private float page,downX,downY,origin;
    private int card,stride,selected,tapIndex=-1;
    private boolean drag;
    private VelocityTracker speed;
    private ValueAnimator anim;
    CoverDeck(Main host,List<Games.Game> items){
        super(host);
        this.host=host;
        gap=host.dp(8);count=items.size();radius=host.dp(29);
        bounds=new Rect[count];
        slop=ViewConfiguration.get(host).getScaledTouchSlop();
        motion=!host.enabled("reduce")&&ValueAnimator.areAnimatorsEnabled();
        setWillNotDraw(false);setFocusable(true);
        int pos=0;
        for(int i=0;i<count;i++){
            Games.Game game=items.get(i);
            if(game.id.equals(host.featured))pos=i;
            FrameLayout tile=host.cover(game,true);
            final int index=i;
            tile.setTag(game.id);
            Rect crop=bounds[i]=new Rect();
            tile.setOutlineProvider(new ViewOutlineProvider(){
                public void getOutline(View view,Outline out){
                    if(!crop.isEmpty())out.setRoundRect(crop,Math.min(radius,crop.width()*.5f));
                }
            });
            tile.setOnClickListener(v->{if(index==selected)host.details(game,v);else snap(index);});
            addView(tile,new LayoutParams(-1,-1));
        }
        page=selected=pos;selectArt();
        View start=getChildAt(selected).findViewWithTag("launch");
        if(start!=null)Bloom.pop(host,start);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    private void selectArt(){
        View image=((FrameLayout)getChildAt(selected)).getChildAt(0);
        if(image instanceof HomeArt)((HomeArt)image).select();
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);
        peek=Math.min(host.dp(66),Math.round(width*.155f));
        card=Math.max(1,width-peek-gap);stride=Math.max(1,card-peek);
        for(int i=0;i<count;i++)getChildAt(i).measure(MeasureSpec.makeMeasureSpec(card,MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height-host.dp(21),MeasureSpec.EXACTLY));
        setMeasuredDimension(width,height);
    }
    @Override protected void onLayout(boolean change,int l,int t,int r,int b){
        for(int i=0;i<count;i++){View v=getChildAt(i);v.layout(0,0,card,v.getMeasuredHeight());}
        place();
    }
    // Interpolate the visible edges of the two photos. Their content stays at
    // full resolution and centered, even as one card closes into a narrow pill.
    private int left(int i,int focus){
        if(focus==count-1)return (i-focus+1)*(peek+gap);
        if(i<=focus)return (i-focus)*(peek+gap);
        return card+gap+(i-focus-1)*(peek+gap);
    }
    private void place(){
        int from=(int)page,to=Math.min(count-1,from+1);
        float t=page-from;
        for(int i=0;i<count;i++){
            FrameLayout v=(FrameLayout)getChildAt(i);
            float focus=Math.max(0,1-Math.abs(i-page));
            int x=Math.round(left(i,from)*(1-t)+left(i,to)*t);
            int width=Math.round(peek+(card-peek)*focus);
            boolean visible=x+width>0&&x<getWidth();
            v.setVisibility(visible?VISIBLE:INVISIBLE);
            if(!visible)continue;
            int inset=(card-width)/2;
            bounds[i].set(inset,0,inset+width,v.getMeasuredHeight());
            v.setTranslationX(x-inset);v.invalidateOutline();
            float alpha=Math.max(0,(focus-.62f)/.38f);
            // Artwork and shade remain visible in the preview, controls belong to the open card.
            for(int n=2;n<v.getChildCount();n++){
                View control=v.getChildAt(n);
                control.setAlpha(Math.min(1,alpha*alpha));
                control.setVisibility(alpha<=0?INVISIBLE:VISIBLE);
            }
            v.setClickable(i==selected);v.setLongClickable(i==selected);
            v.setImportantForAccessibility(i==selected?IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        invalidate();
    }
    // Software canvases (including bitmap previews) ignore clipToOutline.
    private final Path previewClip=new Path();
    @Override protected boolean drawChild(Canvas canvas,View child,long time){
        if(canvas.isHardwareAccelerated())return super.drawChild(canvas,child,time);
        Rect r=bounds[indexOfChild(child)];
        float radiusPx=Math.min(radius,r.width()*.5f);
        previewClip.rewind();
        previewClip.addRoundRect(child.getX()+r.left,r.top,child.getX()+r.right,r.bottom,
            radiusPx,radiusPx,Path.Direction.CW);
        int state=canvas.save();
        canvas.clipPath(previewClip);
        boolean more=super.drawChild(canvas,child,time);
        canvas.restoreToCount(state);
        return more;
    }
    @Override protected void dispatchDraw(Canvas c){
        super.dispatchDraw(c);
        float dot=host.dp(5),extra=host.dp(14),x=(getWidth()-((2*count-1)*dot+extra))/2f,y=getHeight()-host.dp(12);
        for(int i=0;i<count;i++){
            float t=Math.max(0,1-Math.abs(i-page)),width=dot+extra*t;
            paint.setColor(Expressive.mix(host.card,host.tint,t));
            c.drawRoundRect(x,y,x+width,y+dot,dot,dot,paint);x+=width+dot;
        }
    }
    private void snap(int index){
        if(anim!=null)anim.cancel();
        selected=Math.max(0,Math.min(count-1,index));
        host.featured=(String)getChildAt(selected).getTag();selectArt();
        if(!motion||page==selected){page=selected;place();return;}
        anim=ValueAnimator.ofFloat(page,selected);anim.setDuration(host.ms(365));
        anim.setInterpolator(Expressive.SETTLE);
        View launch=getChildAt(selected).findViewWithTag("launch");
        if(launch!=null)Bloom.pop(host,launch);
        anim.addUpdateListener(a->{page=(float)a.getAnimatedValue();place();});anim.start();
        sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=e.getX();downY=e.getY();origin=page;drag=false;
                if(speed!=null)speed.recycle();speed=VelocityTracker.obtain();speed.addMovement(e);
                if(anim!=null&&anim.isRunning()){anim.cancel();drag=true;return true;}
                if(e.getY()>getHeight()-host.dp(21))return true;
                View main=getChildAt(selected);
                return e.getX()<main.getX()||e.getX()>main.getX()+card;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(e.getX()-downX)>slop&&Math.abs(e.getX()-downX)>Math.abs(e.getY()-downY)){
                    drag=true;getParent().requestDisallowInterceptTouchEvent(true);return true;
                }
        }
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(speed!=null)speed.addMovement(e);
        float dx=downX-e.getX();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(e.getY()-downY)){drag=true;getParent().requestDisallowInterceptTouchEvent(true);}
                if(drag){page=Math.max(0,Math.min(count-1,origin+dx/Math.max(1,stride)));place();}
                break;
            case MotionEvent.ACTION_UP:
                if(!drag){
                    if(downY>getHeight()-host.dp(21)){
                        float dot=host.dp(5),extra=host.dp(14),x=(getWidth()-((2*count-1)*dot+extra))/2f;
                        tapIndex=0;
                        while(tapIndex<count-1&&e.getX()>x+dot*1.5f+(tapIndex==selected?extra:0)){
                            x+=2*dot+(tapIndex==selected?extra:0);tapIndex++;
                        }
                    }else tapIndex=selected+(downX<getChildAt(selected).getX()?-1:1);
                    performClick();
                }else{
                    float vx=0;
                    if(speed!=null){speed.computeCurrentVelocity(1000);vx=-speed.getXVelocity();}
                    int target=Math.round(page);
                    if(Math.abs(vx)>host.dp(520)){
                        target=vx>0?(int)Math.ceil(page):(int)Math.floor(page);
                        if(page==origin)target=Math.round(origin)+(vx>0?1:-1);
                    }
                    else if(Math.abs(dx)>stride*.28f&&target==Math.round(origin))target+=dx>0?1:-1;
                    snap(target);
                }
                break;
            case MotionEvent.ACTION_CANCEL:snap(Math.round(page));break;
        }
        return true;
    }
    @Override public boolean performClick(){
        super.performClick();
        if(tapIndex>=0){int dest=tapIndex;tapIndex=-1;snap(dest);}
        else getChildAt(selected).performClick();
        return true;
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);info.setScrollable(true);
        if(selected>0)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        if(selected<count-1)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
    }
    @Override public boolean performAccessibilityAction(int action,Bundle args){
        if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD&&selected<count-1){snap(selected+1);return true;}
        if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD&&selected>0){snap(selected-1);return true;}
        return super.performAccessibilityAction(action,args);
    }
    @Override protected void onDetachedFromWindow(){
        if(anim!=null)anim.cancel();
        if(speed!=null){speed.recycle();speed=null;}super.onDetachedFromWindow();
    }
}
