package dev.fluxwave.play;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import static android.view.Gravity.*;
import static android.view.WindowManager.LayoutParams.*;
import static dev.fluxwave.play.R.drawable.*;

final class GamePanel {
    final Session s;
    final WindowManager wm;
    final WindowManager.LayoutParams lp;
    final FrameLayout shell;
    final boolean motion;
    final int paper,ink,sub,accent,on,chip;
    final Handler handler=new Handler(Looper.getMainLooper());
    static final int CIRCLE=0,EDGE=1,PILL=2,TOOLS=3,FILTERS=4,HELP=5;
    int page,sw,sh,retryMode;
    boolean promptPosted;
    boolean right,closed;
    float location;
    TextView timer;
    ValueAnimator shift;
    final Runnable tuck=()->show(EDGE);
    final Runnable fold=()->show(CIRCLE);
    final Runnable more=()->{if(!closed)show(TOOLS);};
    long reminder;
    int dp(int n){return Math.round(s.dp(n)*new float[]{.86f,1,1.16f}[s.p.getInt("panelSize",1)]);}
    int ms(int n){return Math.round(n*new float[]{.7f,1,1.35f}[s.p.getInt("speed",1)]);}
    boolean row(){return s.p.getBoolean("horizontal",false);}
    boolean minimal(){return s.p.getBoolean("hud",false)||active()==Capture.RECORD;}
    TextView hud;
    String readings(){
        java.util.ArrayList<String> parts=new java.util.ArrayList<>();
        long since=Capture.recordingSince();
        if(since>0)parts.add("● "+android.text.format.DateUtils.formatElapsedTime((SystemClock.elapsedRealtime()-since)/1000));
        if(s.p.getBoolean("hudFps",true)&&Capture.fpsNow()>=0)parts.add(Capture.fpsNow()+" FPS");
        Intent state=s.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(state!=null){
            int pct=state.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=state.getIntExtra(BatteryManager.EXTRA_SCALE,100);
            int temp=state.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
            if(s.p.getBoolean("hudBattery",true)&&pct>=0&&scale>0)parts.add(Math.round(100f*pct/scale)+"%");
            if(s.p.getBoolean("hudTemp",true)&&temp!=Integer.MIN_VALUE)parts.add(Math.round(temp/10f)+"°C");
        }
        return String.join(" · ",parts);
    }
    int active(){return Capture.active();}
    boolean capture(){return active()!=0;}
    GamePanel(Session s){
        this.s=s;wm=s.getSystemService(WindowManager.class);
        motion=ValueAnimator.areAnimatorsEnabled()&&!s.p.getBoolean("reduce",false);
        FluxColors colors=new FluxColors(s,s.p);
        paper=colors.nav;ink=colors.text;chip=colors.raised;sub=colors.muted;
        accent=colors.accent;on=colors.onAccent;
        right=s.p.getBoolean("panelRight",false);location=s.p.getFloat("panelHeight",.33f);
        lp=new WindowManager.LayoutParams(dp(54),dp(54),TYPE_APPLICATION_OVERLAY,
            FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCH_MODAL|FLAG_WATCH_OUTSIDE_TOUCH|FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        lp.gravity=TOP|LEFT;
        lp.alpha=new float[]{1,.85f,.70f}[s.p.getInt("opacity",0)];
        shell=new FrameLayout(s);shell.setClipToOutline(true);
        shell.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_OUTSIDE&&page>=PILL){
                handler.removeCallbacks(fold);handler.post(fold);
            }
            return false;
        });
        dimensions();lp.x=right?sw-dp(62):dp(8);lp.y=(int)(sh*location);
        wm.addView(shell,lp);show(CIRCLE);
    }
    void dimensions(){
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);sw=m.widthPixels;sh=m.heightPixels;
    }
    void relayout(){dimensions();handler.post(()->show(CIRCLE));}
    void update(){if(!closed)try{wm.updateViewLayout(shell,lp);}catch(Exception e){close();}}
    void raise(){
        if(closed)return;
        try{wm.removeViewImmediate(shell);wm.addView(shell,lp);}catch(Exception e){close();}
    }
    void refresh(){
        if(!closed)handler.post(()->{if(!closed&&page!=FILTERS)show(page>=PILL?CIRCLE:page);});
    }
    GradientDrawable shape(int fill,int radius){return s.bg(fill,radius);}
    void clickable(View v,int fill,int radius,String title,Runnable click){
        v.setContentDescription(title);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x38909090),shape(fill,radius),shape(Color.WHITE,radius)));
        v.setOnClickListener(t->{if(closed)return;if(s.p.getBoolean("haptics",true))t.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);click.run();});
    }
    ImageView symbol(int res,int color,int pad){
        ImageView v=new ImageView(s);v.setImageResource(res);v.setColorFilter(color);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));return v;
    }
    TextView label(String text,int size,int color){
        TextView v=new TextView(s);v.setTextColor(color);v.setTextSize(size);
        v.setText(text);v.setTypeface(Typeface.create(Typeface.DEFAULT,620,false));v.setGravity(CENTER);v.setIncludeFontPadding(false);return v;
    }
    LinearLayout column(){
        LinearLayout box=new LinearLayout(s);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(CENTER_HORIZONTAL);return box;
    }
    void resetTimer(){
        handler.removeCallbacks(tuck);handler.removeCallbacks(fold);
        if(page==CIRCLE)handler.postDelayed(tuck,3500);
        else if(page==PILL)handler.postDelayed(fold,6500);
    }
    boolean filterButton(){return s.p.getBoolean("showFilters",true)&&!s.filters.enabled();}
    void show(int next){
        if(closed)return;
        if(shift!=null)shift.cancel();
        shell.animate().cancel();shell.removeAllViews();timer=null;hud=null;
        page=next;s.expanded=page>=PILL;
        boolean edge=page==EDGE,small=page<=EDGE;
        int length=dp(filterButton()?220:168);
        boolean stats=small&&minimal();
        int width=Math.min(sw-dp(12),dp(stats?165:edge?27:page==CIRCLE?54:page==PILL?62:238));
        if(page==PILL&&row())width=Math.min(sw-dp(16),length);
        final int finalWidth=width;
        int height=page==PILL?(row()?dp(62):Math.min(length,sh-dp(45))):small?dp(stats?46:54):Math.min(sh-dp(55),dp(page==TOOLS?442:page==HELP?282:410));
        height=Math.max(dp(54),height);
        int x=right?sw-width-(edge?0:dp(8)):(edge?0:dp(8));
        int y=Math.max(dp(20),Math.min(sh-height-dp(25),Math.round(sh*location-height*.5f)));
        int background=small?(active()==Capture.RECORD?0xffffb4ac:accent):paper;
        GradientDrawable back=shape(background,small?27:page==PILL?32:26);
        if(edge){
            float r=dp(27);back.setCornerRadii(right?new float[]{r,r,0,0,0,0,r,r}:new float[]{0,0,r,r,r,r,0,0});
        }
        if(Build.VERSION.SDK_INT>=31){
            boolean blur=!small&&s.p.getBoolean("blur",false)&&wm.isCrossWindowBlurEnabled();
            if(blur){lp.flags|=FLAG_BLUR_BEHIND;lp.setBlurBehindRadius(dp(18));back.setAlpha(212);}
            else{lp.flags&=~FLAG_BLUR_BEHIND;lp.setBlurBehindRadius(0);}
        }
        shell.setBackground(back);
        if(small)circle(edge);else if(page==PILL)pill();else menu();
        int oldX=lp.x,oldY=lp.y,oldW=lp.width,oldH=lp.height;
        if(motion&&(edge||small&&oldW<=dp(54))){
            final int endH=height;
            shift=ValueAnimator.ofFloat(0,1);shift.setDuration(ms(210));
            shift.setInterpolator(new PathInterpolator(.2f,0,.05f,1));
            shift.addUpdateListener(a->{
                float t=(float)a.getAnimatedValue();lp.width=Math.round(oldW+(finalWidth-oldW)*t);lp.height=Math.round(oldH+(endH-oldH)*t);
                lp.x=Math.round(oldX+(x-oldX)*t);lp.y=Math.round(oldY+(y-oldY)*t);update();
            });shift.start();
        }else{lp.width=width;lp.height=height;lp.x=x;lp.y=y;update();}
        shell.setPivotX(right?width:0);shell.setPivotY(height*.5f);
        shell.setScaleX(motion&&!small?.82f:1);shell.setScaleY(motion&&!small?.5f:1);shell.setAlpha(motion?.72f:1);
        if(motion)shell.animate().scaleX(1).scaleY(1).alpha(edge?.85f:1).setDuration(ms(215))
            .setInterpolator(new PathInterpolator(.2f,.83f,.2f,1)).start();
        resetTimer();
    }
    void circle(boolean edge){
        boolean rec=active()==Capture.RECORD;
        ImageView handle=symbol(edge?s_chevron_right:rec?capture_stop:s_sports_esports,rec?0xff70130d:on,edge?1:13);
        if(edge&&right)handle.setRotation(180);
        handle.setContentDescription("Game controls. Hold for more tools");
        if(minimal()){
            LinearLayout bar=new LinearLayout(s);bar.setGravity(CENTER);shell.addView(bar,-1,-1);
            hud=label(readings(),12,rec?0xff70130d:on);hud.setMaxLines(2);
            hud.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            bar.addView(handle,dp(39),dp(42));bar.addView(hud,new LinearLayout.LayoutParams(0,-1,1));
            bar.setPadding(dp(4),0,dp(9),0);
            if(rec&&motion){
                android.animation.ObjectAnimator pulse=ObjectAnimator.ofFloat(handle,View.ALPHA,.46f,1);
                pulse.setRepeatCount(3);pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);pulse.setDuration(620);pulse.start();
            }
        }else shell.addView(handle,-1,-1);
        handle.setOnClickListener(v->show(PILL));
        handle.setOnLongClickListener(v->{v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);show(TOOLS);return true;});
        View.OnTouchListener dragHandle=new View.OnTouchListener(){
            float sx,sy;int ox,oy;boolean drag,held;
            final Runnable hold=()->{held=true;handle.performLongClick();};
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        if(shift!=null)shift.cancel();
                        handler.removeCallbacks(tuck);sx=e.getRawX();sy=e.getRawY();ox=lp.x;oy=lp.y;drag=held=false;
                        handler.postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
                    case MotionEvent.ACTION_MOVE:
                        if(held)return true;
                        int dx=(int)(e.getRawX()-sx),dy=(int)(e.getRawY()-sy);
                        if(Math.abs(dx)+Math.abs(dy)>dp(8)){handler.removeCallbacks(hold);drag=true;}
                        if(drag){lp.x=Math.max(0,Math.min(sw-lp.width,ox+dx));lp.y=Math.max(0,Math.min(sh-lp.height,oy+dy));update();}
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_UP:
                        handler.removeCallbacks(hold);if(held)return true;
                        if(drag){
                            right=lp.x+lp.width/2>sw/2;location=(lp.y+lp.height*.5f)/Math.max(sh,1);
                            s.p.edit().putBoolean("panelRight",right).putFloat("panelHeight",location).apply();show(CIRCLE);
                        }else if(e.getActionMasked()==MotionEvent.ACTION_UP)v.performClick();else resetTimer();
                        return true;
                }
                return true;
            }
        };
        handle.setOnTouchListener(dragHandle);
        if(hud!=null){hud.setOnClickListener(v->show(PILL));hud.setOnTouchListener(dragHandle);}
    }
    void pill(){
        LinearLayout box=column();box.setPadding(dp(6),dp(5),dp(6),dp(5));shell.addView(box,-1,-1);
        if(row()){box.setOrientation(LinearLayout.HORIZONTAL);box.setGravity(CENTER);}
        int mode=active();
        ImageView handle=symbol(s_more_horiz,sub,3);
        clickable(handle,0,12,"More game tools",more);box.addView(handle,row()?dp(27):-1,row()?-1:dp(27));
        TextView fps=label("FPS",14,mode==Capture.FPS?on:ink);
        clickable(fps,mode==Capture.FPS?accent:chip,25,"Toggle live capture FPS",()->capture(Capture.FPS));
        fps.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        ImageView rec=symbol(mode==Capture.RECORD?capture_stop:capture_record,mode==Capture.RECORD?0xff6b1211:0xffe05351,11);
        clickable(rec,mode==Capture.RECORD?0xffffb4ac:chip,24,mode==Capture.RECORD?"Stop recording":"Record screen",()->capture(Capture.RECORD));
        boolean filtered=mode>=Capture.COLOR;
        ImageView filters=symbol(filter_lens,filtered?on:accent,11);
        clickable(filters,filtered?accent:chip,24,"Game filters",()->show(FILTERS));
        java.util.LinkedHashSet<String> order=new java.util.LinkedHashSet<>(java.util.Arrays.asList(s.p.getString("shortcutOrder","FPS,Record,Filters").split(",")));
        java.util.Collections.addAll(order,Main.SHORTCUTS);
        for(String key:order){
            if(key.equals("Filters")&&!filterButton())continue;
            View v=key.equals("FPS")?fps:key.equals("Record")?rec:filters;
            LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(row()?0:-1,row()?-1:0,1);
            if(row())l.setMarginStart(dp(4));else l.topMargin=dp(4);box.addView(v,l);
        }
        ImageView hide=symbol(s_chevron_right,sub,4);if(!right)hide.setRotation(180);
        clickable(hide,0,16,"Collapse controls",()->show(EDGE));box.addView(hide,row()?dp(29):-1,row()?-1:dp(29));
        rec.setOnLongClickListener(v->{
            s.message("For your phone’s recorder, open Quick Settings and tap Screen record.");show(EDGE);return true;
        });
        if(motion)for(int i=1;i<box.getChildCount()-1;i++){
            View item=box.getChildAt(i);item.setAlpha(0);item.setTranslationY(dp(6));
            item.animate().alpha(1).translationY(0).setStartDelay(i*28L).setDuration(ms(155)).start();
        }
    }

    void capture(int request){
        if(active()==request){Capture.end();show(CIRCLE);return;}
        if(active()>=Capture.COLOR&&request>=Capture.COLOR){
            Capture.setEffect(request);show(CIRCLE);return;
        }
        if(capture()){
            s.message(active()==Capture.RECORD?"Stop and save the recording first":
                active()==Capture.FPS?"Tap FPS again to stop it first":"Select Original in Filters first");
            return;
        }
        s.requestCapture(request);
    }
    void help(int mode,boolean posted){
        retryMode=mode;promptPosted=posted;show(HELP);
    }
    void helpContent(LinearLayout box){
        String tool=CaptureConsent.title(retryMode);
        hint(box,promptPosted?"Swipe down and tap “"+tool+"” in your notifications to open Android’s permission screen.":
            "Android didn’t open screen sharing. Enable Flux Play notifications in Game mode, then retry.");
        if(retryMode<Capture.COLOR)hint(box,"You can also start from the game’s details in Flux Play.");
        action(box,"Try again",true,()->capture(retryMode));
    }
    TextView action(LinearLayout box,String title,boolean enabled,Runnable run){
        TextView t=label(title,14,enabled?on:ink);
        clickable(t,enabled?accent:chip,18,title,run);
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,dp(46));l.topMargin=dp(5);box.addView(t,l);
        return t;
    }
    void menu(){
        LinearLayout outer=column();shell.addView(outer,-1,-1);outer.setPadding(dp(10),dp(7),dp(10),dp(10));
        LinearLayout head=new LinearLayout(s);head.setGravity(CENTER_VERTICAL);
        outer.addView(head,-1,dp(46));
        ImageView back=symbol(s_arrow_back,ink,10);clickable(back,0,22,"Back",()->show(PILL));head.addView(back,dp(44),dp(44));
        head.addView(label(page==TOOLS?"Game tools":page==HELP?"Permission":"Filters",17,ink),new LinearLayout.LayoutParams(0,-2,1));
        ImageView x=symbol(s_close,ink,10);clickable(x,0,22,"Close",()->show(CIRCLE));head.addView(x,dp(44),dp(44));
        ScrollView sc=new ScrollView(s);outer.addView(sc,-1,-1);
        LinearLayout box=column();sc.addView(box);
        if(page==TOOLS)tools(box);else if(page==HELP)helpContent(box);else filters(box);
    }
    void tools(LinearLayout box){
        timer=label("",14,accent);box.addView(timer,-1,dp(40));tick(SystemClock.elapsedRealtime()-s.start);
        if(capture())action(box,"Stop capture",true,()->{Capture.end();show(CIRCLE);});
        action(box,reminder>0?"Cancel break reminder":"Remind me in 20 min",reminder>0,()->{
            reminder=reminder>0?0:SystemClock.elapsedRealtime()+1200000;show(CIRCLE);
        });
        action(box,"Mute media",s.mute,()->{s.audio(!s.mute);show(TOOLS);});
        if(s.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted()){
            action(box,"Quiet alerts",s.quiet,()->{s.focus(!s.quiet,s.calls);show(TOOLS);});
            action(box,"Quiet calls",s.calls,()->{s.focus(s.quiet,!s.calls);show(TOOLS);});
        }
        if(Settings.System.canWrite(s))action(box,"Pause auto brightness",s.brightness,()->{s.display(!s.brightness);show(TOOLS);});
        action(box,"End session",false,s::stopSelf).setTextColor(s.p.getBoolean("light",false)?0xffac2824:0xffffaba9);
    }
    void tick(long elapsed){
        if(timer!=null){
            timer.setText(android.text.format.DateUtils.formatElapsedTime(elapsed/1000)+"   "+readings());
        }
        if(hud!=null)hud.setText(readings());
        if(reminder!=0&&SystemClock.elapsedRealtime()>=reminder){reminder=0;s.message("20 minutes played. Time for a break?");if(page==TOOLS)show(TOOLS);}
    }
    void hint(LinearLayout box,String text){
        TextView note=label(text,13,sub);note.setPadding(dp(6),dp(10),dp(6),dp(8));box.addView(note,-1,-2);
    }
    void filters(LinearLayout box){
        action(box,"Original",active()<Capture.COLOR,()->{
            if(active()>=Capture.COLOR)Capture.end();
            show(CIRCLE);
        });
        boolean supported=Build.VERSION.SDK_INT>=34;
        for(int i=0;i<Capture.EFFECTS.length;i++){
            int mode=Capture.COLOR+i;
            TextView preset=action(box,Capture.EFFECTS[i],active()==mode,()->capture(mode));
            if(!supported){preset.setEnabled(false);preset.setAlpha(.5f);}
        }
        hint(box,supported?"Xiaomi-style presets. Share only your game. Game HDR simulates HDR in SDR.":
            "These presets need Android 14 or later with single-app sharing.");
    }
    void close(){
        closed=true;handler.removeCallbacksAndMessages(null);if(shift!=null)shift.cancel();
        try{wm.removeViewImmediate(shell);}catch(Exception ignored){}
    }
}
