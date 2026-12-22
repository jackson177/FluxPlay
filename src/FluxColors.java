package dev.fluxwave.play;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;

/** Same palette roles as the Flux browser, shared by the launcher and session overlay. */
final class FluxColors {
    final int background,surface,raised,text,muted,accent,onAccent,secondary,nav,indicator,navIcon,highlight,highlightBox;
    final boolean light;
    FluxColors(Context c,SharedPreferences p){
        int theme=p.getInt("theme",p.getBoolean("light",false)?1:2);
        light=theme==1||theme==0&&(c.getResources().getConfiguration().uiMode&48)==16;
        int seed=p.getInt("colorMode",0)==2?p.getInt("artSeed",0):p.getInt("colorMode",0)==1?p.getInt("seed",0xff7586ee):0;
        boolean dynamic=Build.VERSION.SDK_INT>=31&&p.getBoolean("dynamic",true);
        text=light?0xff16191d:0xfff2f3f6;
        muted=light?0xff464b54:0xffc1c7ce;
        int base;
        if(seed!=0){
            float[] hsv=new float[3];Color.colorToHSV(seed,hsv);
            hsv[1]=light?.72f:.35f;hsv[2]=light?.54f:1f;
            accent=Color.HSVToColor(hsv);onAccent=light?Color.WHITE:0xff101217;
            background=theme==3?Color.BLACK:Expressive.mix(light?0xfffafafa:0xff151517,seed,.065f);
            surface=Expressive.mix(background,accent,.12f);base=Expressive.mix(background,surface,.65f);
            secondary=indicator=Expressive.mix(surface,accent,.21f);navIcon=text;
            highlight=accent;highlightBox=secondary;
        }else if(Build.VERSION.SDK_INT>=31&&dynamic){
            accent=c.getColor(light?android.R.color.system_accent1_600:android.R.color.system_accent1_200);
            onAccent=c.getColor(light?android.R.color.system_accent1_0:android.R.color.system_accent1_800);
            secondary=c.getColor(light?android.R.color.system_accent2_100:android.R.color.system_accent2_700);
            surface=c.getColor(light?android.R.color.system_neutral2_100:android.R.color.system_neutral2_800);
            background=c.getColor(light?android.R.color.system_neutral1_10:android.R.color.system_neutral1_900);
            base=Color.rgb((Color.red(background)+Color.red(surface))/2,
                (Color.green(background)+Color.green(surface))/2,(Color.blue(background)+Color.blue(surface))/2);
            highlight=c.getColor(light?android.R.color.system_accent3_700:android.R.color.system_accent3_200);
            highlightBox=c.getColor(light?android.R.color.system_accent3_100:android.R.color.system_accent3_800);
            if(Build.VERSION.SDK_INT>=34){
                indicator=c.getColor(light?android.R.color.system_secondary_container_light:android.R.color.system_secondary_container_dark);
                navIcon=c.getColor(light?android.R.color.system_on_secondary_container_light:android.R.color.system_on_secondary_container_dark);
            }else{
                indicator=secondary;
                navIcon=c.getColor(light?android.R.color.system_accent2_900:android.R.color.system_accent2_100);
            }
        }else{
            background=theme==3?Color.BLACK:light?0xfff8f9fc:0xff1e2021;
            surface=light?0xffe6e9ef:0xff303235;
            accent=light?0xff445b76:0xffc1c7ce;
            onAccent=light?Color.WHITE:0xff1e2021;
            secondary=indicator=light?0xffccdff7:0xff48515c;
            navIcon=light?0xff23394f:0xffcee2fb;
            base=light?0xffeff1f6:0xff252729;
            highlight=light?0xff006c4b:0xff97e4bb;
            highlightBox=light?0xffceeeda:0xff244538;
        }
        nav=Expressive.mix(base,secondary,.1f);
        raised=Expressive.mix(surface,text,.085f);
    }
}
