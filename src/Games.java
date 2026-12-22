package dev.fluxwave.play;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import java.time.*;
import java.util.*;

final class Games {
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("play",0);}
    static boolean access(Context c) {
        try {return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;}
        catch(Exception e){return false;}
    }
    static final class Game {
        String id,name,original;
        ComponentName component;
        boolean detected;
        long installed,last;
        long[] days=new long[30];
        long sum(int range){
            long s=0;
            for(int i=range==0?29:range==1?23:0;i<30;i++) s+=days[i];
            return s;
        }
        boolean pinned(SharedPreferences p){return p.getBoolean("pin."+id,false);}
        boolean added(SharedPreferences p){
            return p.getBoolean("added."+id,detected&&p.getBoolean("detect",true));
        }
        Intent intent(){return Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);}
    }
    final List<Game> apps=new ArrayList<>();
    final Map<String,Game> map=new HashMap<>();
    boolean usage;
    static Games scan(Context c){
        Games result=new Games();
        PackageManager pm=c.getPackageManager();
        SharedPreferences p=prefs(c);
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo i:pm.queryIntentActivities(query,0))try{
            ApplicationInfo a=i.activityInfo.applicationInfo;
            String id=a.packageName;
            if(!i.activityInfo.exported||c.getPackageName().equals(id)||result.map.containsKey(id))continue;
            Game g=new Game();
            g.id=id;
            g.original=a.loadLabel(pm).toString().replace('\n',' ').trim();
            g.name=p.getString("alias."+id,g.original);
            g.component=new ComponentName(id,i.activityInfo.name);
            g.detected=a.category==ApplicationInfo.CATEGORY_GAME||(a.flags&ApplicationInfo.FLAG_IS_GAME)!=0;
            g.last=p.getLong("last."+id,0);
            if(g.added(p))g.installed=pm.getPackageInfo(id,0).firstInstallTime;
            result.apps.add(g);
            result.map.put(id,g);
        }catch(Exception ignored){}
        result.apps.sort(Comparator.comparing(g->g.name,String.CASE_INSENSITIVE_ORDER));
        result.usage=access(c);
        if(result.usage)try{
            ZoneId zone=ZoneId.systemDefault();
            LocalDate today=LocalDate.now(zone);
            long start=today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli();
            long now=System.currentTimeMillis();
            List<UsageStats> stats=c.getSystemService(UsageStatsManager.class).queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,start,now);
            for(UsageStats u:stats){
                Game g=result.map.get(u.getPackageName());
                if(g==null||!g.added(p)||u.getTotalTimeInForeground()<=0) continue;
                long t=Math.min(now,u.getLastTimeUsed());
                int d=29+(int)(Instant.ofEpochMilli(t).atZone(zone).toLocalDate().toEpochDay()-today.toEpochDay());
                if(d>=0&&d<30)g.days[d]+=u.getTotalTimeInForeground();
                if(t>g.last)g.last=t;
            }
        }catch(Exception e){result.usage=false;}
        return result;
    }
    static final android.util.LruCache<String,Bitmap> icons=new android.util.LruCache<>(90);
    static Bitmap icon(Context c,Game g){
        Bitmap b=icons.get(g.id);
        if(b!=null)return b;
        try{
            Drawable d=c.getPackageManager().getActivityIcon(g.component).mutate();
            b=Bitmap.createBitmap(164,164,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(b);
            if(d instanceof AdaptiveIconDrawable){
                // Draw both layers directly so OEM squircle masks cannot leave corners on a circle.
                AdaptiveIconDrawable adaptive=(AdaptiveIconDrawable)d;
                for(Drawable layer:new Drawable[]{adaptive.getBackground(),adaptive.getForeground()}){
                    if(layer!=null){layer.setBounds(-41,-41,205,205);layer.draw(canvas);}
                }
            }else{
                d.setBounds(0,0,164,164);d.draw(canvas);
            }
            icons.put(g.id,b);
        }catch(Exception ignored){}
        return b;
    }
    static String duration(long time){
        if(time<60000)return time>0?"<1m":"0m";
        long m=time/60000;
        return m<60?m+"m":m/60+"h "+m%60+"m";
    }
}
