package dev.fluxwave.play;

import android.content.ComponentName;
import android.graphics.*;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w392dp-h860dp-night-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlayTest {
    Main main;
    @Before public void setup(){
        Games.prefs(RuntimeEnvironment.getApplication()).edit().clear()
            .putBoolean("art",false).putBoolean("home_news",false).putBoolean("reduce",true).commit();
        main=Robolectric.buildActivity(Main.class).setup().get();
        main.seq++;
        main.loaded=true;
        main.data=new Games();
        main.data.usage=true;
        String[] names={"Orbit Rally","Peak Run","Neon Coast","Solar Drift","Arcade Club","Dusk Valley"};
        for(int i=0;i<names.length;i++){
            Games.Game g=new Games.Game();
            g.id="sample.game"+i;g.name=g.original=names[i];g.detected=true;
            g.component=new ComponentName(g.id,"Sample");
            g.last=System.currentTimeMillis()-3600000L*(i+1);
            g.installed=g.last-864000000L;
            for(int d=23;d<30;d++)g.days[d]=60000L*((d*7+i*4)%19);
            main.data.apps.add(g);main.data.map.put(g.id,g);
            Bitmap art=Bitmap.createBitmap(600,420,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(art);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0,0,0,420,Color.HSVToColor(new float[]{250+i*52, .76f,.76f}),
                Color.HSVToColor(new float[]{330+i*52,.65f,1f}),Shader.TileMode.CLAMP));
            c.drawPaint(p);p.setShader(null);p.setColor(0xffffcd85);
            c.drawCircle(345,172,108,p);
            p.setColor(0xff372864);
            for(int n=0;n<12;n++)c.drawRect(0,185+n*11,600,186+n*12,p);
            p.setColor(0xff21194b);c.drawRect(0,268,600,420,p);
            p.setColor(0xffa479ff);p.setStrokeWidth(2);
            for(int x=-900;x<=1500;x+=120)c.drawLine(330,268,x,420,p);
            for(int j=0;j<11;j++)c.drawLine(0,269+j*j*1.6f,600,269+j*j*1.6f,p);
            Online.memory.put("banner:"+g.id,art);
            Games.icons.put(g.id,Bitmap.createBitmap(art,100,0,420,420));
        }
        main.collect();main.render(false);layout();
    }
    void layout(){
        main.root.measure(View.MeasureSpec.makeMeasureSpec(784,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1720,View.MeasureSpec.EXACTLY));
        main.root.layout(0,0,784,1720);
    }
    void frame(String key){
        Bitmap b=Bitmap.createBitmap(784,1720,Bitmap.Config.ARGB_8888);
        main.root.draw(new Canvas(b));
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        Bitmap.createScaledBitmap(b,392,860,true).compress(Bitmap.CompressFormat.JPEG,93,bytes);
        String data=android.util.Base64.encodeToString(bytes.toByteArray(),2);
        for(int i=0;i<data.length();i+=2800)System.out.println("screen-"+key+" "+data.substring(i,Math.min(i+2800,data.length())));
    }
    @Test public void navigation(){
        assertEquals(0,((PlayDock)main.dock).lit);
        assertEquals(-1,PlayDock.litAt(.5f));
        assertEquals(1,PlayDock.litAt(.92f));
        frame("home");
        for(int i=1;i<=3;i++){
            main.dock.getChildAt(i).performClick();layout();
            assertEquals(i,main.tab);
            assertEquals(i,((PlayDock)main.dock).lit);
            if(i<3)frame(i==1?"library":"stats");
        }
    }
    @Test public void discover(){
        int width=main.fab.getWidth();
        assertTrue(width>main.dp(56));
        main.collapseDiscover(true);layout();
        assertEquals(main.dp(56),main.fab.getWidth());
        main.collapseDiscover(false);layout();
        assertEquals(width,main.fab.getWidth());
    }
    @Test public void carousel(){
        CoverDeck deck=(CoverDeck)main.page.getChildAt(1);
        assertTrue(deck.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,null));
        assertEquals("sample.game1",main.featured);
        assertTrue(deck.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,null));
        assertEquals("sample.game0",main.featured);
    }
    @Test public void empty(){
        main.data=new Games();main.collect();main.render(true);layout();
        assertTrue(main.games.isEmpty());
        assertNotNull(main.fab);
    }
}
