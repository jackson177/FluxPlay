package dev.fluxwave.play;

import android.animation.*;
import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import static android.view.Gravity.*;
import static dev.fluxwave.play.Main.*;
import static dev.fluxwave.play.R.drawable.*;

final class GameDetails {
    static LinearLayout open(Main h,Games.Game g,View from){
        Rect source=new Rect();
        if(from!=null&&from.isAttachedToWindow()){
            int[] pos=new int[2];from.getLocationOnScreen(pos);
            source.set(pos[0],pos[1],pos[0]+from.getWidth(),pos[1]+from.getHeight());
        }
        h.dismiss();
        Dialog d=h.dialog=new Dialog(h,android.R.style.Theme_Material_Dialog_NoActionBar);
        ScrollView scroll=new ScrollView(h);scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);scroll.setBackgroundColor(h.bg);
        LinearLayout stack=h.col();scroll.addView(stack,new ScrollView.LayoutParams(F,W));
        int width=Math.min(760,h.getResources().getConfiguration().screenWidthDp);
        int height=Math.max(220,Math.min(370,width*3/4));
        FrameLayout art=h.add(stack,new FrameLayout(h),F,height,0);
        ImageView cover=h.put(art,new ImageView(h){
            public void setImageBitmap(Bitmap b){
                super.setImageBitmap(b);
                if(b!=null&&!b.isRecycled()&&b.getConfig()!=Bitmap.Config.HARDWARE&&h.enabled("gameColors")){
                    int hue=HomeArt.swatch(b);
                    int color=Expressive.mix(h.bg,hue,.18f);
                    scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{color,h.bg}));
                    if(stack.getChildCount()>1){
                        LinearLayout body=(LinearLayout)stack.getChildAt(1);
                        if(body.getChildCount()>1&&body.getChildAt(1) instanceof LinearLayout split){
                            int accent=Expressive.mix(h.light?Color.BLACK:Color.WHITE,hue,h.light?.53f:.56f);
                            h.group(split.getChildAt(0),accent,28,9,9,28,()->h.launch(g));
                            h.group(split.getChildAt(1),accent,9,28,28,9,()->h.launchChoices(g));
                        }
                    }
                }
            }
        },F,F,CENTER,0,0);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);

        View fade=h.put(art,new View(h),F,F,CENTER,0,0);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x55060b12,0x09060b12,0x4a060b12,0xf0080c14}));
        h.put(art,h.tool(s_arrow_back,"Back",0x99090c12,Color.WHITE,h::dismiss),46,46,TOP|LEFT,16,14);
        h.put(art,h.tool(s_edit,"Change cover",0x99090c12,Color.WHITE,()->h.editCover(g)),46,46,TOP|RIGHT,16,14);
        LinearLayout identity=h.put(art,h.h(),F,W,LEFT|BOTTOM,0,20);h.pad(identity,18,0);
        h.add(identity,h.gameIcon(g),62,62,0);
        TextView title=h.add(identity,h.label(g.name,27,Color.WHITE,720),0,W,14);
        title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setShadowLayer(5,0,2,0xaa000000);
        LinearLayout body=h.add(stack,h.col(),F,W,0);body.setPadding(h.dp(18),0,h.dp(18),h.dp(30));
        if(h.motion())scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{
            float fraction=Math.min(1,y/(float)Math.max(1,art.getHeight()));
            cover.setTranslationY(y*.3f);identity.setScaleX(1-.12f*fraction);identity.setScaleY(1-.12f*fraction);
            fade.setAlpha(1-.16f*fraction);
        });
        body.post(()->{if(d.isShowing())Online.cover(cover,g);});
        d.setContentView(scroll);Window window=d.getWindow();
        window.setWindowAnimations(0);window.setGravity(CENTER);
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.setDimAmount(.36f);
        d.show();window.setLayout(Math.min(h.dp(760),h.getResources().getDisplayMetrics().widthPixels),F);
        if(h.motion()&&!source.isEmpty()){
            scroll.setAlpha(0);
            scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                    if(!d.isShowing())return true;
                    int[] at=new int[2];art.getLocationOnScreen(at);
                    float dx=source.exactCenterX()-at[0]-art.getWidth()*.5f;
                    float dy=source.exactCenterY()-at[1]-art.getHeight()*.5f;
                    float start=Math.max(.18f,Math.min(1f,Math.max(source.width()/(float)Math.max(1,art.getWidth()),
                        source.height()/(float)Math.max(1,art.getHeight()))));
                    float cw=Math.min(art.getWidth(),source.width()/start),ch=Math.min(art.getHeight(),source.height()/start);
                    scroll.setPivotX(art.getWidth()/2f);scroll.setPivotY(art.getHeight()/2f);
                    ValueAnimator reveal=ValueAnimator.ofFloat(0,1);
                    reveal.setDuration(h.ms(300));reveal.setInterpolator(new PathInterpolator(.18f,.75f,.16f,1));
                    reveal.addUpdateListener(a->{
                        float t=(float)a.getAnimatedValue(),u=1-t;
                        int x=Math.round((art.getWidth()-cw)*.5f*u);
                        int y=Math.round((art.getHeight()-ch)*.5f*u);
                        int bottom=Math.round((art.getHeight()+ch)*.5f*u+scroll.getHeight()*t);
                        scroll.setClipBounds(t==1?null:new Rect(x,y,art.getWidth()-x,bottom));
                        scroll.setScaleX(start*u+t);scroll.setScaleY(start*u+t);
                        scroll.setTranslationX(dx*u);scroll.setTranslationY(dy*u);
                        scroll.setAlpha(.35f+.65f*t);
                    });
                    d.setOnDismissListener(ignored->reveal.cancel());
                    if(android.os.Build.VERSION.SDK_INT>=34)back(d,scroll,reveal,h);
                    reveal.start();return true;
                }
            });
        }else h.enter(stack);
        return body;
    }
    @android.annotation.TargetApi(34)
    static void back(Dialog d,ScrollView scroll,ValueAnimator reveal,Main h){
        d.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(1000000,new android.window.OnBackAnimationCallback(){
            float point=1;
            void seek(float t){point=t;reveal.setCurrentFraction(t);}
            public void onBackStarted(android.window.BackEvent event){reveal.cancel();scroll.scrollTo(0,0);seek(1);}
            public void onBackProgressed(android.window.BackEvent event){seek(1-event.getProgress()*.75f);}
            public void onBackCancelled(){finish(1);}
            public void onBackInvoked(){finish(0);}
            void finish(float end){
                ValueAnimator a=ValueAnimator.ofFloat(point,end);a.setDuration(h.ms(185));
                a.addUpdateListener(t->seek((float)t.getAnimatedValue()));
                if(end==0)a.addListener(new AnimatorListenerAdapter(){
                    public void onAnimationEnd(Animator anim){d.dismiss();if(h.dialog==d)h.dialog=null;}
                });
                a.start();
            }
        });
    }
}
