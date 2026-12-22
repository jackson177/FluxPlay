package dev.fluxwave.play;
import android.content.*;
public class Restore extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if((Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))&&!Session.running)Session.restore(context);
    }
}

