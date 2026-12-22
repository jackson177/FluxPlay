package dev.fluxwave.play;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.service.notification.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import static android.provider.Settings.System.*;
import static android.app.NotificationManager.*;
import static android.media.AudioManager.STREAM_MUSIC;
import static dev.fluxwave.play.Games.prefs;

public class Session extends Service {
    static volatile boolean running;
    static final int ID=79,REQUEST=84;
    long tap,consent;
    boolean captureOnly;
    SharedPreferences p,state;
    String pkg,name;
    long start,away,lastEvent;
    boolean quiet,calls,brightness,mute,expanded;
    Handler main=new Handler(Looper.getMainLooper());
    static Session owner;
    GamePanel panel;
    final RootFilters filters=new RootFilters(this);
    static boolean active(long session){return running&&owner!=null&&owner.start==session;}
    static void refreshControls(){if(owner!=null&&owner.panel!=null)owner.panel.refresh();}
    static void raiseControls(){if(owner!=null&&owner.panel!=null)owner.panel.raise();}
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);if(panel!=null)panel.relayout();
    }
    ExecutorService events=Executors.newSingleThreadExecutor();
    volatile boolean busy;
    int generation;
    static SharedPreferences state(Context c){return c.getSharedPreferences("restore",0);}
    static boolean wanted(SharedPreferences p){
        for(String k:new String[]{"quiet","calls","brightness","bubble","mute"})if(p.getBoolean(k,false))return true;
        return RootFilters.preset(p)>=0;
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    static boolean removeRule(Context c){
        SharedPreferences s=state(c);String id=s.getString("zen",null);if(id==null)return true;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        try{
            if(!nm.isNotificationPolicyAccessGranted())return false;
            AutomaticZenRule r=nm.getAutomaticZenRule(id);
            if(r!=null){
                try{nm.setAutomaticZenRuleState(id,new Condition(r.getConditionId(),"Game ended",Condition.STATE_FALSE));}catch(Exception ignored){}
                if(!nm.removeAutomaticZenRule(id))return false;
            }
            s.edit().remove("zen").commit();return true;
        }catch(Exception e){return false;}
    }
    void focus(boolean blockAlerts,boolean blockCalls){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!removeRule(this)){message("Check Flux Play’s Do Not Disturb access");return;}
        quiet=calls=false;
        if(!blockAlerts&&!blockCalls)return;
        try{
            if(!nm.isNotificationPolicyAccessGranted())throw new SecurityException();
            ZenPolicy.Builder b=new ZenPolicy.Builder().allowMedia(true).allowAlarms(true)
                .allowCalls(blockCalls?ZenPolicy.PEOPLE_TYPE_NONE:ZenPolicy.PEOPLE_TYPE_ANYONE)
                .allowRepeatCallers(!blockCalls).showFullScreenIntent(!blockCalls).showPeeking(false)
                .allowMessages(blockAlerts?ZenPolicy.PEOPLE_TYPE_NONE:ZenPolicy.PEOPLE_TYPE_ANYONE)
                .allowReminders(!blockAlerts).allowEvents(!blockAlerts).allowSystem(!blockAlerts);
            if(Build.VERSION.SDK_INT>=30)b.allowConversations(blockAlerts?ZenPolicy.CONVERSATION_SENDERS_NONE:ZenPolicy.CONVERSATION_SENDERS_ANYONE);
            Uri uri=Uri.parse("condition://"+getPackageName()+"/playing");
            AutomaticZenRule r=new AutomaticZenRule("Flux Play · Gaming",null,new ComponentName(this,Main.class),
                uri,b.build(),INTERRUPTION_FILTER_PRIORITY,true);
            String id=nm.addAutomaticZenRule(r);
            if(id==null)throw new IllegalStateException();
            state.edit().putString("zen",id).commit();
            nm.setAutomaticZenRuleState(id,new Condition(uri,"Playing a game",Condition.STATE_TRUE));
            quiet=blockAlerts;calls=blockCalls;
        }catch(Exception e){removeRule(this);message("Game focus unavailable. Check Do Not Disturb access.");}
    }
    // Only undo values still owned by this preset. Preserve a manual change made during play.
    static boolean restoreBoost(Context c){
        SharedPreferences saved=state(c);
        if(!saved.contains("boostOriginal"))return true;
        try{
            if(!Settings.System.canWrite(c))return false;
            ContentResolver cr=c.getContentResolver();
            if(getInt(cr,SCREEN_BRIGHTNESS_MODE)==SCREEN_BRIGHTNESS_MODE_MANUAL){
                if(getInt(cr,SCREEN_BRIGHTNESS)==saved.getInt("boostTarget",-1)&&
                    !putInt(cr,SCREEN_BRIGHTNESS,saved.getInt("boostOriginal",100)))return false;
                int mode=saved.getInt("boostMode",SCREEN_BRIGHTNESS_MODE_MANUAL);
                if(mode!=SCREEN_BRIGHTNESS_MODE_MANUAL&&!putInt(cr,SCREEN_BRIGHTNESS_MODE,mode))return false;
            }
            saved.edit().remove("boostOriginal").remove("boostMode").remove("boostTarget").commit();
            return true;
        }catch(Exception e){return false;}
    }
    static void restoreDisplay(Context c){
        if(!restoreBoost(c))return;
        SharedPreferences s=state(c);if(!s.contains("mode"))return;
        try{
            ContentResolver cr=c.getContentResolver();
            if(!Settings.System.canWrite(c))return;
            if(getInt(cr,SCREEN_BRIGHTNESS_MODE)==SCREEN_BRIGHTNESS_MODE_MANUAL&&
                !putInt(cr,SCREEN_BRIGHTNESS_MODE,s.getInt("mode",1)))return;
            s.edit().remove("mode").commit();
        }catch(Exception ignored){}
    }
    void display(boolean apply){
        if(!restoreBoost(this))return;
        if(!apply){restoreDisplay(this);brightness=false;return;}
        try{
            ContentResolver cr=getContentResolver();
            if(!Settings.System.canWrite(this))throw new SecurityException();
            int old=getInt(cr,SCREEN_BRIGHTNESS_MODE);
            if(old!=SCREEN_BRIGHTNESS_MODE_MANUAL){
                state.edit().putInt("mode",old).commit();
                if(!putInt(cr,SCREEN_BRIGHTNESS_MODE,SCREEN_BRIGHTNESS_MODE_MANUAL))throw new SecurityException();
            }
            brightness=true;
        }catch(Exception e){message("Allow display changes in Game mode");}
    }
    static void restoreAudio(Context c){
        SharedPreferences s=state(c);if(!s.contains("volume"))return;
        try{
            AudioManager audio=c.getSystemService(AudioManager.class);
            if(audio.getStreamVolume(STREAM_MUSIC)==0)audio.setStreamVolume(STREAM_MUSIC,s.getInt("volume",0),0);
            s.edit().remove("volume").commit();
        }catch(Exception ignored){}
    }
    void audio(boolean apply){
        if(!apply){restoreAudio(this);mute=false;return;}
        try{
            AudioManager a=getSystemService(AudioManager.class);
            if(a.isVolumeFixed())throw new IllegalStateException();
            int old=a.getStreamVolume(STREAM_MUSIC);
            if(old>0){state.edit().putInt("volume",old).commit();a.setStreamVolume(STREAM_MUSIC,0,0);}
            mute=true;
        }catch(Exception e){message("Media volume is fixed on this device");}
    }
    static void restore(Context c){removeRule(c);restoreDisplay(c);restoreAudio(c);}
    void requestCapture(int mode){
        if(consent!=0){message("Finish the open sharing prompt first");return;}
        if(tap!=0){message("Opening screen sharing…");return;}
        long id=tap=SystemClock.elapsedRealtimeNanos();
        // Some devices silently refuse an activity launch from the overlay.
        // Keep the button visible and wait for the consent activity to acknowledge it.
        try{
            startActivity(CaptureConsent.request(this,mode).putExtra("tap",id));
            main.postDelayed(()->{if(tap==id)fallback(mode);},1400);
        }catch(RuntimeException e){fallback(mode);}
    }
    void fallback(int mode){
        tap=0;
        NotificationManager nm=getSystemService(NotificationManager.class);
        boolean posted=false;
        try{
            nm.createNotificationChannel(new NotificationChannel("prompt","Screen sharing requests",IMPORTANCE_DEFAULT));
            if(nm.areNotificationsEnabled()&&nm.getNotificationChannel("prompt").getImportance()!=IMPORTANCE_NONE){
                Notification n=new Notification.Builder(this,"prompt").setSmallIcon(R.drawable.capture_record)
                    .setContentTitle(CaptureConsent.title(mode)).setContentText("Tap to open Android’s sharing prompt for "+name)
                    .setContentIntent(CaptureConsent.action(this,mode,REQUEST)).setAutoCancel(true)
                    .setVisibility(Notification.VISIBILITY_PRIVATE).setTimeoutAfter(60000).build();
                nm.notify(REQUEST,n);posted=true;
            }
        }catch(RuntimeException ignored){}
        if(panel!=null)panel.help(mode,posted);
    }
    void clearRequest(){
        tap=0;
        getSystemService(NotificationManager.class).cancel(REQUEST);
    }
    boolean acceptRequest(long id){
        if(id!=0&&tap!=id)return false;
        if(consent!=0){message("Finish the open sharing prompt first");return false;}
        clearRequest();
        consent=SystemClock.elapsedRealtimeNanos();
        long token=consent;
        main.postDelayed(()->finishConsent(token),120000);
        away=0;
        if(panel!=null){
            panel.show(GamePanel.EDGE);
            panel.shell.setVisibility(View.INVISIBLE);
        }
        return true;
    }
    void finishConsent(long token){
        if(consent!=token)return;
        consent=0;generation++;away=0;lastEvent=System.currentTimeMillis();
        if(panel!=null){panel.shell.setVisibility(View.VISIBLE);panel.refresh();}
    }
    void foreground(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel("gaming","Game sessions",IMPORTANCE_LOW);ch.setShowBadge(false);nm.createNotificationChannel(ch);
        PendingIntent end=PendingIntent.getService(this,1,new Intent(this,Session.class).setAction("end"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder n=new Notification.Builder(this,"gaming").setSmallIcon(R.drawable.s_sports_esports)
            .setContentTitle(name+" · Game mode").setContentText("Share only your game when prompted")
            .setContentIntent(open).setUsesChronometer(true).setOngoing(true).setOnlyAlertOnce(true);
        if(Settings.canDrawOverlays(this))
            n.addAction(new Notification.Action.Builder(null,"FPS",CaptureConsent.action(this,Capture.FPS,85)).build());
        n.addAction(new Notification.Action.Builder(null,"Record",CaptureConsent.action(this,Capture.RECORD,86)).build());
        n.addAction(new Notification.Action.Builder(null,"End session",end).build());
        startForeground(ID,n.build());
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null||"end".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        pkg=i.getStringExtra("pkg");name=i.getStringExtra("name");
        if(pkg==null){stopSelf();return START_NOT_STICKY;}
        cleanup();
        start=SystemClock.elapsedRealtime();
        try{foreground();}catch(Exception e){message("Game mode unavailable");stopSelf();return START_NOT_STICKY;}
        running=true;owner=this;p=prefs(this);state=state(this);
        lastEvent=System.currentTimeMillis();away=0;
        ResultReceiver ready=i.getParcelableExtra("ready");
        boolean apply=p.getBoolean("mode."+pkg,true);
        if(apply){
            if(p.getBoolean("quiet",false)||p.getBoolean("calls",false))focus(p.getBoolean("quiet",false),p.getBoolean("calls",false));
            if(p.getBoolean("brightness",false))display(true);
            if(p.getBoolean("mute",false))audio(true);
            if(filters.enabled())filters.choose(RootFilters.preset(p));
            if(p.getBoolean("bubble",true)&&Settings.canDrawOverlays(this))try{panel=new GamePanel(this);}catch(Exception e){message("In-game overlay unavailable");}
        }
        captureOnly=!quiet&&!calls&&!brightness&&!mute&&panel==null;
        if(ready!=null){
            Bundle response=new Bundle();response.putLong("session",start);ready.send(1,response);
        }else if(captureOnly&&!filters.running()){stopSelf();return START_NOT_STICKY;}
        main.post(tick);
        return START_NOT_STICKY;
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!running)return;
            long elapsed=SystemClock.elapsedRealtime()-start;
            if(elapsed>=4*3600000L){stopSelf();return;}
            if(captureOnly&&elapsed>8000&&Capture.active()==0&&!filters.running()){stopSelf();return;}
            filters.tick();
            if(panel!=null)panel.tick(elapsed);
            if(!busy&&(p.getBoolean("auto",true)||Capture.active()!=0||filters.running())&&Games.access(Session.this)){
                busy=true;
                int token=generation;String game=pkg;long from=lastEvent;long end=System.currentTimeMillis();
                events.execute(()->{
                    int active=0;
                    try{
                        UsageEvents log=getSystemService(UsageStatsManager.class).queryEvents(from,end);
                        UsageEvents.Event e=new UsageEvents.Event();
                        while(log!=null&&log.hasNextEvent()){
                            log.getNextEvent(e);int type=e.getEventType();
                            if(type==UsageEvents.Event.ACTIVITY_RESUMED)active=game.equals(e.getPackageName())?1:-1;
                            if(type==UsageEvents.Event.ACTIVITY_PAUSED&&game.equals(e.getPackageName()))active=-1;
                            if(type==UsageEvents.Event.SCREEN_NON_INTERACTIVE)active=-1;
                        }
                    }catch(Exception ignored){}
                    int result=active;
                    main.post(()->{
                        busy=false;if(token!=generation||!running)return;
                        lastEvent=end;
                        if(result==1)away=0;
                        else if(result==-1&&away==0)away=SystemClock.elapsedRealtime();
                        if(consent!=0||tap!=0||filters.waiting())away=0;
                        else if(away>0){
                            long since=SystemClock.elapsedRealtime()-away;
                            if(since>=3500&&Capture.active()!=0)Capture.end();
                            if(since>=3500&&filters.running())filters.stop();

                            if(since>=12000&&p.getBoolean("auto",true))stopSelf();
                        }
                    });
                });
            }
            main.postDelayed(this,expanded?1000:2500);
        }
    };
    int dp(int i){return Math.round(i*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int col,int r){GradientDrawable b=new GradientDrawable();b.setColor(col);b.setCornerRadius(dp(r));return b;}
    void cleanup(){
        generation++;main.removeCallbacksAndMessages(null);owner=null;
        busy=false;clearRequest();consent=0;
        if(panel!=null){panel.close();panel=null;}
        filters.stop();Capture.end();
        expanded=false;quiet=calls=brightness=mute=false;restore(this);
    }
    public void onTaskRemoved(Intent root){
        if(root==null||root.getComponent()==null||!Main.class.getName().equals(root.getComponent().getClassName()))return;
        stopSelf();
    }
    @Override public void onDestroy(){running=false;cleanup();events.shutdownNow();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}

