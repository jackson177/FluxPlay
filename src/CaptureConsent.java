package dev.fluxwave.play;

import android.app.*;
import android.content.*;
import android.media.projection.*;
import android.os.*;
import android.widget.Toast;

/** The same non-exported activity handles a button tap and a user-opened notification. */
public class CaptureConsent extends Activity {
    int mode;
    long session,token;
    boolean asked;
    final Handler main=new Handler(Looper.getMainLooper());
    // A successful startActivity call can still leave this translucent activity in front.
    final Runnable checkPrompt=()->{
        if(asked&&!isFinishing()&&hasWindowFocus()&&Session.active(session)&&Session.owner.consent==token){
            asked=false;
            new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("No sharing prompt")
                .setMessage("Try again or start FPS or recording from your game’s details in Flux Play.")
                .setPositiveButton("Try again",(dialog,which)->ask())
                .setNegativeButton("Cancel",(dialog,which)->finish())
                .setOnCancelListener(dialog->finish()).show();
        }
    };
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        main.removeCallbacks(checkPrompt);
        if(focused&&asked)main.postDelayed(checkPrompt,1800);
    }
    static String title(int mode){
        return mode==Capture.FPS?"Show capture FPS":mode==Capture.RECORD?"Record screen":"Apply game filter";
    }
    static Intent request(Session s,int mode){
        return new Intent(s,CaptureConsent.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("mode",mode).putExtra("session",s.start);
    }
    static PendingIntent action(Session s,int mode,int code){
        return PendingIntent.getActivity(s,code,request(s,mode),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static boolean begin(Context c,long session,int mode,Intent grant){
        if(!Session.active(session)||Capture.active()!=0)return false;
        try{
            c.startForegroundService(new Intent(c,Capture.class)
                .putExtra("grant",grant).putExtra("mode",mode).putExtra("session",session));
            return true;
        }catch(RuntimeException e){return false;}
    }
    void message(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        mode=getIntent().getIntExtra("mode",0);
        session=getIntent().getLongExtra("session",-1);
        if(!Session.active(session)||mode<1||mode>=Capture.COLOR+Capture.EFFECTS.length){
            message("Launch the game again to use capture");finish();return;
        }
        Session s=Session.owner;
        if(state!=null){token=state.getLong("token");asked=state.getBoolean("asked");}
        if(Capture.active()!=0){message("Stop the active capture first");finish();return;}
        if(token==0){
            if(!s.acceptRequest(getIntent().getLongExtra("tap",0))){finish();return;}
            token=s.consent;
        }else if(token!=s.consent){finish();return;}
        if(asked)return;
        if(mode>=Capture.COLOR&&Build.VERSION.SDK_INT<37){
            new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Share only the game")
                .setMessage("Choose one app and select your game. Cancel if only full-screen sharing is available. Sharing the entire screen would repeat the overlay. Filters may add latency. No video is saved.")
                .setNegativeButton("Cancel",(d,w)->finish())
                .setPositiveButton("Choose game",(d,w)->ask())
                .setOnCancelListener(d->finish()).show();
        }else ask();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putLong("token",token);state.putBoolean("asked",asked);super.onSaveInstanceState(state);
    }
    void ask(){
        try{
            MediaProjectionManager manager=getSystemService(MediaProjectionManager.class);
            Intent intent;
            if(mode>=Capture.COLOR&&Build.VERSION.SDK_INT>=37){
                MediaProjectionConfig config=new MediaProjectionConfig.Builder()
                    .setSourceEnabled(MediaProjectionConfig.PROJECTION_SOURCE_DISPLAY,false)
                    .setSourceEnabled(MediaProjectionConfig.PROJECTION_SOURCE_APP,true)
                    .setInitiallySelectedSource(MediaProjectionConfig.PROJECTION_SOURCE_APP).build();
                intent=manager.createScreenCaptureIntent(config);
            }else intent=manager.createScreenCaptureIntent();
            asked=true;
            startActivityForResult(intent,81);
            main.removeCallbacks(checkPrompt);main.postDelayed(checkPrompt,1800);
        }catch(Exception e){message("Android screen sharing is unavailable");finish();}
    }
    @Override protected void onActivityResult(int req,int result,Intent grant){
        super.onActivityResult(req,result,grant);
        if(req!=81)return;
        asked=false;main.removeCallbacks(checkPrompt);
        if(!Session.active(session)||Session.owner.consent!=token)message("Game session ended");
        else if(result!=RESULT_OK||grant==null)message("Screen sharing cancelled");
        else if(!begin(this,session,mode,grant))message("Couldn’t start capture. Try from game details.");
        finish();
    }
    @Override protected void onDestroy(){
        main.removeCallbacksAndMessages(null);
        if(!isChangingConfigurations()&&token!=0&&Session.active(session))Session.owner.finishConsent(token);
        super.onDestroy();
    }
}
