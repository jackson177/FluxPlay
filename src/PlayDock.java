package dev.fluxwave.play;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** One indicator canvas for both the bottom tabs and the landscape rail. */
final class PlayDock extends LinearLayout {
    final Main host;
    final int mode, slop;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final ImageView[] icons = new ImageView[4];
    final int[] outline, filled;
    ValueAnimator animation;
    float position, start;
    int lit = -1;
    boolean dragging;
    PlayDock(Main a,int[] normal,int[] active,float from) {
        super(a);
        host=a; mode=a.p.getInt("indicator",0);
        slop=ViewConfiguration.get(a).getScaledTouchSlop();
        setOrientation(a.wide()?VERTICAL:HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        outline=normal;filled=active;
        position=from;
        paint.setColor(mode==2?a.tint:a.colors.indicator);
    }
    float center(int index,boolean x) {
        LinearLayout slot=(LinearLayout)getChildAt(index);
        View tile=slot.getChildAt(0);
        return x?slot.getLeft()+tile.getLeft()+tile.getWidth()/2f:
            slot.getTop()+tile.getTop()+tile.getHeight()/2f;
    }
    @Override protected void dispatchDraw(Canvas c) {
        if(mode!=3 && getChildCount()==4) {
            float x=center(0,true)+(center(3,true)-center(0,true))*position/3;
            float y=center(0,false)+(center(3,false)-center(0,false))*position/3;
            float w=mode==0?((LinearLayout)getChildAt(0)).getChildAt(0).getWidth()/2f:host.dp(mode==1?16:12);
            float h=host.dp(mode==2?3:32)/2f;
            if(mode==2)y+=host.dp(17);
            c.drawRoundRect(x-w,y-h,x+w,y+h,h,h,paint);
        }
        super.dispatchDraw(c);
    }
    static int litAt(float pos) {
        int near=Math.round(pos);
        return Math.abs(pos-near)<=.27f?near:-1;
    }
    void move(float pos) {
        position=Math.max(0,Math.min(3,pos));
        int next=litAt(position);
        if(next!=lit) {
            for(int i=0;i<4;i++)if(i==lit||i==next){
                icons[i].setImageResource(i==next?filled[i]:outline[i]);
                icons[i].setColorFilter(i==next?(mode<2?host.colors.navIcon:host.tint):host.sub);
            }
            lit=next;
        }
        invalidate();
    }
    void settle() {
        if(animation!=null)animation.cancel();
        if(!host.motion()||mode==3||position==host.tab){move(host.tab);return;}
        move(position);
        animation=ValueAnimator.ofFloat(position,host.tab);
        animation.setDuration(host.ms(340));
        animation.setInterpolator(Expressive.SETTLE);
        animation.addUpdateListener(a->move((float)a.getAnimatedValue()));
        animation.start();
    }
    float axis(MotionEvent e){return getOrientation()==VERTICAL?e.getY():e.getX();}
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){start=axis(e);dragging=false;}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE && Math.abs(axis(e)-start)>slop){
            dragging=true;
            if(animation!=null)animation.cancel();
            return true;
        }
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if(!dragging)return super.onTouchEvent(e);
        boolean horizontal=getOrientation()==HORIZONTAL;
        float span=center(3,horizontal)-center(0,horizontal);
        if(span!=0)move(3*(axis(e)-center(0,horizontal))/span);
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
            dragging=false;
            int target=Math.round(position);
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL||target==host.tab)settle();
            else getChildAt(target).performClick();
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){
        if(animation!=null)animation.cancel();
        super.onDetachedFromWindow();
    }
}
