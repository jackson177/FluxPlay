package dev.fluxwave.play;

import android.content.*;
import android.graphics.*;
import android.widget.ImageView;
import android.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.text.*;
import org.xmlpull.v1.XmlPullParser;

final class Online {
    static final ExecutorService photos=Executors.newFixedThreadPool(2);
    static final ExecutorService images=Executors.newFixedThreadPool(3);
    static final LruCache<String,Bitmap> memory=new LruCache<>(12288){
        protected int sizeOf(String k,Bitmap b){return b.getByteCount()/1024;}
    };
    static final Map<String,Long> checked=new ConcurrentHashMap<>();
    static final Pattern feature=Pattern.compile("\\[\\s*500\\s*,\\s*1024\\s*\\]\\s*,\\s*\\[\\s*null\\s*,\\s*null\\s*,\\s*\"(https://play-lh\\.googleusercontent\\.com/[\\w-]+)");
    static final Pattern screen=Pattern.compile("<img\\b(?=[^>]{0,3000}alt=\"Screenshot \\d+\\b)[^>]{0,3000}?\\bsrc=\"(https://play-lh\\.googleusercontent\\.com/[\\w-]+)",Pattern.CASE_INSENSITIVE);
    static final String VALORANT="https://cmsassets.rgpub.io/sanity/images/dsfx7636/news/5101e4ee241fbfca261bf8150230236c46c8b991-3840x2160.png?w=1024&h=576&fit=crop&fm=jpg&q=85";
    static File dir(Context c){File f=new File(c.getCacheDir(),"media"); f.mkdirs();return f;}
    static long bytes(Context c){
        long n=0;File[] files=dir(c).listFiles();
        if(files!=null)for(File f:files)n+=f.length();
        return n;
    }
    static void clear(Context c){
        memory.evictAll();checked.clear();
        File[] files=dir(c).listFiles();
        if(files!=null)for(File f:files)f.delete();
    }
    static void trim(Context c){
        File[] files=dir(c).listFiles();
        if(files==null)return;
        long n=bytes(c);
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for(File f:files){
            if(n<48L*1024*1024)break;
            long len=f.length();if(f.delete())n-=len;
        }
    }
    static byte[] fetch(String url,int limit)throws IOException{
        if(!url.startsWith("https://"))throw new IOException();
        HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();
        h.setConnectTimeout(6500);h.setReadTimeout(9000);
        h.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.0.0 Mobile Safari/537.36");
        h.setRequestProperty("Accept-Language","en-US,en;q=0.8");
        try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];int n;
            while((n=in.read(buf))!=-1){
                if(out.size()+n>limit)throw new IOException();
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }finally{h.disconnect();}
    }
    static boolean valorant(Games.Game game){
        String words=(game.name+" "+game.id).toLowerCase(Locale.ROOT);
        return words.contains("valorant")||words.contains("spikestats")||words.contains("valking")||
            words.contains("valsync")||words.contains("valorwise")||words.contains("valotracker");
    }
    static byte[] artwork(Games.Game game)throws IOException{
        // Riot's map image gives companion apps a game scene instead of a chart or login screen.
        if(valorant(game))try{
            byte[] art=fetch(VALORANT,3000000);
            if(validImage(art))return art;
        }catch(IOException ignored){}
        String url="https://play.google.com/store/apps/details?id="+UriSafe(game.id)+"&hl=en";
        String country=Locale.getDefault().getCountry();
        if(!country.matches("[A-Z]{2}"))country="US";
        for(String region:new LinkedHashSet<>(Arrays.asList(country,"US"))){
            try{
                String html=new String(fetch(url+"&gl="+region,8000000),StandardCharsets.UTF_8);
                LinkedHashSet<String> urls=new LinkedHashSet<>();
                Matcher m=feature.matcher(html);
                // Other feature graphics on this page usually belong to suggested apps.
                if(m.find()&&html.substring(Math.max(0,m.start()-12),m.start()).contains("[[null,2,"))urls.add(m.group(1)+"=w1024-h500");
                m=screen.matcher(html);
                while(m.find()&&urls.size()<3)urls.add(m.group(1)+"=w1024-h600");
                for(String candidate:urls)try{
                    byte[] bytes=fetch(candidate,4000000);
                    if(validImage(bytes))return bytes;
                }catch(IOException ignored){}
            }catch(IOException ignored){}
        }
        throw new IOException("No store image");
    }
    static void cover(ImageView v,Games.Game game){
        if(PersonalArt.show(v,game.id))return;
        Context c=v.getContext().getApplicationContext();
        boolean remote=Games.prefs(c).getBoolean("art",true);
        String key=coverKey(game);
        Bitmap ready=remote?memory.get(key):null;
        if(ready!=null){v.setImageBitmap(ready);load(v,game.id,false,game);return;}
        String local="banner:"+game.id;
        Bitmap cached=memory.get(local);
        if(cached!=null)v.setImageBitmap(cached);
        else{
            v.setImageBitmap(Games.icon(c,game));
            photos.execute(()->{
                try{
                    Bitmap banner=PersonalArt.localCover(c,game);
                    memory.put(local,banner);
                    v.post(()->{if(local.equals(v.getTag())||key.equals(v.getTag())&&memory.get(key)==null)
                        v.setImageBitmap(banner);});
                }catch(RuntimeException ignored){}
            });
        }
        if(remote)load(v,game.id,false,game);else v.setTag(local);
    }
    static String coverKey(Games.Game game){return (valorant(game)?"val2-":"g")+game.id;}
    static String UriSafe(String id){return android.net.Uri.encode(id);}
    static boolean validImage(byte[] bytes){
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        return bounds.outWidth>=120&&bounds.outHeight>=60&&bounds.outWidth<=10000&&bounds.outHeight<=10000;
    }
    static Bitmap decode(byte[] bytes){
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(opts.outWidth<120||opts.outHeight<60||opts.outWidth>10000||opts.outHeight>10000)return null;
        opts.inJustDecodeBounds=false;opts.inPreferredConfig=Bitmap.Config.RGB_565;
        opts.inSampleSize=1;
        while(opts.outWidth/opts.inSampleSize>1200||opts.outHeight/opts.inSampleSize>900)opts.inSampleSize*=2;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
    }
    static void show(ImageView v,String key,Bitmap b){
        v.post(()->{if(key.equals(v.getTag())){
            v.setImageBitmap(b);
            if(!Games.prefs(v.getContext()).getBoolean("reduce",false)){
                v.setAlpha(.4f);v.animate().alpha(1).setDuration(165);
            }
        }});
    }
    static void newsPhoto(ImageView v,String id){
        load(v,id,true,null);
    }
    static void load(ImageView v,String id,boolean news,Games.Game game){
        String key=news?"n"+UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)):coverKey(game);
        v.setTag(key);Bitmap cached=memory.get(key);
        long now=System.currentTimeMillis();
        if(cached!=null){v.setImageBitmap(cached);if(now-checked.getOrDefault(key,0L)<21600000L)return;}
        Context c=v.getContext().getApplicationContext();
        (news?photos:images).execute(()->{
            if(!key.equals(v.getTag()))return;
            synchronized(locks[(key.hashCode()&0x7fffffff)%locks.length]){
                if(!news&&!Games.prefs(c).getBoolean("art",true))return;
                File f=new File(dir(c),key);
                Bitmap b=memory.get(key);
                try{if(b==null&&f.exists())b=decode(Files.readAllBytes(f.toPath()));}catch(Exception ignored){}
                if(b!=null){memory.put(key,b);show(v,key,b);}
                if(now-checked.getOrDefault(key,0L)<(b==null?30000L:600000L))return;
                checked.put(key,now);
                if(b!=null&&now-f.lastModified()<86400000L)return;
                try{
                    byte[] data=news?fetch(id,4000000):artwork(game);
                    Bitmap fresh=decode(data);if(fresh==null)return;
                    memory.put(key,fresh);show(v,key,fresh);
                    Files.write(f.toPath(),data);
                    trim(c);
                }catch(Exception ignored){}
            }
        });
    }
    static final Object[] locks={new Object(),new Object(),new Object(),new Object(),new Object(),new Object(),new Object()};
    static class Story {String title="",link="",source="",photo="",category="";long time;}
    static final String[] feeds={
        "https://www.pocketgamer.com/android/index.rss",
        "https://www.androidcentral.com/feeds/tag/gaming"
    };
    static List<Story> read(byte[] data,int index)throws Exception{
        XmlPullParser x=Xml.newPullParser();x.setInput(new ByteArrayInputStream(data),"UTF-8");
        SimpleDateFormat df=new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z",Locale.US);
        List<Story> out=new ArrayList<>();Story s=null;String tag="",desc="";
        for(int ev=x.getEventType();ev!=XmlPullParser.END_DOCUMENT;ev=x.next()){
            if(ev==XmlPullParser.START_TAG){
                tag=x.getName();
                if(tag.equals("item")){s=new Story();desc="";}
                if(s!=null&&(tag.equals("enclosure")||tag.equals("content")||tag.equals("thumbnail"))){
                    String url=x.getAttributeValue(null,"url");
                    if(url!=null&&(url.startsWith("https://cdn.mos.cms.futurecdn.net/")||
                        url.startsWith("https://media.pocketgamer.com/")))s.photo=url;
                }
            }else if(ev==XmlPullParser.TEXT&&s!=null){
                String val=x.getText().trim();
                switch(tag){
                    case "title":s.title+=val;break;
                    case "link":s.link+=val;break;
                    case "category":if(s.category.isEmpty())s.category=val;break;
                    case "description":desc+=val;break;
                    case "pubDate":try{s.time=df.parse(val).getTime();}catch(Exception ignored){}break;
                }
            }else if(ev==XmlPullParser.END_TAG){
                tag="";
                if(x.getName().equals("item")&&s!=null){
                    String title=s.title.toLowerCase(Locale.ROOT);
                    String text=title+" "+desc.toLowerCase(Locale.ROOT);
                    s.source=index==0?"Pocket Gamer":"Android Central";
                    boolean valid=index==0?s.link.startsWith("https://www.pocketgamer.com/")&&
                        (s.category.equalsIgnoreCase("News")||s.category.equalsIgnoreCase("Feature")||
                        s.category.equalsIgnoreCase("Review")||s.category.equalsIgnoreCase("Game Review")):
                        s.link.startsWith("https://www.androidcentral.com/")&&text.contains("android")&&text.contains("game");
                    if(valid&&!s.title.isEmpty()&&!s.photo.isEmpty()&&
                        !title.matches(".*(headset|android auto|gaming phone|controller|chromebook|handheld|emulator|console|steam frame|nintendo switch|gaming pc|smartwatch|gaming laptop).*"))out.add(s);
                    s=null;
                }
            }
        }
        return out;
    }
    static List<Story> news(Context c,boolean force){
        List<Story> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(int i=0;i<feeds.length;i++){
            File f=new File(dir(c),"photo-rss-v2-"+i);List<Story> part=null;
            if(force||System.currentTimeMillis()-f.lastModified()>1800000)try{
                byte[] data=fetch(feeds[i],3000000);part=read(data,i);
                if(!part.isEmpty())Files.write(f.toPath(),data);
            }catch(Exception ignored){}
            if(part==null||part.isEmpty())try{part=read(Files.readAllBytes(f.toPath()),i);}catch(Exception ignored){}
            if(part!=null)for(Story s:part)if(seen.add(s.title))out.add(s);
        }
        out.sort(Comparator.comparingLong((Story s)->s.time).reversed());
        return out;
    }
}
