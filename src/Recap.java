package dev.fluxwave.play;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import static android.view.Gravity.*;
import static dev.fluxwave.play.Games.*;
import static dev.fluxwave.play.Main.*;
import static dev.fluxwave.play.R.drawable.*;

final class Recap {
    final Main h;
    final List<Game> games=new ArrayList<>();
    final boolean[] active=new boolean[30];
    long total;
    int streak,activeDays;
    Recap(Main h){
        this.h=h;
        for(Game g:h.games){
            if(g.sum(1)>0){games.add(g);total+=g.sum(1);}
            for(int i=0;i<30;i++)if(g.days[i]>0)active[i]=true;
        }
        games.sort(Comparator.comparingLong((Game g)->g.sum(1)).reversed());
        for(int i=23;i<30;i++)if(active[i])activeDays++;
        for(int i=active[29]?29:28;i>=0&&active[i];i--)streak++;
    }
    void open(){
        if(!h.data.usage){h.usage();return;}
        LinearLayout box=h.sheet("Your week");
        if(games.isEmpty()){
            h.add(box,h.label("No games recorded in the last 7 days.",16,h.sub,450),F,W,20);badges(box);return;
        }
        LinearLayout card=h.add(box,h.style(h.col(),h.surface,25,null),F,W,12);
        card.setClipToOutline(true);
        FrameLayout art=h.add(card,new FrameLayout(h),F,190,0);
        ImageView cover=h.put(art,new ImageView(h),F,F,CENTER,0,0);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);Online.cover(cover,games.get(0));
        View shade=h.put(art,new View(h),F,F,CENTER,0,0);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xed090812,0x34000000,0x78050812}));
        LinearLayout title=h.put(art,h.col(),F,W,BOTTOM,0,0);h.pad(title,16,14);
        h.add(title,h.label("FLUX PLAY   /   LAST 7 DAYS",12,Color.WHITE,700),F,W,0);
        h.add(title,h.single(h.label(h.p.getString("playerName","Player"),26,Color.WHITE,720)),F,W,6);
        h.add(title,h.label(duration(total)+"  ·  "+activeDays+" active days",16,Color.WHITE,560),F,W,4);
        LinearLayout podium=h.add(card,h.h(),F,W,0);podium.setGravity(BOTTOM|CENTER_HORIZONTAL);h.pad(podium,10,15);
        for(int i:new int[]{1,0,2}){
            if(i>=games.size())continue;
            Game g=games.get(i);LinearLayout place=h.add(podium,h.col(),0,W,0);place.setGravity(CENTER);
            int size=i==0?59:46;
            h.add(place,h.gameIcon(g),size,size,0);
            h.add(place,h.center(h.single(h.label(g.name,13,h.ink,610))),F,W,7);
            h.add(place,h.center(h.label(duration(g.sum(1)),12,h.sub,460)),F,W,3);
            h.add(place,h.style(h.center(h.label("#"+(i+1),18,i==0?h.on:h.tint,720)),i==0?h.tint:h.soft,16,null),F,62-12*i,8);
            place.setOnClickListener(v->h.details(g,place));
        }
        h.add(card,h.center(h.label(streak+" day streak   ·   "+LocalDate.now(),13,h.sub,540)),F,42,0);
        h.add(box,h.pill("Save & share recap",true,()->share(card)),F,50,14);
        h.add(box,h.label("Saves this card to Pictures/Flux Play, then opens Android’s share menu.",13,h.sub,440),F,W,8);
        badges(box);
    }
    void badges(LinearLayout box){
        h.add(box,h.label("Local badges",20,h.ink,680),F,W,18);
        badge(box,"Explorer","Play 3 games in a week",games.size()>=3,"variety");
        badge(box,"On a roll","Play 3 days in a row",streak>=3,"streak");
        badge(box,"Full week","Play every day for a week",activeDays==7,"seven");
        badge(box,"Collector","Add 10 games to your library",h.games.size()>=10,"library");
        h.add(box,h.label("Based on available Android records. Streaks use up to 30 days and include yesterday if you haven’t played today.",13,h.sub,460),F,W,10);
    }
    void badge(LinearLayout box,String title,String text,boolean earned,String key){
        if(earned)h.set("award."+key,true);
        boolean won=h.enabled("award."+key);
        h.item(box,won?s_star:s_lock,title,won?"Earned  ·  "+text:text,null);
    }
    void share(View view){
        if(view.getWidth()==0||view.getHeight()==0)return;
        Bitmap img=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(img);canvas.drawColor(h.bg);view.draw(canvas);
        h.worker.execute(()->{
            Uri file=null;ContentResolver cr=h.getContentResolver();
            try{
                ContentValues meta=new ContentValues();
                meta.put(MediaStore.Images.Media.DISPLAY_NAME,"Flux_Play_"+System.currentTimeMillis()+".png");
                meta.put(MediaStore.Images.Media.MIME_TYPE,"image/png");meta.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Flux Play");
                meta.put(MediaStore.Images.Media.IS_PENDING,1);
                file=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,meta);
                if(file==null)throw new IOException();
                try(OutputStream os=cr.openOutputStream(file)){if(os==null||!img.compress(Bitmap.CompressFormat.PNG,100,os))throw new IOException();}
                meta.clear();meta.put(MediaStore.Images.Media.IS_PENDING,0);
                if(cr.update(file,meta,null,null)!=1)throw new IOException();
                Intent share=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,file)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                h.runOnUiThread(()->{if(!h.isDestroyed())h.open(Intent.createChooser(share,"Share recap"));});
            }catch(Exception e){
                if(file!=null)try{cr.delete(file,null,null);}catch(Exception ignored){}
                h.runOnUiThread(()->h.toast("Couldn’t save card"));
            }finally{img.recycle();}
        });
    }
    void overview(){
        LinearLayout panel=h.add(h.page,h.style(h.h(),h.surface,24,this::open),F,W,12);h.pad(panel,14,16);
        if(total>0)h.add(panel,new Ring(h,games,total),86,86,0);
        LinearLayout text=h.add(panel,h.col(),0,W,total>0?15:0);
        h.add(text,h.label("Weekly recap",19,h.ink,670),F,W,0);
        h.add(text,h.label(streak+" day streak  ·  "+duration(total),14,h.sub,540),F,W,4);
        if(total>0)h.add(text,h.single(h.label(games.get(0).name+"  ·  "+Math.round(100f*games.get(0).sum(1)/total)+"%",13,h.tint,560)),F,W,6);
        h.add(panel,h.icon(s_chevron_right,h.sub),21,21,3);
    }
    static class Ring extends View{
        final Main h;final long[] times=new long[4];final long total;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF bounds=new RectF();
        float fraction=1;
        Ring(Main h,List<Game> games,long total){
            super(h);this.h=h;this.total=total;
            for(int i=0;i<games.size();i++)times[Math.min(i,3)]+=games.get(i).sum(1);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(h.dp(10));
            if(h.motion()){
                android.animation.ValueAnimator sweep=android.animation.ValueAnimator.ofFloat(0,1);
                sweep.addUpdateListener(a->{fraction=(float)a.getAnimatedValue();invalidate();});
                sweep.setDuration(h.ms(420));sweep.start();
            }
        }
        protected void onDraw(Canvas c){
            float angle=-90;int inset=h.dp(6);bounds.set(inset,inset,getWidth()-inset,getHeight()-inset);
            int[] colors={h.tint,h.green,Expressive.mix(h.tint,0xffec7099,.8f),h.sub};
            for(int i=0;i<4;i++){
                float arc=360f*times[i]/total*fraction;paint.setColor(colors[i]);
                c.drawArc(bounds,angle,Math.max(0,arc-(times[i]==total?0:2)),false,paint);angle+=arc;
            }
        }
    }
}