package dev.fluxwave.play;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Capture extends Service {
    static final int FPS=1,RECORD=2,COLOR=3;
    static final String[] EFFECTS={"Game HDR","Saturated","Bright","Bright & saturated"};
    static java.lang.ref.WeakReference<Capture> current=new java.lang.ref.WeakReference<>(null);
    static int active(){Capture c=current.get();return c==null?0:c.mode;}
    static void end(){Capture c=current.get();if(c!=null)c.close();}
    static void setEffect(int mode){Capture c=current.get();if(c!=null&&c.mode>=COLOR&&c.preview!=null){c.effect(mode);c.notifyRunning();}}
    int mode,w,h,density;
    String problem="Android couldn’t start the capture service";
    long session;
    MediaProjection projection;
    VirtualDisplay display;
    MediaRecorder recorder;
    ParcelFileDescriptor fd;
    Uri file;
    boolean writing,closed;
    WindowManager wm;
    WindowManager.LayoutParams params;
    TextureView preview;
    Surface output;
    TextView meter;
    ImageReader reader;
    HandlerThread thread;
    final AtomicInteger frames=new AtomicInteger();
    final Handler main=new Handler(Looper.getMainLooper());
    long previous,recordStart;
    int latest=-1;
    String gameId;
    static int fpsNow(){Capture c=current.get();return c==null?-1:c.latest;}
    static long recordingSince(){Capture c=current.get();return c==null?0:c.recordStart;}
    final MediaProjection.Callback callback=new MediaProjection.Callback(){
        public void onStop(){close();}
        public void onCapturedContentVisibilityChanged(boolean visible){
            if(!visible&&mode>=COLOR)close();
        }
        public void onCapturedContentResize(int width,int height){
            if(closed||width<=0||height<=0||mode<COLOR||preview==null||display==null)return;
            try{
                SurfaceTexture texture=preview.getSurfaceTexture();
                if(texture!=null){
                    texture.setDefaultBufferSize(width,height);
                    display.resize(width,height,density);
                    fit(width,height);
                }
            }catch(Exception e){close();}
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void say(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i==null||"stop".equals(i.getAction())){close();return START_NOT_STICKY;}
        if(current.get()!=null)return START_NOT_STICKY;
        if(closed){stopSelf();return START_NOT_STICKY;}
        mode=i.getIntExtra("mode",0);session=i.getLongExtra("session",-1);
        if(!Session.active(session)||mode<1||mode>=COLOR+EFFECTS.length){stopSelf();return START_NOT_STICKY;}
        current=new java.lang.ref.WeakReference<>(this);
        try{
            wm=getSystemService(WindowManager.class);density=getResources().getDisplayMetrics().densityDpi;
            android.util.DisplayMetrics screen=new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(screen);w=screen.widthPixels;h=screen.heightPixels;
            notifyRunning();
            main.postDelayed(new Runnable(){
                @Override public void run(){
                    if(closed)return;
                    if(!Session.active(session)||!getSystemService(PowerManager.class).isInteractive()){close();return;}
                    main.postDelayed(this,1000);
                }
            },1000);
            problem="Screen sharing expired. Try again.";
            Intent grant=i.getParcelableExtra("grant");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(callback,main);
            if(mode==RECORD){
                // Let the game resume and settle into its preferred orientation before fixing the video size.
                main.postDelayed(()->{
                    if(closed)return;
                    if(!Session.active(session)||!getSystemService(PowerManager.class).isInteractive()){close();return;}
                    try{
                        wm.getDefaultDisplay().getRealMetrics(screen);w=screen.widthPixels;h=screen.heightPixels;
                        record();say("Recording started · Tap Record again to save");
                    }catch(Exception e){fail(e);}
                },850);
            }else{
                problem="Allow display over other apps for Flux Play";
                if(!android.provider.Settings.canDrawOverlays(this))throw new SecurityException();
                if(mode==FPS)count();else filter();
            }
            Session.refreshControls();
        }catch(Exception e){fail(e);}
        return START_NOT_STICKY;
    }
    void fail(Exception e){
        if(closed)return;
        android.util.Log.w("FluxCapture",problem,e);
        say(problem);close();
    }
    void notifyRunning(){
        String title=mode==RECORD?"Recording screen":mode==FPS?"Measuring capture FPS":EFFECTS[mode-COLOR]+" filter";
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("capture","Screen capture",NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi=PendingIntent.getService(this,83,new Intent(this,Capture.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification note=new Notification.Builder(this,"capture").setSmallIcon(R.drawable.capture_record)
            .setContentTitle(title).setContentText("Tap to stop capture").setContentIntent(pi)
            .setOngoing(true).setOnlyAlertOnce(true).setUsesChronometer(true)
            .addAction(new Notification.Action.Builder(null,"Stop",pi).build()).build();
        startForeground(83,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
    }
    void connect(Surface surface,int width,int height){
        problem="Android couldn’t share this screen";
        display=projection.createVirtualDisplay("Flux Play",width,height,density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,main);
        if(display==null)throw new IllegalStateException();
    }
    void record()throws Exception{
        problem="Can’t create a video. Check available storage.";
        ContentValues values=new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME,"FluxPlay_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date())+".mp4");
        values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
        values.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/Flux Play");
        values.put(MediaStore.Video.Media.IS_PENDING,1);
        file=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
        if(file==null)throw new IOException();
        fd=getContentResolver().openFileDescriptor(file,"rw");
        if(fd==null)throw new IOException();
        problem="No compatible H.264 recording size found";
        Exception last=null;
        for(int limit:new int[]{1920,1280,960,640}){
            int[] size=VideoSize.fit(w,h,limit);
            int width=size[0],height=size[1];
            int bitrate=limit>=1920?8000000:limit>=1280?4500000:2000000;
            try{
                recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                recorder.setOutputFile(fd.getFileDescriptor());
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
                recorder.setVideoEncodingBitRate(bitrate);
                recorder.setVideoSize(width,height);recorder.setVideoFrameRate(30);
                recorder.prepare();output=recorder.getSurface();
            }catch(Exception e){
                last=e;
                if(recorder!=null)try{recorder.release();}catch(RuntimeException ignored){}
                recorder=null;
                try{android.system.Os.ftruncate(fd.getFileDescriptor(),0);android.system.Os.lseek(fd.getFileDescriptor(),0,android.system.OsConstants.SEEK_SET);}
                catch(Exception storage){problem="Couldn’t prepare the video file";throw storage;}
                continue;
            }
            recorder.setOnErrorListener((r,a,b)->main.post(()->{
                if(!closed){say("Recording interrupted by the device");close();}
            }));
            recorder.setOnInfoListener((r,a,b)->{if(a==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)main.post(this::close);});
            // Android grants one virtual display per consent. Only connect after preparation succeeds.
            connect(output,width,height);
            problem="Video encoder couldn’t start. Close other recorders.";
            recorder.start();writing=true;recordStart=SystemClock.elapsedRealtime();
            if(Session.owner!=null)gameId=Session.owner.pkg;return;
        }
        throw new IOException("H.264 setup failed",last);
    }
    WindowManager.LayoutParams window(int width,int height){
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.CENTER;
        if(Build.VERSION.SDK_INT>=30)lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        return lp;
    }
    final Runnable update=new Runnable(){
        public void run(){
            if(closed)return;
            long now=SystemClock.elapsedRealtime();
            int fps=Math.round(frames.getAndSet(0)*1000f/Math.max(1,now-previous));previous=now;
            latest=fps;meter.setText(fps+" capture FPS");main.postDelayed(this,1000);
        }
    };
    void count(){
        int width=Math.max(2,Math.round(w*192f/Math.max(w,h))),height=Math.max(2,Math.round(h*192f/Math.max(w,h)));
        problem="Android couldn’t create the FPS counter";
        thread=new HandlerThread("FluxFrameCount");thread.start();
        reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3);
        reader.setOnImageAvailableListener(r->{
            try(Image frame=r.acquireNextImage()){if(frame!=null)frames.incrementAndGet();}
            catch(RuntimeException e){main.post(()->{if(!closed){problem="Android couldn’t read captured frames";fail(e);}});}
        },new Handler(thread.getLooper()));
        meter=new TextView(this);meter.setTextColor(0xffabf2c8);meter.setTypeface(Typeface.DEFAULT_BOLD);
        meter.setTextSize(12);meter.setText("Capture FPS");meter.setPadding(dp(10),dp(6),dp(10),dp(6));
        android.graphics.drawable.GradientDrawable chip=new android.graphics.drawable.GradientDrawable();
        chip.setColor(0xff14251f);chip.setCornerRadius(dp(22));meter.setBackground(chip);
        params=window(-2,-2);params.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;params.y=dp(26);params.alpha=.74f;
        problem="FPS overlay blocked. Allow display over other apps.";
        wm.addView(meter,params);connect(reader.getSurface(),width,height);
        previous=SystemClock.elapsedRealtime();main.postDelayed(update,1000);say("Capture FPS enabled");
    }
    void fit(int width,int height){
        Display d=wm.getDefaultDisplay();android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();d.getRealMetrics(metrics);
        float scale=Math.min(metrics.widthPixels/(float)width,metrics.heightPixels/(float)height);
        params.width=Math.round(width*scale);params.height=Math.round(height*scale);
        wm.updateViewLayout(preview,params);
    }
    void filter(){
        preview=new TextureView(this);preview.setOpaque(false);
        params=window(-1,-1);params.alpha=.73f;
        effect(mode);
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
            public void onSurfaceTextureAvailable(SurfaceTexture texture,int width,int height){
                if(closed||display!=null)return;
                try{texture.setDefaultBufferSize(width,height);output=new Surface(texture);connect(output,width,height);}
                catch(Exception e){say("Live filter unavailable");close();}
            }
            public void onSurfaceTextureSizeChanged(SurfaceTexture s,int x,int y){}
            public void onSurfaceTextureUpdated(SurfaceTexture s){}
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s){if(!closed)main.post(Capture.this::close);return true;}
        });
        wm.addView(preview,params);
        Session.raiseControls();
    }
    void effect(int newMode){
        mode=newMode;
        ColorMatrix m=new ColorMatrix();
        switch(mode-COLOR){
            case 0:m.setSaturation(1.26f);m.postConcat(rgb(1.21f,1.23f,1.26f,-16,-18,-19));break;
            case 1:m.setSaturation(1.5f);break;
            case 2:m=rgb(1.03f,1.03f,1.03f,24,24,24);break;
            case 3:m.setSaturation(1.46f);m.postConcat(rgb(1.06f,1.06f,1.06f,18,18,18));break;
        }
        Paint layer=new Paint();layer.setColorFilter(new ColorMatrixColorFilter(m));
        preview.setLayerPaint(layer);preview.invalidate();
        if(!Games.prefs(this).getBoolean("reduce",false)){
            preview.setAlpha(.32f);preview.animate().alpha(1).setDuration(205).start();
        }
    }
    static ColorMatrix rgb(float r,float g,float b,float dr,float dg,float db){
        return new ColorMatrix(new float[]{r,0,0,0,dr, 0,g,0,0,dg, 0,0,b,0,db, 0,0,0,1,0});
    }
    void close(){
        if(closed)return;closed=true;main.removeCallbacksAndMessages(null);
        if(current.get()==this)current.clear();
        boolean saved=false;
        if(writing)try{recorder.stop();saved=true;}catch(Exception ignored){}
        if(display!=null)try{display.release();}catch(Exception ignored){}
        if(projection!=null)try{projection.unregisterCallback(callback);projection.stop();}catch(Exception ignored){}
        if(reader!=null)try{reader.close();}catch(Exception ignored){}
        if(thread!=null)thread.quitSafely();
        if(output!=null)try{output.release();}catch(Exception ignored){}
        if(recorder!=null)try{recorder.release();}catch(Exception ignored){}
        if(fd!=null)try{fd.close();}catch(Exception ignored){}
        if(file!=null)try{
            if(saved){
                ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.IS_PENDING,0);
                if(getContentResolver().update(file,v,null,null)<1)throw new IOException();
                if(gameId!=null)MediaShelf.remember(this,gameId,file);
                say("Saved in Movies/Flux Play");
            }else{getContentResolver().delete(file,null,null);if(writing)say("Clip too short or storage unavailable");}
        }catch(Exception e){say("Couldn’t save this clip");}
        if(meter!=null)try{wm.removeViewImmediate(meter);}catch(Exception ignored){}
        if(preview!=null)try{wm.removeViewImmediate(preview);}catch(Exception ignored){}
        Session.refreshControls();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){close();super.onDestroy();}
}
