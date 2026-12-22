package dev.fluxwave.play;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.AtomicFile;
import android.widget.ImageView;
import java.io.*;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** User photos are private files, separate from the disposable online cache. */
final class PersonalArt {
    static final String PROFILE="profile",BANNER="player-banner";
    static File file(Context c,String key){
        String id=UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
        return new File(c.getFilesDir(),"photo-"+id+".jpg");
    }
    static boolean has(Context c,String key){return file(c,key).isFile();}
    static void remove(Context c,String key){
        new AtomicFile(file(c,key)).delete();Online.memory.remove("local:"+key);
    }
    static Bitmap pick(Context c,Uri uri,boolean avatar)throws IOException{
        if(uri==null||!"content".equals(uri.getScheme()))throw new IOException();
        Bitmap input=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),uri),(decoder,info,source)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            if(w<=0||h<=0||w>50000||h>50000)throw new IllegalArgumentException();
            float scale=Math.min(1,(avatar?1024f:1280f)/Math.max(w,h));
            if(!avatar)scale=Math.min(scale,900f/h);
            decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        int w=input.getWidth(),h=input.getHeight();
        int side=Math.min(w,h);
        if(side<24)throw new IOException();
        if(!avatar)return input.copy(Bitmap.Config.RGB_565,false);
        Bitmap crop=Bitmap.createBitmap(input,(w-side)/2,(h-side)/2,side,side);
        return side>512?Bitmap.createScaledBitmap(crop,512,512,true):crop;
    }
    static void save(Context c,String key,Bitmap b)throws IOException{
        AtomicFile target=new AtomicFile(file(c,key));
        FileOutputStream out=target.startWrite();
        try{
            if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException();
            target.finishWrite(out);
        }catch(IOException|RuntimeException e){target.failWrite(out);throw e;}
        Online.memory.put("local:"+key,b);
    }
    static boolean show(ImageView target,String key){
        Context c=target.getContext().getApplicationContext();
        File f=file(c,key);
        if(!f.isFile())return false;
        String tag="local:"+key;
        target.setTag(tag);
        Bitmap b=Online.memory.get(tag);
        if(b!=null)target.setImageBitmap(b);
        else Online.photos.execute(()->{
            BitmapFactory.Options opts=new BitmapFactory.Options();
            if(!key.equals(PROFILE))opts.inPreferredConfig=Bitmap.Config.RGB_565;
            Bitmap photo=BitmapFactory.decodeFile(f.getPath(),opts);
            if(photo!=null){
                if(f.isFile()&&Online.memory.get(tag)==null)Online.memory.put(tag,photo);
                Online.show(target,tag,photo);
            }
        });
        return true;
    }

    // Prefer the installed application's own landscape banner. If unavailable,
    // fill the frame with an art treatment made from the actual launcher icon.
    static Bitmap localCover(Context c,Games.Game game){
        Bitmap icon=Games.icon(c,game);
        Bitmap art=Bitmap.createBitmap(720,420,Bitmap.Config.RGB_565);
        Canvas canvas=new Canvas(art);
        int hue=Math.floorMod(game.id.hashCode(),360);
        int color=Color.HSVToColor(new float[]{hue,.58f,.56f});
        canvas.drawColor(color);
        try{
            Drawable banner=c.getPackageManager().getActivityBanner(game.component);
            if(banner==null)banner=c.getPackageManager().getApplicationBanner(game.id);
            if(banner!=null){
                banner=banner.mutate();banner.setBounds(0,0,720,420);banner.draw(canvas);return art;
            }
        }catch(Exception ignored){}
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        if(icon!=null){
            canvas.drawBitmap(icon,null,new Rect(-64,-208,784,640),p);
            canvas.drawColor(0x680c1124);
        }
        p.setShader(new LinearGradient(0,420,620,0,0xdd101323,0x18101220,Shader.TileMode.CLAMP));
        canvas.drawPaint(p);p.setShader(null);
        canvas.save();canvas.rotate(-23,360,210);
        for(int x=-100;x<900;x+=86){
            p.setColor(x%3==0?0x21ffffff:0x0cffffff);
            canvas.drawRoundRect(x,-70,x+62,480,31,31,p);
        }
        canvas.restore();
        if(icon!=null){
            p.setColor(Color.WHITE);
            p.setShader(new BitmapShader(icon,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
            Matrix m=new Matrix();m.setScale(304f/icon.getWidth(),304f/icon.getHeight());m.postTranslate(240,24);
            p.getShader().setLocalMatrix(m);
            canvas.drawCircle(392,176,152,p);
        }
        return art;
    }
}
