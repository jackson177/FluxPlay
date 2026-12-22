package dev.fluxwave.play;

import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import java.io.*;
import java.util.concurrent.*;

/** Session-owned display adjustments. All su and pipe I/O runs off the UI thread. */
final class RootFilters {
    private final Session session;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile Request request;
    private final ContentObserver displayChanges;
    static final class Request {
        volatile int wanted;
        volatile int applied=-1;
        volatile long heartbeat=SystemClock.elapsedRealtime();
    }
    RootFilters(Session session){
        this.session=session;
        displayChanges=new ContentObserver(session.main){
            @Override public void onChange(boolean selfChange){
                if(running()){stop();session.message("Filter stopped because display settings changed");}
            }
        };
    }
    static int preset(SharedPreferences p){
        int value=p.getInt("launchGrade",-1);
        return value>=0&&value<Capture.EFFECTS.length?value:-1;
    }
    boolean enabled(){return preset(session.p)>=0;}
    boolean running(){return request!=null;}
    boolean waiting(){Request r=request;return r!=null&&r.applied!=r.wanted;}
    void choose(int grade){
        if(!enabled()||grade<0||grade>3)return;
        if(request!=null){request.wanted=grade;return;}
        Request r=new Request();r.wanted=grade;request=r;
        try{
            for(String key:new String[]{"night_display_activated","reduce_bright_colors_activated",
                    "accessibility_display_inversion_enabled","accessibility_display_daltonizer_enabled"})
                session.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key),false,displayChanges);
        }catch(RuntimeException ignored){}
        worker.execute(()->run(r));
    }
    void tick(){
        Request r=request;
        if(r==null)return;
        if(!session.getSystemService(PowerManager.class).isInteractive()||!enabled()){stop();return;}
        r.heartbeat=SystemClock.elapsedRealtime();
    }
    void stop(){
        if(request==null)return;
        request=null;
        try{session.getContentResolver().unregisterContentObserver(displayChanges);}catch(RuntimeException ignored){}
    }
    private boolean live(Request r){
        return request==r&&SystemClock.elapsedRealtime()-r.heartbeat<7000;
    }
    private static void send(OutputStream stream,int code)throws IOException{
        stream.write(code);stream.flush();
    }
    private void run(Request r){
        if(!live(r))return;
        String error="Root unavailable. Check your root manager for Flux Play.";
        Process process=null;
        boolean ready=false,reset=false;
        try{
            String apk=session.getApplicationInfo().sourceDir;
            // Never use a user-editable script, path or shell argument.
            if(!apk.matches("/[-A-Za-z0-9_./+=~]+/base\\.apk")||apk.contains(".."))throw new IOException();
            String command="CLASSPATH='"+apk+"' exec /system/bin/app_process /system/bin dev.fluxwave.play.DisplayFilterTool";
            process=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
            try(BufferedReader replies=new BufferedReader(new InputStreamReader(process.getInputStream()));
                OutputStream input=process.getOutputStream()){
                long deadline=SystemClock.elapsedRealtime()+30000,nextPing=0;
                int sent=-1;
                while(live(r)){
                    long now=SystemClock.elapsedRealtime();
                    if(!process.isAlive()&&!replies.ready())break;
                    if(replies.ready()){
                        String result=replies.readLine();
                        if(result==null)break;
                        if(result.equals("FluxFilter/conflict")){
                            error="Turn off Night Light, Extra Dim, inversion and color correction first.";break;
                        }
                        if(result.equals("FluxFilter/unsupported")){
                            error="This Android build doesn’t support root display filters.";break;
                        }
                        if(result.equals("FluxFilter/ready")){
                            ready=true;error="Root display connection ended.";
                        }
                        if(result.equals("FluxFilter/applied")&&sent>=0){
                            r.applied=sent;

                        }
                    }
                    if(!live(r))break;
                    if(ready&&sent==r.applied&&sent!=r.wanted){
                        sent=r.wanted;send(input,'0'+sent);deadline=now+4000;
                    }
                    if((!ready||sent!=r.applied)&&now>=deadline)break;
                    if(ready&&now>=nextPing){send(input,'K');nextPing=now+1500;}
                    Thread.sleep(90);
                }
                if(process.isAlive()){
                    send(input,'X');
                    process.waitFor(1500,TimeUnit.MILLISECONDS);
                }
                while(replies.ready()){
                    String line=replies.readLine();
                    if(line==null)break;
                    if("FluxFilter/reset".equals(line))reset=true;
                }
            }
        }catch(Exception e){
            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
        }finally{
            // EOF also releases the transform if the app or the session disappears.
            if(process!=null&&!ready&&process.isAlive())process.destroy();
            String notice=error;
            boolean warn=r.applied>=0&&!reset;
            session.main.post(()->{
                if(request==r){stop();session.message(notice);}
                if(warn&&request==null)session.message("Couldn’t verify color reset. If needed, toggle Night Light on and off.");
            });
        }
    }
}
