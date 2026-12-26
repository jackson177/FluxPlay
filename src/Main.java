package dev.fluxwave.play;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.text.format.DateUtils;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import static android.view.Gravity.*;
import static dev.fluxwave.play.R.drawable.*;
import static dev.fluxwave.play.Games.*;
import static android.view.ViewGroup.LayoutParams.*;

public class Main extends Activity {
    static final int F=MATCH_PARENT,W=WRAP_CONTENT;
    int bg,surface,card,ink,sub,tint,on,soft,green,bar;
    FluxColors colors;
    int tab,range=1,pane,filter,sort,seq,pad,top,bottom,side;
    boolean extraNews,newsMode,extraLibrary,loaded,newsBusy,light;
    String search="",featured="",awaitingGame="";
    static final int SHARE=87,PHOTO=88;
    String photoKey,profileDraft,mediaGame;
    ComponentName captureGame;
    String captureName;
    int captureMode;
    Intent approved;
    long launchAttempt;
    boolean resumed;
    HomeArt selectedArt;
    android.animation.ValueAnimator wash;
    int washTone;
    boolean motion(){return !enabled("reduce")&&android.animation.ValueAnimator.areAnimatorsEnabled();}
    FrameLayout root;
    ScrollView scroll;
    LinearLayout page,dock,rows;
    SharedPreferences p;
    Games data=new Games();
    List<Game> games=new ArrayList<>();
    List<Online.Story> articles;
    Dialog dialog;
    Runnable reopen;
    ExecutorService worker=Executors.newSingleThreadExecutor();
    ExecutorService feedWorker=Executors.newSingleThreadExecutor();
    boolean wide(){return getResources().getConfiguration().screenWidthDp>=600;}
    int ms(int n){return Math.round(n*new float[]{.7f,1,1.35f}[p.getInt("speed",1)]);}
    int spacing(int n){return n+4*(p.getInt("density",1)-1);}
    int radius(int n){return n>=17&&n<=29?Math.min(n,new int[]{29,17,10}[p.getInt("corners",0)]):n;}
    int dp(int n){return n<=0?n:Math.round(n*getResources().getDisplayMetrics().density);}
    boolean enabled(String name){return p.getBoolean(name,false);}
    void set(String key,boolean value){p.edit().putBoolean(key,value).apply();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void palette(){
        pad=spacing(18);colors=new FluxColors(this,p);
        light=colors.light;bg=colors.background;surface=colors.surface;card=colors.raised;
        ink=colors.text;sub=colors.muted;tint=colors.accent;on=colors.onAccent;
        soft=colors.secondary;green=colors.highlight;bar=colors.nav;
        root.setBackgroundColor(bg);
        getWindow().setNavigationBarDividerColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if(light)flags|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    public void onCreate(Bundle b){
        super.onCreate(b);p=prefs(this);
        if(!Session.running)Session.restore(this);
        if(b!=null){
            mediaGame=b.getString("mediaGame");photoKey=b.getString("photoKey");profileDraft=b.getString("draft");
            captureGame=b.getParcelable("captureGame");captureMode=b.getInt("captureMode");captureName=b.getString("captureName");
            awaitingGame=b.getString("awaitingGame","");featured=b.getString("cover","");tab=b.getInt("tab");extraLibrary=b.getBoolean("extra");extraNews=b.getBoolean("extraNews");range=b.getInt("range",1);}
        pad=18;sort=p.getInt("sort",0);root=new FrameLayout(this);
        getWindow().setStatusBarColor(0);getWindow().setNavigationBarColor(0);
        getWindow().setNavigationBarContrastEnforced(false);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        palette();setContentView(root);
        root.setOnApplyWindowInsetsListener((v,i)->{
            int t=i.getSystemWindowInsetTop(),bott=i.getSystemWindowInsetBottom(),s=Math.max(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetRight());
            if(Build.VERSION.SDK_INT>=30){
                Insets ins=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                t=ins.top;bott=ins.bottom;s=Math.max(ins.left,ins.right);
                if(scroll!=null)scroll.setPadding(0,0,0,Math.max(0,i.getInsets(WindowInsets.Type.ime()).bottom-bott));
            }
            if(t!=top||bott!=bottom||s!=side){top=t;bottom=bott;side=s;insets();}
            return i;
        });
        render(false);
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);
        b.putString("mediaGame",mediaGame);b.putString("photoKey",photoKey);b.putString("draft",profileDraft);
        b.putParcelable("captureGame",captureGame);b.putInt("captureMode",captureMode);b.putString("captureName",captureName);
        b.putString("cover",featured);b.putString("awaitingGame",awaitingGame);b.putInt("tab",tab);b.putBoolean("extra",extraLibrary);b.putBoolean("extraNews",extraNews);b.putInt("range",range);}
    boolean isStoppedForGame; protected void onStop(){super.onStop();isStoppedForGame=true;} protected void onResume(){isStoppedForGame=false;
        super.onResume();resumed=true;
        palette();
        if(approved!=null){
            Intent grant=approved;approved=null;
            startApprovedGame(grant);
            return;
        }
        if(Session.running)stopService(new Intent(this,Session.class));
        else Session.restore(this);
        scan();
        if(reopen!=null){Runnable r=reopen;reopen=null;r.run();}
    }
    @Override protected void onPause(){resumed=false;super.onPause();}
    protected void onDestroy(){
        selectedArt=null;
        if(wash!=null)wash.cancel();
        seq++;worker.shutdownNow();feedWorker.shutdownNow();dismiss();super.onDestroy();
    }
    void scan(){
        int token=++seq;Context c=getApplicationContext();
        worker.execute(()->{
            Games result;
            try{result=Games.scan(c);}catch(Exception e){runOnUiThread(()->toast("Couldn’t read installed apps"));return;}
            runOnUiThread(()->{
                if(token!=seq||isDestroyed())return;
                data=result;loaded=true;collect();
                if(!awaitingGame.isEmpty()&&hasWindowFocus()){
                    resumeLaunch();return;
                }
                if(tab==1&&isLibrary()&&rows!=null&&getCurrentFocus() instanceof EditText&&rows.isAttachedToWindow())fillLibrary();
                else render(true);
            });
        });
    }
    void collect(){
        games=new ArrayList<>();
        for(Game g:data.apps)if(g.added(p))games.add(g);
        games.sort(Comparator.comparingLong((Game g)->g.last).reversed().thenComparing(Comparator.comparingLong((Game g)->g.installed).reversed()));
    }
    void go(int i){
        manualDrag=false;collection="";
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        extraLibrary=false;extraNews=false;tab=i;search="";filter=0;render(false);
    }
    void library(){manualDrag=false;collection="";extraNews=false;extraLibrary=enabled("newsTab");tab=1;search="";filter=0;render(false);}
    boolean isLibrary(){return !extraNews&&(extraLibrary||!enabled("newsTab"));}
    @Override public void onBackPressed(){
        if(extraLibrary||extraNews){go(1);}
        else if(tab!=0)go(0);else super.onBackPressed();
    }
    GradientDrawable shape(int col,int rad){
        GradientDrawable d=new GradientDrawable();d.setColor(col);d.setCornerRadius(dp(radius(rad)));return d;
    }
    <T extends View> T style(T v,int col,int r,Runnable action){
        if(action==null)v.setBackground(shape(col,r));
        else {
            v.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x20000000:0x30ffffff),shape(col,r),shape(Color.WHITE,r)));
            v.setOnClickListener(w->action.run());
        }
        return v;
    }
    void enter(View v){
        if(enabled("reduce")||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        v.setAlpha(.38f);v.setTranslationY(dp(7));v.animate().alpha(1).translationY(0).setDuration(ms(175)).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    LinearLayout box(boolean row){
        LinearLayout v=new LinearLayout(this);v.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);v.setGravity(row?CENTER_VERTICAL:START);return v;
    }
    LinearLayout h(){return box(true);}
    LinearLayout col(){return box(false);}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    <T extends View> T add(LinearLayout parent,T v,int w,int height,int gap){
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(dp(w),dp(height),w==0?1:0);
        if(parent.getOrientation()==LinearLayout.HORIZONTAL)l.setMarginStart(dp(gap));else l.topMargin=dp(gap);
        parent.addView(v,l);return v;
    }
    <T extends View> T put(FrameLayout f,T v,int w,int h,int gravity,int x,int y){
        FrameLayout.LayoutParams l=new FrameLayout.LayoutParams(dp(w),dp(h),gravity);
        if((gravity&HORIZONTAL_GRAVITY_MASK)==RIGHT)l.rightMargin=dp(x);else l.leftMargin=dp(x);
        if((gravity&VERTICAL_GRAVITY_MASK)==BOTTOM)l.bottomMargin=dp(y);else l.topMargin=dp(y);
        f.addView(v,l);return v;
    }
    TextView label(String s,float sz,int color,int weight){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(sz);
        int type=p.getInt("font",0);
        v.setTypeface(Typeface.create(type==1?Typeface.create("sans-serif-rounded",Typeface.NORMAL):Typeface.DEFAULT,type==2?Typeface.BOLD:weight,false));v.setIncludeFontPadding(false);
        if(sz>=20)v.setLetterSpacing(-.032f);
        return v;
    }
    TextView single(TextView t){t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;}
    TextView center(TextView t){t.setGravity(CENTER);return t;}
    ImageView icon(int res,int color){
        ImageView v=new ImageView(this);v.setImageResource(res);if(color!=0)v.setColorFilter(color);v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);return v;
    }
    ImageView tool(int res,String desc,int fill,int color,Runnable action){
        ImageView v=icon(res,color);v.setContentDescription(desc);pad(v,11,11);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return style(v,fill,25,action);
    }
    ImageView gameIcon(Game g){
        ImageView v=new ImageView(this);if(!PersonalArt.show(v,"icon:"+g.id))v.setImageBitmap(Games.icon(this,g));v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable circle=new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);circle.setColor(light?0x13000000:0x19ffffff);
        v.setBackground(circle);v.setClipToOutline(true);return v;
    }
    TextView pill(String text,boolean primary,Runnable action){
        TextView v=center(label(text,14,primary?on:tint,630));v.setMaxLines(1);pad(v,14,0);v.setMinHeight(dp(46));return style(v,primary?tint:soft,25,action);
    }
    ImageView playButton(Game g,int size){
        ImageView v=tool(play,"Play "+g.name,tint,on,()->launch(g));pad(v,size/4,size/4);return style(v,tint,size/3,()->launch(g));
    }
    void detailsOnHold(View v,Game g){v.setOnLongClickListener(w->{quickMenu(g);return true;});}
    LinearLayout header(String title){
        LinearLayout head=add(page,h(),F,74,0);
        if(title==null){
            boolean themedIcon=p.getBoolean("themedHeaderIcon",false);
            ImageView logoView=icon(themedIcon?ic_header_themed:ic_header_unthemed,themedIcon?tint:0);
            logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);add(head,logoView,38,38,0);
            logoView.setContentDescription("Toggle themed logo");
            logoView.setOnClickListener(v->{set("themedHeaderIcon",!themedIcon);render(true);});
            TextView titleView=add(head,single(label("flux play",31,ink,820)),0,46,9);
            titleView.setGravity(CENTER_VERTICAL);
            titleView.setAutoSizeTextTypeUniformWithConfiguration(17,31,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }else add(head,single(label(title,30,ink,680)),0,W,0);
        return head;
    }
    void section(String title,String link,Runnable action){
        LinearLayout line=add(page,h(),F,46,11);
        add(line,single(label(title,20,ink,650)),0,W,0);
        if(link!=null){
            add(line,label(link,14,tint,560),W,W,5);add(line,icon(s_chevron_right,tint),20,20,2);style(line,0,20,action);
        }
    }
    LinearLayout segment(LinearLayout parent,String[] names,int[] symbols,int selected,java.util.function.IntConsumer onClick){
        LinearLayout seg=add(parent,style(h(),surface,27,null),F,54,10);pad(seg,4,4);
        for(int i=0;i<names.length;i++){
            final int index=i;boolean active=i==selected;
            LinearLayout option=add(seg,h(),0,F,i==0?0:4);
            boolean rtl=parent.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
            int left=(rtl?i==names.length-1:i==0)?24:8;
            int right=(rtl?i==0:i==names.length-1)?24:8;
            group(option,active?tint:card,left,right,right,left,()->onClick.accept(index));
            option.setGravity(CENTER);option.setSelected(active);
            if(symbols!=null)add(option,icon(symbols[i],active?on:sub),20,20,0);
            TextView text=add(option,single(label(names[i],14,active?on:sub,620)),W,W,symbols==null?0:7);
            text.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        return seg;
    }
    LinearLayout pair(String name,String desc){
        LinearLayout a=col();add(a,label(name,16,ink,580),F,W,0);
        if(desc!=null&&!desc.isEmpty())add(a,label(desc,13,sub,420),F,W,4);return a;
    }
    LinearLayout item(LinearLayout parent,int res,String name,String desc,Runnable click){
        LinearLayout line=add(parent,style(h(),surface,20,click),F,W,6);pad(line,14,spacing(14));line.setMinimumHeight(dp(62));
        add(line,icon(res,tint),25,25,0);add(line,pair(name,desc),0,W,13);
        if(click!=null)add(line,icon(s_chevron_right,sub),21,21,6);
        return line;
    }
    void toggle(LinearLayout parent,int res,String title,String desc,String key,boolean def,Runnable changed){
        LinearLayout line=item(parent,res,title,desc,null);
        Expressive.Toggle sw=add(line,new Expressive.Toggle(this,p.getBoolean(key,def)),52,32,10);
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        line.setContentDescription(title+(desc==null?"":". "+desc));
        line.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setClassName("android.widget.Switch");info.setCheckable(true);info.setChecked(p.getBoolean(key,def));
            }
        });
        style(line,surface,20,()->{
            boolean checked=!p.getBoolean(key,def);set(key,checked);sw.change(checked);
            line.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if(changed!=null)changed.run();
        });
    }
    void render(boolean keep){
        int y=keep&&scroll!=null?scroll.getScrollY():0;
        if(wash!=null)wash.cancel();
        selectedArt=null;washTone=bg;root.setBackgroundColor(bg);
        float origin=dock instanceof PlayDock d?d.position:tab;
        int direction=Integer.compare(tab,previousTab);
        root.removeAllViews();rows=null;input=null;previews=null;newsMode=enabled("newsTab");
        scroll=put(root,new ScrollView(this),F,F,TOP,0,0);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);
        page=col();scroll.addView(page,new ScrollView.LayoutParams(F,W));
        if(tab==0)home();else if(tab==1){if(isLibrary())libraryPage();else newsPage();}else if(tab==2)stats();else you();
        navigation(origin);
        floatingControls();
        insets();
        ScrollView sv=scroll;
        if(y>0)sv.post(()->sv.scrollTo(0,y));if(!keep&&motion()){
            if(previousTab==0&&direction==0)enter(page);
            else {
                page.setTranslationX(direction*dp(24));page.setAlpha(.25f);
                page.animate().translationX(0).alpha(1).setDuration(ms(275)).setInterpolator(Expressive.SETTLE).start();
            }
        }
    }
    View indicator(FrameLayout tile,int mode,boolean selected){
        View mark=put(tile,style(new View(this),mode==2?tint:colors.indicator,26,null),
            mode==1?32:mode==2?24:F,mode==2?3:32,mode==2?BOTTOM|CENTER_HORIZONTAL:CENTER,0,0);
        mark.setAlpha(selected&&mode!=3?1:0);return mark;
    }
    void indicatorOptions(){
        LinearLayout panel=sheet("Navigation indicator");
        String[] names={"Pill","Circle","Underline","None"};
        for(int i=0;i<4;i++){
            int choice=i;boolean selected=p.getInt("indicator",0)==i;
            LinearLayout row=add(panel,style(h(),selected?soft:surface,22,()->{
                p.edit().putInt("indicator",choice).apply();dismiss();render(true);appearance();
            }),F,66,7);pad(row,12,0);row.setSelected(selected);
            FrameLayout sample=add(row,new FrameLayout(this),56,38,0);
            indicator(sample,i,true);
            ImageView v=put(sample,icon(s_filled_home,i<2?colors.navIcon:tint),27,27,CENTER,0,0);
            v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            add(row,label(names[i],16,ink,600),0,W,16);
            if(selected)add(row,icon(s_check,tint),24,24,5);
        }
    }
    void navigation(float origin){
        boolean floating=p.getBoolean("floating",false),labels=p.getBoolean("labels",true);
        String[] names={"Home",newsMode?"News":"Library","Playtime","You"};
        int[] normal={s_home,newsMode?news:s_grid_view,R.drawable.stats,flux_menu};
        int[] active={s_filled_home,newsMode?news_filled:s_filled_grid_view,stats_filled,flux_menu_filled};
        PlayDock strip=new PlayDock(this,normal,active,origin);
        dock=wide()?put(root,strip,88,F,LEFT,0,0):put(root,strip,F,W,BOTTOM,0,0);
        if(wide())dock.setGravity(CENTER);
        previousTab=tab;
        dock.setBaselineAligned(false);
        style(dock,bar,floating?30:0,null);
        dock.setElevation(dp(floating?5:0));dock.setClipToOutline(floating);
        for(int i=0;i<names.length;i++){
            final int j=i;boolean selected=tab==i;
            LinearLayout slot=add(dock,col(),wide()?F:0,labels?60:48,wide()?5:0);
            slot.setBaselineAligned(false);
            slot.setGravity(labels?TOP|CENTER_HORIZONTAL:CENTER);
            slot.setPadding(0,labels?dp(2):0,0,0);
            slot.setSelected(selected);slot.setContentDescription(names[i]);
            slot.setOnClickListener(v->{if(p.getBoolean("haptics",true))v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);go(j);});
            FrameLayout tile=add(slot,new FrameLayout(this),56,38,0);
            ImageView symbol=strip.icons[i]=put(tile,icon(normal[i],sub),26,26,CENTER,0,0);
            symbol.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if(labels){
                TextView caption=add(slot,label(names[i],12,ink,500),F,20,0);
                caption.setSingleLine();caption.setIncludeFontPadding(false);
                caption.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
                caption.setGravity(CENTER_HORIZONTAL|TOP);caption.setPadding(0,dp(3),0,0);
                caption.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
        }
        strip.settle();
    }
    void insets(){
        if(dock==null)return;
        boolean f=p.getBoolean("floating",false);
        int width=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
        int railSpace=wide()?dp(88):0;
        if(fab!=null){
            FrameLayout.LayoutParams param=(FrameLayout.LayoutParams)fab.getLayoutParams();
            param.rightMargin=side+dp(18);
            param.bottomMargin=bottom+dp(wide()?16:(p.getBoolean("labels",true)?88:76));
            fab.setLayoutParams(param);
        }
        if(wide()){
            FrameLayout.LayoutParams dl=(FrameLayout.LayoutParams)dock.getLayoutParams();
            dl.setMargins(side,top+dp(f?10:0),0,bottom+dp(f?10:0));dock.setLayoutParams(dl);dock.setPadding(dp(4),0,dp(4),0);
            int gap=side+Math.max(0,(width-2*side-railSpace-dp(730))/2);
            page.setPadding(gap+railSpace+dp(pad),dp(2),gap+dp(pad),dp(fab!=null?94:22)+bottom);
            FrameLayout.LayoutParams sl=(FrameLayout.LayoutParams)scroll.getLayoutParams();sl.topMargin=top;scroll.setLayoutParams(sl);return;
        }
        int inset=side+Math.max(0,(width-2*side-dp(680))/2);
        FrameLayout.LayoutParams l=(FrameLayout.LayoutParams)dock.getLayoutParams();
        int edge=f?Math.min(dp(16),Math.max(0,(width-2*inset-dp(258))/2)):0;
        int x=f?inset+edge:0;
        l.setMargins(x,0,x,f?bottom+dp(6):0);dock.setLayoutParams(l);
        int inside=dp(5)+(f?0:inset);
        dock.setPadding(inside,dp(f?4:9),inside,f?dp(4):dp(3)+bottom);
        int tileWidth=Math.min(dp(56),Math.max(dp(36),(width-2*x-2*inside)/4-dp(3)));
        for(int i=0;i<dock.getChildCount();i++){
            LinearLayout slot=(LinearLayout)dock.getChildAt(i);View tile=slot.getChildAt(0);
            ViewGroup.LayoutParams params=tile.getLayoutParams();
            if(params.width!=tileWidth){params.width=tileWidth;tile.setLayoutParams(params);}
        }
        int clearance=(p.getBoolean("labels",true)?60:48)+(f?14:12)+18;
        page.setPadding(inset+dp(pad),dp(2),inset+dp(pad),dp(clearance+(fab==null?0:70))+bottom);
        FrameLayout.LayoutParams sl=(FrameLayout.LayoutParams)scroll.getLayoutParams();sl.topMargin=top;scroll.setLayoutParams(sl);
    }

    String ago(long t){return t<=0?"New":DateUtils.getRelativeTimeSpanString(t,System.currentTimeMillis(),60000,DateUtils.FORMAT_ABBREV_RELATIVE).toString();}
    FrameLayout cover(Game g,boolean big){
        FrameLayout f=new FrameLayout(this);f.setClipToOutline(true);
        int hue=Math.floorMod(g.id.hashCode(),360);
        GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{
            Color.HSVToColor(new float[]{hue,.43f,.74f}),Color.HSVToColor(new float[]{(hue+48)%360,.65f,.30f})});
        grad.setCornerRadius(dp(big?29:22));f.setBackground(grad);
        ImageView hero=put(f,big&&(enabled("immersive")||enabled("liveArt")||p.getInt("colorMode",0)==2)?new HomeArt(this):new ImageView(this),F,F,CENTER,0,0);hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Online.cover(hero,g);
        
        View shade=put(f,new View(this),F,F,CENTER,0,0);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x18000000,0x05000000,0xe6080c16}));
        LinearLayout line=put(f,h(),F,W,LEFT|BOTTOM,0,big?17:11);pad(line,big?17:12,0);
        LinearLayout meta=add(line,col(),0,W,0);
        TextView name=add(meta,label(g.name,big?25:18,Color.WHITE,710),F,W,0);
        name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setShadowLayer(5,0,2,0x99000000);
        if(big ){
            add(meta,single(label((g.last>0?ago(g.last):"Ready to play")+(data.usage?"  ·  "+duration(g.sum(1))+" this week":""),13,0xffe3e7ed,500)),F,W,5);
            LinearLayout badge=put(f,style(h(),0x990c121b,21,null),W,34,TOP|LEFT,14,14);pad(badge,12,0);
            add(badge,icon(g.last>0?s_history:s_sports_esports,Color.WHITE),18,18,0);
            add(badge,label(g.last>0?(getResources().getConfiguration().screenWidthDp<405?"Resume":"Continue playing"):"In your library",13,Color.WHITE,620),W,W,6);
            put(f,tool(s_more_horiz,"Game details",0x990c121b,Color.WHITE,()->details(g,f)),44,44,TOP|RIGHT,13,10);
        }
        int size=big?58:46;
        ImageView start=add(line,playButton(g,size),size,size,7);
        start.setBackground(new Bloom(tint,big?10:8));start.setTag("launch");press(start);
        if(big&&games.size()==1)Bloom.pop(this,start);
        f.setOnClickListener(v->details(g,f));detailsOnHold(f,g);return f;
    }
    void dayPanel(){
        LinearLayout duo=add(page,h(),F,W,14);
        duo.setBaselineAligned(false);
        long today=0;Game topGame=null;
        for(Game g:games){
            today+=g.sum(0);
            if(g.sum(1)>0&&(topGame==null||g.sum(1)>topGame.sum(1)))topGame=g;
        }
        int minutes=p.getInt("goal",60);
        LinearLayout focus=add(duo,col(),0,F,0);
        group(focus,soft,32,10,24,10,data.usage?this::goal:this::usage);
        pad(focus,15,8+7*p.getInt("scale.Today",1));
        LinearLayout heading=add(focus,h(),F,W,0);
        add(heading,single(label("Today",15,ink,590)),0,W,0);
        FrameLayout dial=add(heading,new FrameLayout(this),40,40,2);
        put(dial,new Expressive.Meter(this,tint,light?0x21002452:0x29ffffff,today/(minutes*60000f)),F,F,CENTER,0,0);
        put(dial,icon(s_schedule,tint),20,20,CENTER,0,0);
        add(focus,single(label(data.usage?duration(today):"Playtime",data.usage?26:20,ink,710)),F,W,7);
        add(focus,label(data.usage?"Goal  ·  "+duration(minutes*60000L):"Connect access",13,ink,480),F,W,5);
        LinearLayout lucky=add(duo,col(),0,F,5);
        group(lucky,colors.highlightBox,10,32,10,24,games.isEmpty()?this::picker:()->pick(null));
        pad(lucky,15,8+7*p.getInt("scale.Today",1));
        LinearLayout mini=add(lucky,h(),F,W,0);
        add(mini,single(label("Quick play",15,ink,590)),0,W,0);
        add(mini,emblem(s_shuffle,green,8),38,38,2);
        add(lucky,label(games.isEmpty()?"Add games":"Pick for me",20,ink,680),F,W,10);
        add(lucky,label(games.size()==1?"1 game":games.size()+" games",13,ink,470),F,W,5);
        if(data.usage&&topGame!=null){
            Game leader=topGame;
            LinearLayout highlight=add(page,style(h(),surface,10,()->details(leader)),F,W,7);
            highlight.setClipToOutline(true);
            highlight.setBackground(Expressive.corners(this,surface,10,10,24,24));
            pad(highlight,13,12);add(highlight,gameIcon(leader),44,44,0);
            LinearLayout txt=add(highlight,col(),0,W,12);
            add(txt,single(label("Most played  ·  7 days",12,sub,520)),F,W,0);
            add(txt,single(label(leader.name,16,ink,630)),F,W,4);
            add(highlight,label(duration(leader.sum(1)),16,green,660),W,W,6);
        }
    }
    void goal(){
        LinearLayout panel=sheet("Daily playtime goal");
        add(panel,label("Track your time across all games. The goal resets at midnight and won’t interrupt a session.",14,sub,440),F,W,10);
        for(int m:new int[]{15,30,45,60,90,120,180}){
            boolean chosen=m==p.getInt("goal",60);
            item(panel,chosen?s_check:s_schedule,duration(m*60000L),null,()->{
                p.edit().putInt("goal",m).apply();dismiss();render(true);
            });
        }
    }
    void pick(Game previous){
        if(games.isEmpty()){picker();return;}
        List<Game> options=new ArrayList<>(games);
        if(options.size()>1)options.remove(previous);
        Game choice=options.get(ThreadLocalRandom.current().nextInt(options.size()));
        LinearLayout panel=sheet("Pick for me");
        add(panel,cover(choice,false),F,176,15);
        LinearLayout actions=add(panel,h(),F,52,14);
        if(games.size()>1)add(actions,pill("Shuffle",false,()->pick(choice)),0,F,0);
        add(actions,pill("Play",true,()->launch(choice)),0,F,8);
    }
    ImageView emblem(int glyph,int color,int petals){
        ImageView v=icon(glyph,bg);
        v.setBackground(new Bloom(color,petals));pad(v,8,8);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bloom.pop(this,v);
        return v;
    }
    void quickTools(){
        section("Game tools",null,null);
        LinearLayout tools=add(page,h(),F,W,3);
        tools.setBaselineAligned(false);
        BatteryManager battery=getSystemService(BatteryManager.class);
        int percent=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        LinearLayout power=add(tools,col(),0,F,0);
        group(power,surface,24,7,7,24,this::performance);pad(power,15,8+7*p.getInt("scale.Tools",1));
        add(power,emblem(s_pulse,green,7),42,42,0);
        add(power,label("Performance",15,ink,620),F,W,10);
        add(power,label(percent>=0&&percent<=100?percent+"% battery":"Device status",13,sub,460),F,W,4);
        LinearLayout modeCard=add(tools,col(),0,F,5);
        group(modeCard,surface,7,24,24,7,this::mode);pad(modeCard,15,8+7*p.getInt("scale.Tools",1));
        add(modeCard,emblem(s_shield,tint,10),42,42,0);
        add(modeCard,label("Game mode",15,ink,620),F,W,10);
        add(modeCard,label((Session.wanted(p)||(Settings.canDrawOverlays(this)&&p.getBoolean("bubble",true)))?"Configured":"Set up",13,sub,460),F,W,4);
    }
    void group(View v,int fill,int tl,int tr,int br,int bl,Runnable run){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x19000000:0x27ffffff),
            Expressive.corners(this,fill,tl,tr,br,bl),Expressive.corners(this,Color.WHITE,tl,tr,br,bl)));
        v.setOnClickListener(t->run.run());press(v);
    }
    void homeMenu(){
        LinearLayout menu=sheet("Menu");
        item(menu,s_grid_view,"Library","All games",()->{dismiss();library();});
        item(menu,s_search,"Search","Find a game",()->{dismiss();library();focusSearch();});
        item(menu,s_sports_esports,"Game mode","Tools and overlay",()->{dismiss();mode();});
        item(menu,s_palette,"Appearance","Colors and motion",()->{dismiss();appearance();});
        item(menu,s_home,"Customize Home","Sections and featured games",()->{dismiss();homeSettings();});
    }
    void home(){
        LinearLayout head=header(null);
        if(getResources().getConfiguration().screenWidthDp>=360)
            add(head,tool(s_search,"Search library",0,sub,()->{library();focusSearch();}),43,43,0);
        add(head,tool(flux_menu,"Menu",card,ink,this::homeMenu),43,43,4);
        FrameLayout profile=add(head,style(new FrameLayout(this),tint,50,()->go(3)),44,44,10);
        profile.setContentDescription("Your profile");
        put(profile,style(new View(this),bg,50,null),40,40,CENTER,0,0);
        ImageView face=put(profile,avatar(),36,36,CENTER,0,0);
        if(face.getPaddingLeft()>0)pad(face,7,7);
        if(!loaded){loading(page,200);return;}
        if(games.isEmpty()){
            LinearLayout empty=add(page,style(col(),soft,28,null),F,W,0);pad(empty,22,22);
            add(empty,emblem(s_sports_esports,tint,9),62,62,0);
            add(empty,label("Your games, together",25,ink,690),F,W,10);
            add(empty,label("No games found. Add an installed app or check your detection settings.",15,sub,450),F,W,8);
            add(empty,pill("Add games",true,this::picker),W,48,18);
        }
        boolean compact=enabled("compactHome");
        for(String key:ordered("homeOrder",HOME)){
            if(compact?!Arrays.asList("Featured","Shortcuts","Tools").contains(key):!p.getBoolean(visibleKey(key),true))continue;
            int size=p.getInt("scale."+key,1)-1;
            int first=page.getChildCount();
            switch(key){
                case "Featured":
                    if(games.isEmpty())break;
                    List<Game> heroes=new ArrayList<>();
                    for(Game g:games)if(enabled("star."+g.id))heroes.add(g);
                    if(heroes.isEmpty())heroes.addAll(games.subList(0,Math.min(8,games.size())));
                    if(heroes.size()==1){
                        FrameLayout card=add(page,cover(heroes.get(0),true),F,221+size*45,0);
                        if(card.getChildAt(0) instanceof HomeArt art)art.select();
                    }else add(page,new CoverDeck(this,heroes),F,242+size*45,0);
                    break;
                case "Shortcuts":
                    if(games.isEmpty())break;
                    if(!compact)segment(page,new String[]{"Recent","Pinned"},new int[]{s_history,s_push_pin},pane,i->{pane=i;render(true);});
                    else section("Pinned","All games",this::library);
                    List<Game> choices=new ArrayList<>();
                    for(Game g:games)if(compact||pane==1?g.pinned(p):g.last>0)choices.add(g);
                    if(choices.isEmpty())emptyHint(compact||pane==1?"Hold a game to pin it here.":"Games you play will appear here.");
                    else{
                        LinearLayout strip=rail();
                        int width=Math.max(68,(Math.min(475,getResources().getConfiguration().screenWidthDp)-36)/4+size*10);
                        for(Game g:choices){
                            LinearLayout cell=add(strip,style(col(),0,18,()->launch(g)),width,94+size*10,0);cell.setGravity(CENTER);
                            add(cell,gameIcon(g),57+size*10,57+size*10,0);
                            TextView name=add(cell,center(label(g.name,12,ink,550)),width-6,W,7);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);detailsOnHold(cell,g);
                        }
                    }
                    break;
                case "Today":dayPanel();break;
                case "Installed":
                    section("Recently installed","All games",this::library);
                    if(games.isEmpty()){item(page,s_grid_view,"Library","Manage installed games",this::library);break;}
                    LinearLayout shelf=rail();List<Game> sorted=new ArrayList<>(games);
                    sorted.sort(Comparator.comparingLong((Game g)->g.installed).reversed());
                    for(int i=0;i<Math.min(8,sorted.size());i++){
                        Game g=sorted.get(i);FrameLayout tile=add(shelf,cover(g,false),224+size*34,131+size*24,i==0?0:10);
                        if(g.installed>System.currentTimeMillis()-604800000L){
                            TextView badge=put(tile,style(center(label("New",12,on,700)),tint,14,null),50,26,TOP|LEFT,10,9);
                        }
                    }break;
                case "Week":if(data.usage){section("This week","Playtime",()->go(2));chart(1,true);}break;
                case "Tools":quickTools();break;
                case "News":homeNews();break;
            }
            if(first>1&&first<page.getChildCount()&&key.equals("Featured")){
                ((LinearLayout.LayoutParams)page.getChildAt(first).getLayoutParams()).topMargin=dp(14);
            }
        }
        add(page,pill("Customize Home",false,this::homeSettings),F,48,18);
    }
    LinearLayout rail(){
        HorizontalScrollView sc=add(page,new HorizontalScrollView(this),F,W,6);sc.setHorizontalScrollBarEnabled(false);sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout strip=h();sc.addView(strip);return strip;
    }
    EditText input;
    EditText field(String hint){
        EditText e=new EditText(this);e.setTextSize(16);e.setSingleLine();e.setTextColor(ink);e.setHintTextColor(sub);e.setHint(hint);
        e.setBackground(null);e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);return e;
    }
    void watch(EditText e,java.util.function.Consumer<String> action){
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable x){action.accept(x.toString());}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
        });
    }
    void focusSearch(){
        EditText target=input;if(target!=null)target.post(()->{if(!target.isAttachedToWindow())return;target.requestFocus();getSystemService(InputMethodManager.class).showSoftInput(target,0);});
    }
    void gameTabs(boolean library){
        if(!newsMode&&!extraNews)return;
        LinearLayout group=segment(page,new String[]{"News","All games"},new int[]{news,s_grid_view},library?1:0,i->{
            if(i==1&&!library)library();
            if(i==0&&library)go(1);
        });
        ((LinearLayout.LayoutParams)group.getLayoutParams()).bottomMargin=dp(12);
    }
    void libraryPage(){
        LinearLayout head=header("Library");
        add(head,tool(enabled("list")?s_grid_view:list,"Change game layout",surface,tint,()->{set("list",!enabled("list"));render(true);}),46,46,0);
        add(head,tool(s_add,"Add games",tint,on,this::picker),46,46,8);
        gameTabs(true);
        collectionsBar();
        if(manualDrag)add(page,pill("Hold and drag games  ·  Done",true,()->{manualDrag=false;render(true);}),F,48,8);
        if(sort==1&&filter!=2)alphabet=railIn(page);else alphabet=null;
        LinearLayout s=add(page,style(h(),surface,28,null),F,55,0);pad(s,15,0);
        add(s,icon(s_search,sub),24,24,0);input=add(s,field("Search games"),0,F,9);input.setText(search);
        add(s,tool(s_tune,"Sort games",0,tint,this::sorting),44,44,0);
        segment(page,new String[]{"All · "+games.size(),"Pinned","Recent"},null,filter,i->{manualDrag=false;filter=i;render(true);enter(rows);});
        rows=add(page,col(),F,W,7);
        input.setOnFocusChangeListener((v,focused)->{
            if(focused&&motion()){
                s.setScaleX(.91f);s.animate().scaleX(1).setDuration(ms(230)).start();
            }
            if(fab!=null)fab.setVisibility(focused?View.GONE:View.VISIBLE);
        });
        watch(input,str->{search=str;fillLibrary();});fillLibrary();
        enablePinch();
    }
    void fillLibrary(){
        rows.removeAllViews();if(alphabet!=null)alphabet.removeAllViews();initials.clear();
        List<Game> show=new ArrayList<>();
        for(Game g:games)if((collection.isEmpty()||enabled("member."+collection+"."+g.id))&&(filter!=1||g.pinned(p))&&(filter!=2||g.last>0)&&g.name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))show.add(g);
        if(filter!=2){
            if(sort==4){
                customOrder=ordered("gameOrder",games.stream().map(g->g.id).toArray(String[]::new));
                show.sort(Comparator.comparingInt(g->customOrder.indexOf(g.id)));
            }
            if(sort==1)show.sort(Comparator.comparing(g->g.name,String.CASE_INSENSITIVE_ORDER));
            if(sort==2)show.sort(Comparator.comparingLong((Game g)->g.installed).reversed());
            if(sort==3)show.sort(Comparator.comparingLong((Game g)->g.sum(1)).reversed());
        }
        if(show.isEmpty()){
            enter(add(rows,center(label(!loaded?"Finding games…":filter==1?"No pinned games yet":"No games here yet",17,sub,550)),F,96,0));
            add(rows,pill("Add games",false,this::picker),F,48,4);return;
        }
        boolean asList=enabled("list");
        int available=Math.min(wide()?730:680,getResources().getConfiguration().screenWidthDp-(wide()?88:0)-Math.round(2*side/getResources().getDisplayMetrics().density))-2*pad;
        int requested=p.getInt("columns",0);
        int columns=Math.min(requested==0?(available>=514?3:2):requested,Math.max(1,(available+10)/80));
        int aspect=p.getInt("gridArt",0);
        LinearLayout row=null;int i=0;
        for(Game g:show){
            if(asList){gameRow(rows,g,subtitle(g),i==0,i==show.size()-1);i++;continue;}
            if(i%columns==0)row=add(rows,h(),F,W,10);
            int width=(available-10*(columns-1))/columns;
            int corner=width<105?17:24;
            LinearLayout tile=add(row,style(col(),surface,corner,null),0,W,i%columns==0?0:10);
            tile.setOnClickListener(v->details(g,tile));detailsOnHold(tile,g);libraryTile(tile,g);
            if(enabled("bleed")){
                ListArtwork poster=add(tile,new ListArtwork(this,g,corner,corner),F,W,0);
                poster.grid(aspect==1?1.35f:aspect==2?1f:.72f);
                FrameLayout content=put(poster,new FrameLayout(this),F,F,CENTER,0,0);
                content.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xf0070812,0x40050810,0x11000000}));
                TextView title=put(content,label(g.name,width<109?12:15,Color.WHITE,670),F,W,BOTTOM,0,7);
                pad(title,8,0);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
                if(width>118)put(content,playButton(g,41),41,41,TOP|RIGHT,6,5);
                i++;continue;
            }
            tile.setGravity(CENTER_HORIZONTAL);
            tile.setPadding(dp(5),dp(5),dp(5),dp(9));
            FrameLayout pic;
            if(aspect==0){
                pic=add(tile,new FrameLayout(this),F,Math.max(68,Math.min(width-8,104)),0);
                int size=Math.min(82,Math.max(46,width-23));
                put(pic,gameIcon(g),size,size,CENTER,0,0);
            }else{
                ListArtwork artwork=add(tile,new ListArtwork(this,g,corner-4,corner-4),F,W,0);
                artwork.grid(aspect==1?1.6f:aspect==2?1f:.75f);
                pic=put(artwork,new FrameLayout(this),F,F,CENTER,0,0);
            }
            if(g.pinned(p))put(pic,tool(s_filled_push_pin,"Unpin "+g.name,soft,tint,()->{
                set("pin."+g.id,false);render(true);
            }),width<105?26:32,width<105?26:32,TOP|LEFT,2,2).setPadding(dp(6),dp(6),dp(6),dp(6));
            if(width<142){
                TextView text=add(tile,center(label(g.name,width<96?12:14,ink,620)),F,W,7);
                text.setLines(2);text.setEllipsize(TextUtils.TruncateAt.END);
                ImageView launch=add(tile,playButton(g,44),F,48,6);
                launch.setScaleType(ImageView.ScaleType.FIT_CENTER);
            }else{
                LinearLayout line=add(tile,h(),F,48,5);
                TextView text=add(line,label(g.name,15,ink,630),0,W,6);text.setMaxLines(2);text.setEllipsize(TextUtils.TruncateAt.END);
                add(line,playButton(g,46),46,46,3);
            }
            i++;
        }
        if(!asList)while(i%columns!=0){add(row,new Space(this),0,1,10);i++;}
    }
    void gameRow(LinearLayout parent,Game g,String desc,boolean first,boolean last){
        boolean artwork=parent==rows&&enabled("listCovers");
        int a=first?26:7,b=last?26:7;
        LinearLayout line;
        if(artwork){
            ListArtwork frame=add(parent,new ListArtwork(this,g,a,b),F,W,first?9:4);
            frame.setBackground(Expressive.corners(this,surface,a,a,b,b));
            line=put(frame,h(),F,W,CENTER,0,0);
        }else line=add(parent,h(),F,W,first?9:4);
        group(line,artwork?Color.TRANSPARENT:surface,a,a,b,b,()->details(g,line));
        line.setMinimumHeight(dp(artwork?104:86));pad(line,13,12);detailsOnHold(line,g);if(parent==rows)libraryTile(line,g);
        FrameLayout portrait=add(line,new FrameLayout(this),58,58,0);
        put(portrait,gameIcon(g),56,56,CENTER,0,0);
        if(g.pinned(p)){
            ImageView badge=put(portrait,style(icon(s_filled_push_pin,on),tint,14,null),22,22,BOTTOM|RIGHT,0,0);
            pad(badge,4,4);badge.setContentDescription("Pinned");
        }
        LinearLayout words=add(line,col(),0,W,13);
        int secondary=artwork?0xffedf1f9:sub;
        TextView title=add(words,label(g.name,17,artwork?Color.WHITE:ink,640),F,W,0);
        if(artwork)title.setShadowLayer(dp(3),0,dp(1),0xb0000000);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout meta=add(words,h(),F,W,6);
        add(meta,icon(g.last==0&&parent==rows?s_android:s_schedule,secondary),15,15,0);
        TextView caption=add(meta,single(label(desc,13,secondary,480)),0,W,5);
        if(artwork)caption.setShadowLayer(dp(2),0,dp(1),0xc0000000);
        int button=artwork?tint:soft;
        ImageView launch=add(line,tool(play,"Play "+g.name,button,artwork?on:tint,()->launch(g)),58,48,9);
        pad(launch,12,11);style(launch,button,19,()->launch(g));
        if(!enabled("reduce")){
            android.animation.StateListAnimator states=new android.animation.StateListAnimator();
            for(boolean down:new boolean[]{true,false}){
                android.animation.AnimatorSet set=new android.animation.AnimatorSet();
                set.playTogether(android.animation.ObjectAnimator.ofFloat(launch,View.SCALE_X,down?.92f:1),
                    android.animation.ObjectAnimator.ofFloat(launch,View.SCALE_Y,down?.92f:1));
                set.setDuration(down?95:160);states.addState(new int[]{down?android.R.attr.state_pressed:-android.R.attr.state_pressed},set);
            }
            launch.setStateListAnimator(states);
        }
    }
    String subtitle(Game g){
        if(data.usage&&g.sum(1)>0)return duration(g.sum(1))+" this week";
        if(g.last>0)return ago(g.last);
        return g.detected?"Installed":"Added manually";
    }
    void gridOptions(){
        LinearLayout panel=sheet("Library grid");
        add(panel,label("Columns",16,ink,640),F,W,14);
        int cols=p.getInt("columns",0);
        segment(panel,new String[]{"Auto","2","3","4"},null,cols==0?0:cols-1,i->{
            p.edit().putInt("columns",i==0?0:i+1).apply();gridOptions();
        });
        add(panel,label("Narrow windows may fit fewer columns.",13,sub,450),F,W,9);
        add(panel,label("Cover shape",16,ink,640),F,W,21);
        LinearLayout line=add(panel,h(),F,118,10);
        String[] styles={"Icons","Wide","Square","Poster"};
        for(int i=0;i<4;i++){
            int choice=i;boolean active=p.getInt("gridArt",0)==i;
            LinearLayout option=add(line,style(col(),active?soft:surface,18,()->{
                p.edit().putInt("gridArt",choice).apply();gridOptions();
            }),0,F,i==0?0:5);
            option.setSelected(active);option.setGravity(CENTER);
            FrameLayout preview=add(option,new FrameLayout(this),F,70,0);
            int w=i==0?36:i==3?35:44,height=i==1?28:i==3?48:w;
            put(preview,style(icon(active?s_check:s_sports_esports,active?on:ink),active?tint:card,i==0?22:9,null),w,height,CENTER,0,0);
            add(option,center(single(label(styles[i],12,ink,600))),F,22,3);
        }
        toggle(panel,s_grid_view,"Full-bleed cards","Place names directly over artwork","bleed",false,()->{if(rows!=null)fillLibrary();});
        add(panel,pill("Show grid",true,()->{set("list",false);dismiss();if(tab==1&&isLibrary())render(true);else library();}),F,50,18);
        if(tab==1&&isLibrary())render(true);
    }
    void sorting(){
        LinearLayout panel=sheet("Sort games");
        item(panel,s_grid_view,"Library grid","Columns and cover shape",this::gridOptions);
        if(enabled("list"))toggle(panel,list,"List cover photos","Show artwork behind each game","listCovers",false,()->{
            if(rows!=null&&isLibrary())fillLibrary();
        });
        item(panel,s_tune,"Reorder games","Hold a card, then drag it to another position",()->{
            manualDrag=true;sort=4;filter=0;p.edit().putInt("sort",4).apply();dismiss();render(true);
        });
        String[] opts={"Recently played","Name · A–Z index","Recently installed","Most played this week","Custom order"};
        for(int i=0;i<opts.length;i++){
            int id=i;item(panel,sort==i?s_check:s_grid_view,opts[i],null,()->{manualDrag=false;sort=id;p.edit().putInt("sort",id).apply();dismiss();filter=0;render(true);});
        }
    }
    void picker(){
        LinearLayout panel=sheet("Add games");
        EditText e=add(panel,style(field("Find an installed app"),surface,24,null),F,50,5);pad(e,16,0);
        LinearLayout listBox=add(panel,col(),F,W,6);
        java.util.function.Consumer<String> update=q->{
            listBox.removeAllViews();int n=0;
            for(Game g:data.apps){
                if(g.added(p)||!g.name.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))continue;
                LinearLayout row=add(listBox,style(h(),surface,19,()->{
                    set("added."+g.id,true);dismiss();collect();library();scan();toast(g.name+" added");
                }),F,66,6);
                add(row,gameIcon(g),42,42,12);add(row,single(label(g.name,15,ink,570)),0,W,10);
                add(row,icon(s_add,tint),36,24,4);
                if(++n==45){add(listBox,label("Search by name to find more apps.",14,sub,450),F,W,12);break;}
            }
            if(n==0)add(listBox,label("No more matching apps",15,sub,450),F,W,16);
        };
        update.accept("");watch(e,update);
    }
    void details(Game g){details(g,null);}
    void details(Game g,View from){
        LinearLayout a=GameDetails.open(this,g,from);
        add(a,label((g.detected?"Detected automatically":"Added manually")+(data.usage?"  ·  "+duration(g.sum(1))+" this week":""),14,sub,470),F,W,14);
        LinearLayout split=add(a,h(),F,56,14);
        TextView launch=add(split,center(label("Play now",17,on,680)),0,F,0);
        group(launch,tint,28,9,9,28,()->launch(g));
        ImageView more=add(split,icon(s_chevron_right,on),56,F,3);
        more.setContentDescription("Launch options");
        group(more,tint,9,28,28,9,()->launchChoices(g));
        gameSummary(a,g);
        item(a,s_folder,"Screenshots & recordings","View clips and add media",()->MediaShelf.show(this,g.id));
        item(a,s_edit,"Name and icon",g.name,()->customize(g));
        item(a,s_star,"Collections",null,()->membership(g));
        item(a,s_edit,"Change cover",PersonalArt.has(this,g.id)?"Custom photo":"Automatic artwork",()->editCover(g));
        item(a,s_push_pin,g.pinned(p)?"Unpin game":"Pin game",null,()->{set("pin."+g.id,!g.pinned(p));dismiss();render(true);});
        toggle(a,s_sports_esports,"Use game mode","Apply your session preferences for this game","mode."+g.id,true,null);
        item(a,s_tune,"Game mode settings",null,this::mode);
        item(a,s_settings,"Android app info","Storage, permissions and battery",()->open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+g.id))));
        item(a,s_visibility_off,"Remove from library","The app stays installed",()->removeGame(g));
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus&&loaded&&!awaitingGame.isEmpty())resumeLaunch();
    }
    void resumeLaunch(){
        Game game=data.map.get(awaitingGame);awaitingGame="";
        if(game!=null&&Settings.canDrawOverlays(this)){launch(game);}
        else{render(true);toast("Overlay permission was not granted. Tap Play to continue without it.");}
    }
    void prepareCapture(Game g,int mode){
        dismiss();
        if(mode==Capture.FPS&&!Settings.canDrawOverlays(this)){
            LinearLayout a=sheet("Display FPS over games");
            add(a,label("Allow Flux Play to display over other apps, then choose Play with FPS again.",15,sub,470),F,W,12);
            add(a,pill("Allow overlay",true,()->{dismiss();open(permission(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}),F,50,16);
            return;
        }
        LinearLayout a=sheet(mode==Capture.FPS?"Play with FPS":"Play and record");
        add(a,label("After you approve screen sharing, Flux Play opens "+g.name+". This shortcut shares the whole display, including notifications and other apps. To share just one game on supported devices, start from the in-game button.",15,sub,470),F,W,12);
        add(a,label(mode==Capture.FPS?"The counter shows frames delivered by Android. Game FPS may differ. No video is saved.":
            "Video is saved without audio in Movies/Flux Play. Stop from the recording notification, the in-game button or by returning to Flux Play.",14,sub,460),F,W,12);
        add(a,pill("Continue",true,()->{
            dismiss();
            try{
                android.media.projection.MediaProjectionManager manager=getSystemService(android.media.projection.MediaProjectionManager.class);
                Intent ask=Build.VERSION.SDK_INT>=34?manager.createScreenCaptureIntent(
                    android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()):manager.createScreenCaptureIntent();
                captureGame=g.component;captureName=g.name;captureMode=mode;
                startActivityForResult(ask,SHARE);
            }catch(RuntimeException e){captureGame=null;toast("Screen sharing unavailable");}
        }),F,50,16);
        add(a,pill("Cancel",false,this::dismiss),F,48,8);
    }
    @Override protected void onActivityResult(int request,int result,Intent grant){
        super.onActivityResult(request,result,grant);
        if(request==MediaShelf.PICK){if(result==RESULT_OK)MediaShelf.result(this,grant);return;}
        if(request==PHOTO){
            String key=photoKey;photoKey=null;
            if(key==null)return;
            if(result==RESULT_OK&&grant!=null&&grant.getData()!=null)importPhoto(key,grant.getData());
            else if(key.equals(PersonalArt.PROFILE)||key.equals(PersonalArt.BANNER))editProfile();
            return;
        }
        if(request!=SHARE)return;
        if(result==RESULT_OK&&grant!=null&&captureGame!=null)approved=grant;
        else{captureGame=null;toast("Screen sharing cancelled");}
    }
    void startApprovedGame(Intent grant){
        Game g=new Game();g.component=captureGame;g.id=captureGame.getPackageName();g.name=captureName;
        captureGame=null;
        int mode=captureMode;
        long attempt=launchAttempt=SystemClock.elapsedRealtimeNanos();
        ResultReceiver ready=new ResultReceiver(new Handler(Looper.getMainLooper())){
            @Override protected void onReceiveResult(int result,Bundle data){
                long session=data.getLong("session");
                if(attempt!=launchAttempt||!resumed||isDestroyed()||!Session.active(session)){
                    if(Session.active(session))stopService(new Intent(Main.this,Session.class));
                    return;
                }
                launchAttempt=0;
                // Dispatch from a visible activity with an active session and a fresh user grant.
                if(!CaptureConsent.begin(Main.this,session,mode,grant)){
                    stopService(new Intent(Main.this,Session.class));toast("Couldn’t start capture");return;
                }
                openGame(g);
            }
        };
        try{
            startForegroundService(new Intent(this,Session.class).putExtra("pkg",g.id).putExtra("name",g.name).putExtra("ready",ready));
            root.postDelayed(()->{
                if(launchAttempt==attempt){launchAttempt=0;toast("Game mode didn’t start. Try again.");}
            },6000);
        }catch(RuntimeException e){launchAttempt=0;toast("Game mode unavailable");}
    }
    void launch(Game g){
        dismiss();
        if(p.getBoolean("mode."+g.id,true)&&!Settings.canDrawOverlays(this)&&!enabled("askedOverlay")&&p.getBoolean("bubble",true)){
            set("askedOverlay",true);
            LinearLayout ask=sheet("In-game controls");
            add(ask,label("Allow Flux Play to display a floating button while you play. Tap for capture FPS and recording. Hold for session tools.",15,sub,470),F,W,12);
            add(ask,pill("Allow overlay",true,()->{
                dismiss();awaitingGame=g.id;
                try{startActivity(permission(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
                catch(Exception e){awaitingGame="";toast("Overlay settings unavailable");}
            }),F,50,18);
            add(ask,pill("Play without it",false,()->launch(g)),F,48,8);
            return;
        }
        featured="";
        if(p.getBoolean("prune",true))worker.execute(()->Online.trim(getApplicationContext()));boolean service=p.getBoolean("mode."+g.id,true)&&(Session.wanted(p)||(Settings.canDrawOverlays(this)&&p.getBoolean("bubble",true)));
        if(service)try{
            startForegroundService(new Intent(this,Session.class).putExtra("pkg",g.id).putExtra("name",g.name));
        }catch(Exception e){toast("Game mode unavailable. Opening game.");}
        openGame(g);
    }
    void openGame(Game g){
        try{
            startActivity(g.intent());g.last=System.currentTimeMillis();p.edit().putLong("last."+g.id,g.last).apply();
            if(p.getBoolean("trim",true)){
                Online.memory.evictAll();Games.icons.evictAll();
                root.postDelayed(()->{if(isDestroyed()||!isStoppedForGame)return;page.removeAllViews();rows=null;input=null;},1500);
            }
        }catch(Exception e){stopService(new Intent(this,Session.class));toast("Couldn’t start this game. Refreshing library.");scan();}
    }

    void newsPage(){
        LinearLayout head=header("Game news");
        
        add(head,tool(s_refresh,"Refresh news",surface,tint,()->loadNews(true)),46,46,7);
        gameTabs(false);
        add(page,label(newsBusy||articles==null?"Refreshing Android stories…":"Android games  ·  Latest stories",14,sub,510),F,W,2);
        if(articles==null){loadNews(false);return;}
        if(articles.isEmpty()){item(page,s_refresh,"Can’t load articles","Check your connection and tap to retry",()->loadNews(true));return;}
        for(int i=0;i<Math.min(24,articles.size());i++)storyCard(page,articles.get(i),i==0);
    }
    void storyCard(LinearLayout parent,Online.Story s,boolean large){
        LinearLayout story=add(parent,style(large?col():h(),surface,large?26:22,()->open(new Intent(Intent.ACTION_VIEW,Uri.parse(s.link)))),F,W,large?14:9);
        pad(story,large?7:10,large?7:10);
        FrameLayout art=add(story,new FrameLayout(this),large?F:108,large?Math.min(285,Math.max(155,(getResources().getConfiguration().screenWidthDp-48)*9/16)):108,0);
        style(art,soft,large?21:16,null);art.setClipToOutline(true);
        put(art,icon(s_sports_esports,tint),42,42,CENTER,0,0);
        ImageView pic=put(art,new ImageView(this),F,F,CENTER,0,0);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);Online.newsPhoto(pic,s.photo);
        LinearLayout body=add(story,col(),large?F:0,W,large?0:12);
        if(large)pad(body,10,13);else body.setPadding(0,dp(3),dp(4),dp(3));
        add(body,single(label(s.source+(s.time>0?"  ·  "+ago(s.time):""),12,tint,580)),F,W,0);
        TextView text=add(body,label(s.title,large?20:16,ink,630),F,W,7);
        text.setMaxLines(large?4:5);text.setEllipsize(TextUtils.TruncateAt.END);
    }
    LinearLayout previews;
    void homeNews(){
        if(!p.getBoolean("home_news",true))return;
        section("Game news","See all",()->{extraNews=!newsMode;extraLibrary=false;tab=1;render(false);});
        previews=add(page,col(),F,W,0);
        drawPreviews();
    }
    void drawPreviews(){
        previews.removeAllViews();
        if(articles==null){
            loading(previews,88);
            loadNews(false);
        }else if(articles.isEmpty()){
            item(previews,s_refresh,"Retry headlines","Check your internet connection",()->loadNews(true));
        }else{
            for(int i=0;i<Math.min(1+p.getInt("scale.News",1),articles.size());i++)storyCard(previews,articles.get(i),false);
        }
    }
    void loadNews(boolean force){
        if(newsBusy)return;newsBusy=true;
        if(force){toast("Refreshing news…");render(true);}
        Context c=getApplicationContext();
        feedWorker.execute(()->{
            List<Online.Story> items=Online.news(c,force);
            runOnUiThread(()->{if(isDestroyed())return;newsBusy=false;articles=items;if(tab==1&&!isLibrary())render(true);else if(tab==0&&previews!=null)drawPreviews();});
        });
    }
    void usageCard(){
        item(page,s_schedule,"Enable playtime","Grant Usage Access to show time spent in games on this phone.",this::usage);
    }
    void usage(){open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
    void stats(){
        LinearLayout head=header("Playtime");
        add(head,tool(s_settings,"Usage access",surface,sub,this::usage),46,46,0);
        segment(page,new String[]{"Today","7 days","30 days"},null,range,i->{range=i;render(false);});
        if(!loaded)return;
        if(!data.usage){usageCard();return;}
        chart(range,false);
        new Recap(this).overview();
        activityMap();
        List<Game> byTime=new ArrayList<>(games);
        byTime.sort(Comparator.comparingLong((Game g)->g.sum(range)).reversed());
        section("By game","Library",this::library);
        byTime.removeIf(g->g.sum(range)==0);
        for(int i=0;i<byTime.size();i++){Game g=byTime.get(i);gameRow(page,g,duration(g.sum(range)),i==0,i==byTime.size()-1);}
        if(byTime.isEmpty()||byTime.get(0).sum(range)==0)add(page,label("No playtime recorded in this period.",15,sub,420),F,W,10);
        add(page,label("Based on Android’s available daily usage records. Older days may be missing.",13,sub,420),F,W,16);
    }
    void chart(int r,boolean compact){
        long total=0;int count=r==0?1:r==1?7:30;
        long[] values=new long[count];
        for(Game g:games){total+=g.sum(r);for(int i=0;i<count;i++)values[i]+=g.days[30-count+i];}
        LinearLayout panel=add(page,style(col(),surface,25,compact?()->go(2):null),F,W,10);pad(panel,17,17);
        LinearLayout topLine=add(panel,h(),F,W,0);
        add(topLine,label(total==0?"0m":duration(total),compact?27:34,ink,680),0,W,0);
        add(topLine,label(r==0?"Today":(total==0?"0m":duration(total/count))+" / day",13,green,570),W,W,2);
        if(count==1){panel.setOnClickListener(v->dayBreakdown(29));return;}
        if(!compact)add(panel,label("Tap a bar to see the games you played.",13,sub,450),F,W,7);
        long peak=1;for(long v:values)peak=Math.max(peak,v);
        int height=compact?32+p.getInt("scale.Week",1)*20:122;
        LinearLayout graph=add(panel,h(),F,height+24,16);
        for(int i=0;i<count;i++){
            LinearLayout slot=add(graph,col(),0,F,0);slot.setGravity(CENTER_HORIZONTAL|BOTTOM);
            FrameLayout track=add(slot,style(new FrameLayout(this),card,15,null),count==7?22:6,height,0);
            if(values[i]>0)put(track,style(new View(this),values[i]==peak?green:tint,15,null),F,(int)Math.max(4,values[i]*height/peak),BOTTOM,0,0);
            LocalDate date=LocalDate.now().minusDays(count-1-i);
            String name=count==7?date.format(DateTimeFormatter.ofPattern("EEE",Locale.ENGLISH)):((count-i-1)%7==0?"•":"");
            add(slot,center(single(label(name,11,sub,560))),F,17,6);
            slot.setContentDescription(date+" · "+(values[i]==0?"No recorded time":duration(values[i])));
            int index=30-count+i;
            style(slot,0,16,()->dayBreakdown(index));
            if(!compact&&motion()&&values[i]>0){
                View fill=track.getChildAt(0);
                fill.setPivotY(dp((int)Math.max(4,values[i]*height/peak)));
                fill.setScaleY(.12f);fill.animate().scaleY(1).setStartDelay(Math.min(90,i*12))
                    .setDuration(ms(245)).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
        }
    }
    void dayBreakdown(int day){
        LocalDate date=LocalDate.now().minusDays(29-day);
        LinearLayout a=sheet(date.format(DateTimeFormatter.ofPattern("EEE, MMM d",Locale.ENGLISH)));
        List<Game> played=new ArrayList<>();long total=0;
        for(Game g:games)if(g.days[day]>0){played.add(g);total+=g.days[day];}
        if(played.isEmpty()){
            add(a,label("No playtime recorded for this date. Android may omit older days.",15,sub,450),F,W,15);return;
        }
        played.sort(Comparator.comparingLong((Game g)->g.days[day]).reversed());
        add(a,label(duration(total),32,ink,710),F,W,8);
        add(a,label(played.size()==1?"1 game":played.size()+" games",14,sub,480),F,W,6);
        for(Game g:played){
            LinearLayout row=add(a,style(h(),surface,20,()->details(g)),F,W,8);pad(row,12,12);
            add(row,gameIcon(g),44,44,0);
            add(row,single(label(g.name,15,ink,600)),0,W,11);
            add(row,label(duration(g.days[day]),14,tint,600),W,W,7);
        }
    }
    void activityMap(){
        section("Activity","30 days",()->{range=2;render(false);});
        LinearLayout panel=add(page,style(col(),surface,26,null),F,W,0);pad(panel,12,14);
        long[] days=new long[30];
        for(Game g:games)for(int i=0;i<30;i++)days[i]+=g.days[i];
        long peak=0;int active=0;
        for(long d:days)if(d>0){active++;peak=Math.max(peak,d);}
        LinearLayout heading=add(panel,h(),F,W,0);
        add(heading,label(active+(active==1?" active day":" active days"),16,ink,640),0,W,4);
        add(heading,label("Less",11,sub,470),W,W,2);
        for(int i=0;i<=4;i++)add(heading,style(new View(this),Expressive.mix(card,tint,i/4f),4,null),12,12,3);
        add(heading,label("More",11,sub,470),W,W,4);
        LocalDate first=LocalDate.now().minusDays(29);
        int leading=first.getDayOfWeek().getValue()-1;
        toggle(panel,s_sports_esports,"Game calendar","Show the most played game each day","calendarIcons",false,()->render(true));
        boolean withIcons=enabled("calendarIcons");
        LinearLayout daysOfWeek=add(panel,h(),F,25,10);
        for(String name:new String[]{"M","T","W","T","F","S","S"})add(daysOfWeek,center(label(name,12,sub,550)),0,F,0);
        for(int row=0;row<(leading+36)/7;row++){
            LinearLayout week=add(panel,h(),F,withIcons?62:43,0);
            for(int col=0;col<7;col++){
                int index=row*7+col-leading;
                FrameLayout cell=add(week,new FrameLayout(this),0,F,0);
                if(index<0||index>=30)continue;
                LocalDate date=first.plusDays(index);
                float level=days[index]==0?0:Math.max(.25f,(float)Math.ceil(4*Math.sqrt(days[index]/(double)peak))/4);
                int fill=Expressive.mix(card,tint,level);
                int fg=Color.luminance(fill)>.18?0xff101115:Color.WHITE;
                TextView value=put(cell,center(label(""+date.getDayOfMonth(),13,fg,index==29?760:550)),F,F,CENTER,0,0);
                FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)value.getLayoutParams();
                lp.setMargins(dp(2),dp(2),dp(2),dp(2));value.setLayoutParams(lp);
                GradientDrawable tile=shape(fill,index==29?24:12);
                if(index==29)tile.setStroke(dp(2),fg);
                value.setBackground(tile);
                if(withIcons&&days[index]>0){
                    Game leader=null;
                    for(Game g:games)if(leader==null||g.days[index]>leader.days[index])leader=g;
                    if(leader!=null){value.setGravity(TOP|CENTER_HORIZONTAL);value.setPadding(0,dp(4),0,0);
                        put(cell,gameIcon(leader),29,29,BOTTOM|CENTER_HORIZONTAL,0,8);}
                }
                cell.setContentDescription(date+" · "+(days[index]==0?"No recorded time":duration(days[index])));
                cell.setOnClickListener(v->{if(p.getBoolean("haptics",true))v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);dayBreakdown(index);});
            }
        }
        add(panel,label(first.format(DateTimeFormatter.ofPattern("MMM d",Locale.ENGLISH))+" – Today  ·  Tap a date for details",12,sub,450),F,W,10);
    }
    void pickPhoto(String key){
        photoKey=key;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try{startActivityForResult(i,PHOTO);dismiss();}
        catch(RuntimeException error){photoKey=null;toast("No photo picker is available");}
    }
    void importPhoto(String key,Uri uri){
        Context c=getApplicationContext();boolean avatar=key.equals(PersonalArt.PROFILE),banner=key.equals(PersonalArt.BANNER);
        worker.execute(()->{
            boolean loadedPhoto=false;
            try{
                Bitmap image=PersonalArt.pick(c,uri,avatar||key.startsWith("icon:"));
                PersonalArt.save(c,key,image);loadedPhoto=true;
            }catch(Exception ignored){}
            boolean ok=loadedPhoto;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                render(true);
                toast(ok?(avatar?"Profile photo saved":banner?"Banner saved":key.startsWith("icon:")?"Icon saved":"Cover saved"):"Couldn’t read this photo. Try another image.");
                if((avatar||banner)&&tab==3&&dialog==null)editProfile();
                else if(!avatar&&!banner&&dialog==null&&data.map.containsKey(key))details(data.map.get(key));
            });
        });
    }
    void editCover(Game g){
        LinearLayout panel=sheet("Game cover");
        add(panel,cover(g,false),F,168,12);
        add(panel,pill("Choose photo",true,()->pickPhoto(g.id)),F,50,16);
        if(PersonalArt.has(this,g.id))item(panel,s_refresh,"Use automatic artwork","Remove your saved cover for this game",()->{
            PersonalArt.remove(this,g.id);render(true);details(g);
        });
        add(panel,label("Custom covers are saved on this device and take priority over online artwork.",14,sub,450),F,W,12);
    }
    ImageView avatar(){
        ImageView photo=style(new ImageView(this),tint,90,null);
        photo.setClipToOutline(true);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(!PersonalArt.show(photo,PersonalArt.PROFILE)){
            photo.setImageResource(s_filled_person);photo.setColorFilter(on);pad(photo,14,14);
        }
        return photo;
    }
    FrameLayout banner(){
        FrameLayout frame=style(new FrameLayout(this),soft,24,null);
        frame.setClipToOutline(true);
        ImageView photo=put(frame,new ImageView(this),F,F,CENTER,0,0);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(!PersonalArt.show(photo,PersonalArt.BANNER)){
            int accent=p.getInt("bannerSeed",tint);
            photo.setBackground(new GradientDrawable(GradientDrawable.Orientation.BL_TR,new int[]{colors.highlightBox,Expressive.mix(soft,accent,.28f),accent}));
            int pattern=p.getInt("pattern",0);
            for(int i=0;i<5&&pattern!=2;i++){
                View ribbon=put(frame,style(new View(this),i%2==0?0x39ffffff:0x18000000,40,null),52,226,CENTER,0,0);
                ribbon.setTranslationX((i-2)*dp(72));
                if(pattern==1){
                    ribbon.getLayoutParams().width=dp(106);ribbon.getLayoutParams().height=dp(106);
                    ribbon.setTranslationY((i%2==0?1:-1)*dp(34));ribbon.setBackground(shape(0x38ffffff,60));
                }else ribbon.setRotation(34f);
            }
        }
        return frame;
    }
    FrameLayout ring(){
        FrameLayout border=style(new FrameLayout(this),tint,50,null);
        put(border,style(new View(this),surface,48,null),76,76,CENTER,0,0);
        put(border,avatar(),68,68,CENTER,0,0);return border;
    }
    void profileCard(){
        LinearLayout profile=add(page,style(col(),surface,28,this::editProfile),F,W,0);
        FrameLayout header=add(profile,new FrameLayout(this),F,160,0);
        put(header,banner(),F,123,TOP,0,0);
        put(header,ring(),82,82,LEFT|BOTTOM,16,0);
        put(header,tool(s_edit,"Edit profile",0xa5090c16,Color.WHITE,this::editProfile),44,44,RIGHT|TOP,11,10);
        LinearLayout text=add(profile,col(),F,W,0);text.setPadding(dp(18),dp(8),dp(18),dp(17));
        add(text,single(label(p.getString("playerName","Player"),24,ink,700)),F,W,0);
        add(text,label("On this device",13,sub,460),F,W,3);
        LinearLayout stats=add(text,h(),F,W,16);
        int pinned=0;long total=0;boolean[] played=new boolean[7];
        for(Game g:games){
            if(g.pinned(p))pinned++;
            total+=g.sum(1);
            for(int i=0;i<7;i++)if(g.days[23+i]>0)played[i]=true;
        }
        int days=0;for(boolean day:played)if(day)days++;
        String[] values={""+games.size(),data.usage?(total==0?"0m":duration(total)):""+pinned,data.usage?days+"/7":"Off"};
        String[] labels={"Games",data.usage?"Last 7 days":"Pinned",data.usage?"Active days":"Playtime"};
        for(int i=0;i<3;i++){
            int index=i;
            LinearLayout stat=add(stats,style(col(),i==1?soft:card,18,()->{
                if(index==0)library();else if(data.usage)go(2);else if(index==2)usage();else{library();filter=1;render(false);}
            }),0,W,i==0?0:5);stat.setGravity(CENTER);pad(stat,3,12);
            TextView value=add(stat,center(single(label(values[i],18,ink,690))),F,25,0);
            value.setAutoSizeTextTypeUniformWithConfiguration(11,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            add(stat,center(single(label(labels[i],12,sub,490))),F,W,4);
        }
    }
    void editProfile(){
        LinearLayout a=sheet("Edit profile");
        LinearLayout row=add(a,h(),F,W,16);
        add(row,ring(),82,82,0);
        LinearLayout buttons=add(row,col(),0,W,16);
        EditText name=style(new EditText(this),surface,18,null);
        add(buttons,pill("Choose photo",false,()->{
            profileDraft=name.getText().toString();pickPhoto(PersonalArt.PROFILE);
        }),F,48,0);
        if(PersonalArt.has(this,PersonalArt.PROFILE))add(buttons,pill("Remove photo",false,()->{
            profileDraft=name.getText().toString();PersonalArt.remove(this,PersonalArt.PROFILE);render(true);editProfile();
        }),F,46,6);
        FrameLayout header=add(a,banner(),F,112,14);
        Runnable choose=()->{profileDraft=name.getText().toString();pickPhoto(PersonalArt.BANNER);};
        header.setOnClickListener(v->choose.run());
        put(header,pill("Choose banner",true,choose),W,46,LEFT|BOTTOM,10,10);
        if(PersonalArt.has(this,PersonalArt.BANNER))put(header,tool(s_delete,"Remove banner",surface,tint,()->{
            profileDraft=name.getText().toString();PersonalArt.remove(this,PersonalArt.BANNER);render(true);editProfile();
        }),46,46,RIGHT|BOTTOM,10,10);
        if(!PersonalArt.has(this,PersonalArt.BANNER)){
            Runnable reload=()->{profileDraft=name.getText().toString();render(true);editProfile();};
            swatches(a,"bannerSeed",reload);
            segment(a,new String[]{"Stripes","Circles","Gradient"},null,p.getInt("pattern",0),i->{
                p.edit().putInt("pattern",i).apply();reload.run();
            });
        }
        add(a,label("Display name",14,sub,530),F,W,21);
        name.setTextColor(ink);name.setHintTextColor(sub);name.setTextSize(18);name.setHint("Player");
        name.setSingleLine();name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        name.setText(profileDraft==null?p.getString("playerName","Player"):profileDraft);
        profileDraft=null;name.setSelection(name.length());pad(name,16,10);
        add(a,name,F,58,7);
        add(a,label("Photos save immediately. Your name and photo are private to Flux Play on this device.",13,sub,440),F,W,12);
        Runnable save=()->{
            String value=name.getText().toString().trim();
            p.edit().putString("playerName",value.isEmpty()?"Player":value).apply();
            dismiss();render(true);
        };
        name.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){save.run();return true;}return false;});
        add(a,pill("Save name",true,save),F,50,17);
    }
    void you(){
        LinearLayout head=header("You");
        add(head,tool(s_refresh,"Rescan installed games",surface,tint,()->{Games.icons.evictAll();scan();toast("Refreshing games…");}),46,46,0);
        profileCard();
        if(data.usage)item(page,s_star,"Weekly recap","Podium, streak and local badges",()->new Recap(this).open());
        item(page,s_sports_esports,"Google Play Games","Open the app for your profile and achievements",this::playGames);
        section("Gaming",null,null);
        item(page,s_shield,"Game mode","Calls, brightness, filters and overlay",this::mode);
        item(page,s_pulse,"Performance",memoryText(),this::performance);
        item(page,s_schedule,"Playtime access",data.usage?"Connected":"Usage Access is off",this::usage);
        LinearLayout fold=add(page,style(h(),soft,20,()->{set("foldSettings",!enabled("foldSettings"));render(true);}),F,56,16);pad(fold,16,0);
        add(fold,label("Personalize",18,ink,640),0,W,0);
        add(fold,icon(s_chevron_right,tint),24,24,6).setRotation(enabled("foldSettings")?0:90);
        if(!enabled("foldSettings")){
        item(page,s_home,"Customize Home","Sections, featured games and compact layout",this::homeSettings);
        item(page,s_palette,"Appearance","Navigation, colors and motion",this::appearance);
        item(page,s_grid_view,"Library grid","Columns and cover shape",this::gridOptions);
        toggle(page,list,"List layout","Use rectangular cards in Library","list",false,null);
        toggle(page,s_grid_view,"List cover photos","Show artwork behind games in Library list layout","listCovers",false,null);
        toggle(page,news,"News instead of Library","Switch to All games at the top of News","newsTab",false,()->page.postDelayed(()->{if(tab==3)render(true);},200));
        toggle(page,news,"Home headlines","Show recent Android game stories","home_news",true,null);
        }
        toggle(page,s_apps,"Detect games","Show apps marked as games by Android","detect",true,()->{collect();render(true);scan();});
        toggle(page,s_public,"Online covers","Get daily artwork from Google Play and VALORANT map art from Riot.","art",true,null);
        item(page,s_add,"Add games","Include apps that Android missed",this::picker);
        item(page,s_info,"Flux Play 1.6.0","About and privacy",this::about);
    }
    void playGames(){
        String id="com.google.android.play.games";
        Intent i=getPackageManager().getLaunchIntentForPackage(id);
        open(i!=null?i:new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+id)));
    }
    void about(){
        LinearLayout a=sheet("Flux Play 1.6.0");
        add(a,label("Your library and usage records stay on this device. Online covers request game listings from Google Play and VALORANT map artwork from Riot. News uses Pocket Gamer and Android Central. Both online features can be turned off.",15,sub,450),F,W,8);
        add(a,label("Google Play Games opens separately. Flux Play doesn’t sign into your Google account or read achievements from other games.",15,sub,450),F,W,17);
        add(a,label("Material Symbols by Google  ·  Apache License 2.0",14,tint,500),F,W,18);
        item(a,s_public,"View license",null,()->open(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.apache.org/licenses/LICENSE-2.0"))));
    }
    void appearance(){ 
        LinearLayout a=sheet("Appearance");
        Runnable redraw=()->{palette();render(true);};
        toggle(a,s_palette,"Immersive Home","Blend the featured cover’s colors into the Home background","immersive",false,null);
        toggle(a,s_home,"Floating navigation","Turn off for a full-width bottom bar","floating",false,redraw);
        item(a,s_home,"Navigation indicator",new String[]{"Pill","Circle","Underline","None"}[p.getInt("indicator",0)],this::indicatorOptions);
        toggle(a,s_text_fields,"Navigation labels",null,"labels",true,redraw);
        item(a,s_palette,"Style & motion","Theme, colors, spacing, typography and speed",this::detailsStyle);
        toggle(a,discover,"Discover games button","Open the Games section of Google Play","discoverButton",true,redraw);
        toggle(a,s_tune,"Reduce motion",null,"reduce",false,null);
    }
    void rootPreset(){
        LinearLayout a=sheet("Root filters");
        add(a,label("Optional on rooted phones. A preset requests superuser access when you launch a game with Game mode enabled. It affects the entire display without screen sharing and hides the overlay filter button.",14,sub,450),F,W,12);
        add(a,label("Turn off other color adjustments first. Return to Flux Play or end the session to reset colors. Without Usage Access the preset can stay active outside your game.",14,sub,450),F,W,10);
        int selected=RootFilters.preset(p);
        for(int i=-1;i<Capture.EFFECTS.length;i++){
            int preset=i;
            add(a,pill(i<0?"Off":Capture.EFFECTS[i],i==selected,()->{
                p.edit().putInt("launchGrade",preset).remove("rootFilters").apply();mode();
            }),F,48,i<0?18:7);
        }
    }
    void mode(){
        LinearLayout a=sheet("Game mode");
        item(a,s_tune,"Overlay layout","Size, opacity, tools and live readings",this::overlayStyle);
        add(a,label("Starts when you launch a game here. Return to Flux Play or use End session to restore settings. A session lasts up to four hours.",14,sub,450),F,W,8);
        if(!data.usage)item(a,s_schedule,"Enable automatic stop","With Usage Access, switching away for 12 seconds ends a session.",()->request(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        else toggle(a,s_schedule,"Stop when leaving a game","Restore settings after 12 seconds away","auto",true,null);
        NotificationManager notifications=getSystemService(NotificationManager.class);
        NotificationChannel prompts=notifications.getNotificationChannel("prompt");
        if(!notifications.areNotificationsEnabled()||(prompts!=null&&prompts.getImportance()==NotificationManager.IMPORTANCE_NONE))
            item(a,s_info,"Show session notification","Start FPS or recording and end sessions from the notification shade",()->{
                dismiss();if(Build.VERSION.SDK_INT>=33&&!notifications.areNotificationsEnabled()&&!enabled("asked")){set("asked",true);requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},9);}
                else request(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
            });
        boolean dnd=getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
        if(!dnd)item(a,s_shield,"Allow Do Not Disturb","Needed for quiet notifications and calls",()->request(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        else{
            toggle(a,s_shield,"Quiet notifications","Silence alerts and hide heads-up banners. Media and alarms stay on.","quiet",false,null);
            toggle(a,s_phone_android,"Quiet incoming calls","Request silent calls and hide full-screen interruptions. Your dialer may still appear.","calls",false,null);
        }
        if(!Settings.System.canWrite(this))item(a,s_dark_mode,"Allow display changes","Required to pause auto brightness during play",()->request(permission(Settings.ACTION_MANAGE_WRITE_SETTINGS)));
        else toggle(a,s_dark_mode,"Pause auto brightness","Use manual brightness during play","brightness",false,null);
        if(!Settings.canDrawOverlays(this))item(a,s_sports_esports,"Allow in-game controls","Grant display over other apps for a draggable game button",()->request(permission(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)));
        else toggle(a,s_sports_esports,"In-game button","Tap for capture FPS and recording. Hold for tools. Drag to either edge.","bubble",true,null);
        int grade=RootFilters.preset(p);
        item(a,filter_lens,"Root filters",grade<0?"Off  ·  Set a preset at game launch":Capture.EFFECTS[grade]+"  ·  Applies at game launch",this::rootPreset);
        if(grade<0)toggle(a,filter_lens,"Filters in overlay","Show the screen-sharing filters button","showFilters",true,null);
        add(a,label("Capture FPS measures frames delivered by Android. Recording saves silent MP4 clips in Movies/Flux Play. Each capture requires your approval.",13,sub,430),F,W,12);
        toggle(a,s_volume_up,"Mute game audio","Temporarily mute the device’s media stream","mute",false,null);
        item(a,s_pulse,"Performance","Launch and cache settings",this::performance);
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] grants){super.onRequestPermissionsResult(code,names,grants);if(code==9)mode();}
    Intent permission(String action){return new Intent(action,Uri.parse("package:"+getPackageName()));}
    void request(Intent i){dismiss();reopen=this::mode;open(i);}
    void open(Intent i){try{startActivity(i);}catch(Exception e){toast("This option is unavailable on your device.");}}
    String size(long n){return android.text.format.Formatter.formatShortFileSize(this,n);}
    String memoryText(){
        ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(m);
        return size(m.availMem)+" available  ·  "+size(m.totalMem)+" RAM";
    }
    void performance(){
        LinearLayout a=sheet("Performance");
        BatteryManager battery=getSystemService(BatteryManager.class);int level=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        PowerManager power=getSystemService(PowerManager.class);
        int heat=power.getCurrentThermalStatus();
        String[] labels={"Normal","Light","Moderate","Severe","Critical","Emergency","Shutdown"};
        item(a,s_pulse,"Memory",memoryText(),null);
        item(a,s_phone_android,(level>=0?level+"% battery":"Battery")+(power.isPowerSaveMode()?"  ·  Saver on":""),"Thermal status  ·  "+labels[Math.max(0,Math.min(6,heat))],()->open(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        item(a,s_folder,"Storage",size(getFilesDir().getUsableSpace())+" free  ·  Manage storage",()->open(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)));
        toggle(a,s_tune,"Release memory at launch","Unload Flux Play’s icons, covers and views while gaming","trim",true,null);
        toggle(a,s_delete,"Trim cache at launch","Remove older artwork when the cache exceeds 48 MB","prune",true,null);
        item(a,s_delete,"Clear media cache",size(Online.bytes(this))+" in Flux Play  ·  Games and saves stay intact",()->{Online.clear(this);articles=null;performance();toast("Flux Play cache cleared");});
        add(a,label("Android manages other apps’ memory and performance. For a game’s storage controls, open its details in Library.",14,sub,430),F,W,15);
    }
    void dismiss(){if(dialog!=null)dialog.dismiss();dialog=null;}
    LinearLayout sheet(String title){
        dismiss();dialog=new Dialog(this,android.R.style.Theme_Material_Dialog_NoActionBar);
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);
        LinearLayout panel=col();pad(panel,18,19);sc.addView(panel);
        LinearLayout head=add(panel,h(),F,W,0);
        add(head,label(title,24,ink,660),0,W,2);
        add(head,tool(s_close,"Close",surface,ink,this::dismiss),46,46,5);
        sc.setBackground(shape(bg,29));sc.setClipToOutline(true);
        dialog.setContentView(sc);
        Window w=dialog.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(BOTTOM);w.setDimAmount(.53f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(580)),W);
        if(!enabled("reduce"))enter(panel);
        return panel;
    }

    int previousTab=-1;
    LinearLayout fab;
    TextView discoverLabel;
    ImageView discoverIcon;
    boolean discoverCollapsed;
    int expandedWidth;
    android.animation.ValueAnimator resize;
    void discoverGames(){
        Uri gamesPage=Uri.parse("https://play.google.com/store/games");
        try{startActivity(new Intent(Intent.ACTION_VIEW,gamesPage).setPackage("com.android.vending"));}
        catch(ActivityNotFoundException|SecurityException e){open(new Intent(Intent.ACTION_VIEW,gamesPage));}
    }
    void press(View v){
        v.setOnTouchListener((view,ev)->{
            int event=ev.getActionMasked();
            boolean down=event==MotionEvent.ACTION_DOWN;
            if(down&&p.getBoolean("haptics",true))view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if(motion()&&(down||event==MotionEvent.ACTION_UP||event==MotionEvent.ACTION_CANCEL)){
                view.animate().scaleX(down?.93f:1).scaleY(down?.93f:1).rotation(down&&view instanceof ImageView?-9:0)
                    .setDuration(ms(down?90:335)).setInterpolator(down?new android.view.animation.DecelerateInterpolator():
                    new android.view.animation.OvershootInterpolator(1.9f)).start();
            }
            return false;
        });
    }
    void floatingControls(){
        if(resize!=null)resize.cancel();
        resize=null;
        fab=null;
        if((tab==0||tab==1&&isLibrary())&&p.getBoolean("discoverButton",true)){
            fab=put(root,style(new LinearLayout(this),tint,14,this::discoverGames),W,56,BOTTOM|RIGHT,18,86);
            fab.setContentDescription("Discover games");fab.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);fab.setGravity(CENTER_VERTICAL|LEFT);pad(fab,13,0);fab.setElevation(dp(5));
            discoverIcon=add(fab,icon(discover,tint==0?ink:on),30,30,0);discoverIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            discoverLabel=add(fab,single(label("Discover games",16,on,650)),W,W,10);
            discoverCollapsed=false;expandedWidth=0;
        }
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener(){
            public void onScrollChange(View v,int x,int y,int ox,int oy){
                if(y==oy)return;
                boolean down=y>0&&y>oy;
                if(fab!=null)collapseDiscover(down);
            }
        });
    }
    void collapseDiscover(boolean collapsed){
        if(fab==null||discoverCollapsed==collapsed)return;
        int from=fab.getWidth();
        if(from<=0)return;
        if(resize!=null)resize.cancel();
        discoverCollapsed=collapsed;
        if(expandedWidth==0)expandedWidth=from;
        int target=collapsed?dp(56):expandedWidth;
        discoverLabel.setWidth(Math.max(0,expandedWidth-dp(66)));
        android.animation.ValueAnimator size=android.animation.ValueAnimator.ofInt(from,target);
        resize=size;
        size.setDuration(ms(collapsed?250:195));
        size.setInterpolator(Expressive.SETTLE);
        size.addUpdateListener(a->{
            int width=(int)a.getAnimatedValue();
            float fraction=(width-dp(56))/(float)Math.max(1,expandedWidth-dp(56));
            discoverLabel.setAlpha(Math.max(0,Math.min(1,(fraction-.35f)*1.6f)));
            ViewGroup.LayoutParams lp=fab.getLayoutParams();
            if(lp.width!=width){lp.width=width;fab.setLayoutParams(lp);}
        });
        if(motion())size.start();else size.end();
    }
    void choice(LinearLayout panel,String title,String key,int def,String[] names,Runnable after){
        int selected=p.getInt(key,def);
        item(panel,s_tune,title,names[selected],()->{
            LinearLayout box=sheet(title);
            for(int i=0;i<names.length;i++){
                int j=i;item(box,i==selected?s_check:s_tune,names[i],null,()->{
                    p.edit().putInt(key,j).apply();after.run();
                });
            }
        });
    }
    void detailsStyle(){
        LinearLayout a=sheet("Style & motion");Runnable update=()->{palette();render(true);detailsStyle();};
        choice(a,"Theme","theme",enabled("light")?1:2,new String[]{"System","Light","Dark","AMOLED"},update);
        choice(a,"Colors","colorMode",0,new String[]{"Flux","Custom","Featured game"},update);
        if(p.getInt("colorMode",0)==0&&Build.VERSION.SDK_INT>=31)toggle(a,s_palette,"Wallpaper colors","Use the browser palette","dynamic",true,()->{palette();render(true);});
        toggle(a,s_palette,"Themed top icon","Tint the header app icon to match your theme","themedHeaderIcon",false,()->render(true));
        if(p.getInt("colorMode",0)==1)swatches(a,"seed",update);
        if(p.getInt("colorMode",0)==2)add(a,label("Visit Home to sample the featured cover. The palette follows on your next screen.",14,sub,450),F,W,10);
        choice(a,"Card corners","corners",0,new String[]{"Rounded","Squircle","Soft square"},update);
        choice(a,"Interface density","density",1,new String[]{"Compact","Default","Spacious"},update);
        choice(a,"Typography","font",0,new String[]{"Default","Rounded","Bold"},update);
        choice(a,"Animation speed","speed",1,new String[]{"Fast","Normal","Slow"},update);
        toggle(a,s_pulse,"Haptic feedback","Navigation and controls","haptics",true,null);
        toggle(a,s_palette,"Game colors","Tint individual game details using the cover","gameColors",false,null);
    }
    static final int[] seeds={0xff7586ee,0xffc783eb,0xffed779a,0xfff99450,0xff69b882,0xff45acca};
    void swatches(LinearLayout a,String key,Runnable done){
        LinearLayout strip=railIn(a);
        for(int color:seeds){
            boolean active=color==p.getInt(key,seeds[0]);
            ImageView circle=add(strip,style(icon(s_check,active?0xff171923:color),color,24,()->{
                p.edit().putInt(key,color).apply();done.run();
            }),44,44,6);circle.setContentDescription(String.format("#%06X",color&0xffffff));circle.setSelected(active);
        }
    }
    LinearLayout railIn(LinearLayout parent){
        HorizontalScrollView v=add(parent,new HorizontalScrollView(this),F,W,9);
        v.setHorizontalScrollBarEnabled(false);LinearLayout strip=h();v.addView(strip);return strip;
    }

    static final String[] HOME={"Featured","Shortcuts","Today","Installed","Week","Tools","News"};
    static final String[] SHORTCUTS={"FPS","Record","Filters"};
    String visibleKey(String section){return section.equals("News")?"home_news":"home."+section;}
    ArrayList<String> ordered(String key,String[] source){
        LinkedHashSet<String> ids=new LinkedHashSet<>(Arrays.asList(p.getString(key,"").split(",")));
        ids.retainAll(Arrays.asList(source));ids.addAll(Arrays.asList(source));return new ArrayList<>(ids);
    }
    void reorder(String key,List<String> order,String from,String to,Runnable refresh){
        if(from.equals(to)||!order.contains(from)||!order.contains(to))return;
        int pos=order.indexOf(to);order.remove(from);order.add(pos,from);
        p.edit().putString(key,String.join(",",order)).apply();refresh.run();
    }
    void drop(View target,String key,List<String> order,String id,Runnable refresh){
        target.setOnDragListener((v,event)->{
            if(!(event.getLocalState() instanceof String src)||!order.contains(src))return false;
            switch(event.getAction()){
                case DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.55f);break;
                case DragEvent.ACTION_DRAG_EXITED:case DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1);break;
                case DragEvent.ACTION_DROP:v.setAlpha(1);v.post(()->reorder(key,order,src,id,refresh));break;
            }return true;
        });
    }
    void sortControls(LinearLayout panel,boolean home){
        String key=home?"homeOrder":"shortcutOrder";
        ArrayList<String> order=ordered(key,home?HOME:SHORTCUTS);
        Runnable refresh=()->{if(home){render(true);homeSettings();}else overlayStyle();};
        add(panel,label("Hold a row and drag to reorder, or use the arrows.",13,sub,450),F,W,14);
        for(String id:order){
            int pos=order.indexOf(id);
            LinearLayout row=add(panel,style(h(),surface,18,null),F,W,6);pad(row,9,8);
            row.setOnLongClickListener(v->v.startDragAndDrop(null,new View.DragShadowBuilder(v),id,0));
            drop(row,key,order,id,refresh);
            boolean shown=p.getBoolean(visibleKey(id),true);
            if(home)add(row,tool(shown?s_check:s_visibility_off,"Toggle "+id,shown?soft:card,tint,()->{
                set(visibleKey(id),!shown);refresh.run();
            }),42,42,0);
            int sz=p.getInt("scale."+id,1);
            LinearLayout title=add(row,pair(id,home?new String[]{"Small","Medium","Large"}[sz]:null),0,W,8);
            if(home)title.setOnClickListener(v->{p.edit().putInt("scale."+id,(sz+1)%3).apply();refresh.run();});
            for(int dir:new int[]{-1,1}){
                int j=pos+dir;boolean ok=j>=0&&j<order.size();
                ImageView arrow=add(row,tool(s_arrow_forward,dir<0?"Move up":"Move down",0,tint,()->{if(ok)reorder(key,order,id,order.get(j),refresh);}),41,44,0);
                arrow.setRotation(dir*90);arrow.setEnabled(ok);if(!ok)arrow.setAlpha(.22f);
            }
        }
    }
    void homeSettings(){
        LinearLayout box=sheet("Customize Home");
        toggle(box,s_home,"Compact Home","Featured, pinned and tools only","compactHome",false,()->{render(true);homeSettings();});
        toggle(box,s_palette,"Immersive Home","Use the featured artwork as a soft backdrop","immersive",false,()->render(true));
        toggle(box,discover,"Living covers","Slow motion on the selected cover","liveArt",false,()->render(true));
        item(box,s_star,"Featured games","Choose which games appear on Home",()->chooseGames("Featured games","star.",this::homeSettings));
        if(!enabled("compactHome")){
            add(box,label("Tap a section name to change its size. Use the checkmark to hide it.",14,sub,470),F,W,16);
            sortControls(box,true);
        }
    }
    void chooseGames(String title,String prefix,Runnable after){
        LinearLayout box=sheet(title);
        if(prefix.equals("star."))add(box,label("Leave all unchecked for automatic picks.",14,sub,450),F,W,13);
        for(Game g:games)toggle(box,s_sports_esports,g.name,null,prefix+g.id,false,()->render(true));
        add(box,pill("Done",true,after),F,48,16);
    }
    void loading(LinearLayout parent,int height){
        View block=add(parent,style(new View(this),surface,24,null),F,height,10);
        block.setContentDescription("Loading");
        if(motion()){
            android.animation.ObjectAnimator pulse=android.animation.ObjectAnimator.ofFloat(block,View.ALPHA,.48f,1);
            pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);pulse.setDuration(ms(780));
            block.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){pulse.start();}
                public void onViewDetachedFromWindow(View v){pulse.cancel();}
            });
        }
    }
    void emptyHint(String title){
        TextView hint=add(page,center(label(title,14,sub,450)),F,68,6);enter(hint);
    }

    boolean manualDrag,scaling;
    String collection="";
    LinearLayout alphabet;
    Set<String> initials=new HashSet<>();
    ArrayList<String> customOrder;
    ScaleGestureDetector pinch;
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(tab==1&&isLibrary()&&pinch!=null&&!enabled("list")&&!manualDrag){
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN)scaling=false;
            pinch.onTouchEvent(event);
            if(scaling)return true;
        }
        return super.dispatchTouchEvent(event);
    }
    void enablePinch(){
        pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            float span;boolean changed;
            public boolean onScaleBegin(ScaleGestureDetector d){
                span=d.getCurrentSpan();changed=false;scaling=true;
                MotionEvent cancel=MotionEvent.obtain(SystemClock.uptimeMillis(),SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,0,0,0);
                root.dispatchTouchEvent(cancel);cancel.recycle();return true;
            }
            public boolean onScale(ScaleGestureDetector d){
                float ratio=d.getCurrentSpan()/Math.max(1,span);
                if(!changed&&(ratio>1.19f||ratio<.84f)){
                    int cols=p.getInt("columns",0);if(cols==0)cols=wide()?3:2;
                    p.edit().putInt("columns",Math.max(2,Math.min(4,cols+(ratio>1?-1:1)))).apply();
                    changed=true;fillLibrary();enter(rows);
                }return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }
    void libraryTile(View tile,Game g){
        if(manualDrag&&sort==4&&filter!=2){
            tile.setOnLongClickListener(v->v.startDragAndDrop(null,new View.DragShadowBuilder(v),g.id,0));
            drop(tile,"gameOrder",customOrder,g.id,this::fillLibrary);
        }
        if(alphabet!=null&&!g.name.isEmpty()){
            String initial=g.name.substring(0,g.name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
            if(initials.add(initial))add(alphabet,style(center(label(initial,15,tint,660)),soft,18,()->{
                Rect rect=new Rect();tile.getDrawingRect(rect);scroll.offsetDescendantRectToMyCoords(tile,rect);
                if(motion())scroll.smoothScrollTo(0,rect.top);else scroll.scrollTo(0,rect.top);
            }),40,40,4);
        }
    }
    void quickMenu(Game g){
        LinearLayout box=sheet(g.name);
        add(box,pill("Play",true,()->{dismiss();launch(g);}),F,50,10);
        item(box,s_push_pin,g.pinned(p)?"Unpin":"Pin",null,()->{set("pin."+g.id,!g.pinned(p));dismiss();render(true);});
        item(box,s_edit,"Customize","Name, icon and cover",()->customize(g));
        item(box,s_folder,"Collections",null,()->membership(g));
        item(box,s_info,"Game details",null,()->details(g));
        item(box,s_settings,"App info",null,()->open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+g.id))));
    }
    void customize(Game g){
        LinearLayout a=sheet("Customize game");
        EditText title=add(a,style(field(g.original),surface,16,null),F,56,12);pad(title,14,0);title.setText(g.name);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        add(a,pill("Save name",true,()->{
            String name=title.getText().toString().trim();g.name=name.isEmpty()?g.original:name;
            p.edit().putString("alias."+g.id,g.name).apply();dismiss();render(true);
        }),F,48,8);
        item(a,s_edit,"Choose icon",null,()->pickPhoto("icon:"+g.id));
        item(a,s_palette,"Change cover",null,()->editCover(g));
        item(a,s_refresh,"Restore original name and icon",g.original,()->{
            p.edit().remove("alias."+g.id).apply();g.name=g.original;PersonalArt.remove(this,"icon:"+g.id);dismiss();render(true);
        });
    }
    void removeGame(Game g){
        boolean prior=p.contains("added."+g.id);set("added."+g.id,false);dismiss();collect();render(true);
        LinearLayout snack=put(root,style(h(),ink,18,null),W,56,BOTTOM|CENTER_HORIZONTAL,0,wide()?20:94);
        ((FrameLayout.LayoutParams)snack.getLayoutParams()).bottomMargin+=bottom;
        pad(snack,14,0);add(snack,label("Removed from library",14,bg,540),W,W,0);
        add(snack,pill("Undo",true,()->{
            if(prior)set("added."+g.id,true);else p.edit().remove("added."+g.id).apply();
            collect();render(true);
        }),W,44,12);
        enter(snack);snack.postDelayed(()->root.removeView(snack),6500);
    }
    static final int[] groupIcons={s_folder,s_star,s_sports_esports,s_favorite,s_shuffle,s_android};
    Set<String> groups(){return new TreeSet<>(p.getStringSet("collections",Collections.emptySet()));}
    void collectionsBar(){
        LinearLayout strip=railIn(page);
        add(strip,pill("All games",collection.isEmpty(),()->{collection="";render(true);}),W,46,0);
        for(String id:groups()){
            int color=Expressive.mix(surface,p.getInt("seed."+id,seeds[0]),light?.28f:.36f);
            LinearLayout chip=add(strip,style(h(),id.equals(collection)?tint:color,24,()->{collection=id;render(true);}),W,46,6);
            int fg=id.equals(collection)?on:ink;pad(chip,12,0);
            add(chip,icon(groupIcons[p.getInt("emblem."+id,0)],fg),21,21,0);
            add(chip,label(p.getString("group."+id,"Games"),14,fg,610),W,W,6);
            chip.setOnLongClickListener(v->{editCollection(id);return true;});
            if(id.equals(collection))add(chip,tool(s_edit,"Edit collection",0,fg,()->editCollection(id)),40,40,3);
        }
        add(strip,pill("+ Collection",false,()->editCollection(UUID.randomUUID().toString())),W,46,6);
        ((LinearLayout.LayoutParams)((View)strip.getParent()).getLayoutParams()).bottomMargin=dp(9);
    }
    void membership(Game game){
        LinearLayout box=sheet("Collections");
        for(String id:groups())toggle(box,s_folder,p.getString("group."+id,"Games"),null,"member."+id+"."+game.id,false,()->render(true));
        add(box,pill("Create collection",true,()->editCollection(UUID.randomUUID().toString())),F,48,10);
    }
    void editCollection(String id){
        Set<String> all=groups();boolean exists=all.contains(id);
        LinearLayout box=sheet(exists?"Edit collection":"New collection");
        EditText name=add(box,style(field("Collection name"),surface,16,null),F,54,14);pad(name,13,0);
        name.setText(p.getString("group."+id,""));name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(26)});
        LinearLayout icons=railIn(box);
        int[] emblem={p.getInt("emblem."+id,0)},color={p.getInt("seed."+id,seeds[0])};
        LinearLayout palette=railIn(box);
        Runnable redraw=()->{
            for(int i=0;i<icons.getChildCount();i++)icons.getChildAt(i).setBackground(shape(emblem[0]==i?soft:surface,22));
            for(int i=0;i<palette.getChildCount();i++)((ImageView)palette.getChildAt(i)).setColorFilter(color[0]==seeds[i]?0xff101114:seeds[i]);
        };
        for(int i=0;i<groupIcons.length;i++){
            int j=i;add(icons,tool(groupIcons[i],"Icon "+(i+1),surface,tint,()->{emblem[0]=j;redraw.run();}),44,44,5);
        }
        for(int c:seeds)add(palette,tool(s_check,"Color "+Integer.toHexString(c),c,ink,()->{color[0]=c;redraw.run();}),44,44,5);
        redraw.run();
        add(box,pill("Save and choose games",true,()->{
            String value=name.getText().toString().trim();if(value.isEmpty()){name.setError("Enter a name");return;}
            all.add(id);p.edit().putStringSet("collections",all).putString("group."+id,value).putInt("seed."+id,color[0]).putInt("emblem."+id,emblem[0]).apply();
            collection=id;render(true);chooseGames(value,"member."+id+".",()->{dismiss();render(true);});
        }),F,50,14);
        if(exists)item(box,s_delete,"Delete collection","Games stay in your library",()->{
            LinearLayout confirm=sheet("Delete collection?");
            add(confirm,pill("Delete collection",true,()->{
                all.remove(id);SharedPreferences.Editor editor=p.edit().putStringSet("collections",all).remove("group."+id).remove("seed."+id).remove("emblem."+id);
                for(String k:p.getAll().keySet())if(k.startsWith("member."+id+"."))editor.remove(k);
                editor.apply();collection="";dismiss();render(true);
            }),F,50,10);
        });
    }

    void overlayStyle(){
        LinearLayout box=sheet("Overlay layout");
        add(box,label("Changes apply on your next launch. Drag the button in game to move it to either edge.",14,sub,450),F,W,14);
        choice(box,"Size","panelSize",1,new String[]{"Small","Default","Large"},this::overlayStyle);
        choice(box,"Opacity","opacity",0,new String[]{"100%","85%","70%"},this::overlayStyle);
        toggle(box,s_tune,"Horizontal controls","Show shortcuts in a row","horizontal",false,null);
        toggle(box,s_arrow_forward,"Right edge","Start on the right side","panelRight",false,null);
        if(Build.VERSION.SDK_INT>=31)toggle(box,s_palette,"Background blur","Where the device supports window blur","blur",false,null);
        toggle(box,s_pulse,"Minimal dashboard","Keep readings visible beside the collapsed handle","hud",false,null);
        toggle(box,s_pulse,"Capture FPS","Requires an active FPS capture","hudFps",true,null);
        toggle(box,s_phone_android,"Battery level",null,"hudBattery",true,null);
        toggle(box,s_pulse,"Battery temperature","When available","hudTemp",true,null);
        sortControls(box,false);
    }

    void launchChoices(Game g){
        LinearLayout menu=sheet("Launch options");
        item(menu,s_pulse,"Play with FPS","Measure captured frames",()->prepareCapture(g,Capture.FPS));
        item(menu,capture_record,"Play and record","Save a silent video",()->prepareCapture(g,Capture.RECORD));
    }
    void gameSummary(LinearLayout box,Game g){
        LinearLayout summary=add(box,style(col(),surface,23,null),F,W,14);pad(summary,15,15);
        add(summary,label("Last played  ·  "+(g.last>0?ago(g.last):"No sessions yet"),15,ink,600),F,W,0);
        if(g.installed>0)add(summary,label("Installed  ·  "+android.text.format.DateFormat.getMediumDateFormat(this).format(new Date(g.installed)),14,sub,450),F,W,6);
        TextView storage=add(summary,label("Storage  ·  Open App info for details",14,sub,450),F,W,6);
        if(data.usage){
            worker.execute(()->{
                try{
                    android.app.usage.StorageStats stat=getSystemService(android.app.usage.StorageStatsManager.class)
                        .queryStatsForPackage(getPackageManager().getApplicationInfo(g.id,0).storageUuid,g.id,android.os.Process.myUserHandle());
                    String result="Storage  ·  "+size(stat.getAppBytes()+stat.getDataBytes())+" including "+size(stat.getCacheBytes())+" cache";
                    runOnUiThread(()->storage.setText(result));
                }catch(Exception ignored){}
            });
            long peak=1;for(int i=23;i<30;i++)peak=Math.max(peak,g.days[i]);
            LinearLayout bars=add(summary,h(),F,76,14);
            for(int i=23;i<30;i++){
                int day=i;
                LinearLayout slot=add(bars,col(),0,F,0);slot.setGravity(BOTTOM|CENTER_HORIZONTAL);
                add(slot,style(new View(this),g.days[i]>0?tint:card,12,null),20,Math.max(4,(int)(g.days[i]*50/peak)),0);
                add(slot,center(label(LocalDate.now().minusDays(29-i).format(DateTimeFormatter.ofPattern("EEEEE")),12,sub,490)),F,19,4);
                slot.setOnClickListener(v->toast(g.name+" · "+duration(g.days[day])));
            }
        }
    }
}



