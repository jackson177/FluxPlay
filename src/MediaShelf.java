package dev.fluxwave.play;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import static dev.fluxwave.play.Main.*;
import static dev.fluxwave.play.R.drawable.*;

final class MediaShelf {
    static final int PICK=190;
    static void remember(Context c,String game,Uri url){
        SharedPreferences p=Games.prefs(c);
        String key="media."+game;
        ArrayList<String> list=new ArrayList<>(Arrays.asList(p.getString(key,"").split("\n")));
        list.remove("");list.remove(url.toString());list.add(0,url.toString());
        p.edit().putString(key,String.join("\n",list)).apply();
    }
    static void pick(Main h,String id){
        h.mediaGame=id;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{h.startActivityForResult(i,PICK);}catch(Exception e){h.toast("No media picker available");}
    }
    static void result(Main h,Intent grant){
        if(h.mediaGame==null||grant==null)return;
        ClipData clip=grant.getClipData();
        int count=clip==null?1:clip.getItemCount();
        for(int i=0;i<count;i++){
            Uri uri=clip==null?grant.getData():clip.getItemAt(i).getUri();
            if(uri==null||!"content".equals(uri.getScheme()))continue;
            try{
                h.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                remember(h,h.mediaGame,uri);
            }catch(Exception e){h.toast("Unable to keep access to this item");}
        }
        show(h,h.mediaGame);
    }
    static void show(Main h,String id){
        LinearLayout box=h.sheet("Screenshots & clips");
        h.add(box,h.pill("Add screenshots or videos",true,()->pick(h,id)),F,48,12);
        h.add(box,h.label("New Flux Play recordings appear here automatically. Use the picker for other photos and clips.",14,h.sub,450),F,W,10);
        String key="media."+id;
        ArrayList<String> items=new ArrayList<>(Arrays.asList(h.p.getString(key,"").split("\n")));
        items.remove("");
        for(String item:items){
            Uri uri=Uri.parse(item);
            FrameLayout frame=h.add(box,h.style(new FrameLayout(h),h.surface,22,null),F,160,12);
            frame.setClipToOutline(true);
            TextView label=h.put(frame,h.center(h.label("Loading…",14,h.sub,530)),F,F,Gravity.CENTER,0,0);
            ImageView image=h.put(frame,new ImageView(h),F,F,Gravity.CENTER,0,0);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.put(frame,h.tool(s_close,"Remove from gallery",h.surface,h.tint,()->{
                items.remove(item);h.p.edit().putString(key,String.join("\n",items)).apply();show(h,id);
            }),44,44,Gravity.RIGHT|Gravity.TOP,8,8);
            Online.photos.execute(()->{
                try{
                    String type=h.getContentResolver().getType(uri);
                    Bitmap thumb=h.getContentResolver().loadThumbnail(uri,new android.util.Size(540,320),null);
                    h.runOnUiThread(()->{
                        if(!frame.isAttachedToWindow())return;
                        image.setImageBitmap(thumb);label.setText("");
                        if(type!=null&&type.startsWith("video"))h.put(frame,h.style(h.icon(play,h.on),h.tint,24,null),48,48,Gravity.CENTER,0,0);
                        frame.setOnClickListener(v->h.open(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)));
                    });
                }catch(Exception e){h.runOnUiThread(()->label.setText("Media unavailable"));}
            });
        }
    }
}