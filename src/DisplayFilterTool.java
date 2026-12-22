package dev.fluxwave.play;

import android.os.IBinder;
import android.os.Parcel;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;
import java.io.FileDescriptor;

/**
 * Entrypoint for a user-authorized su process. No Android components, sockets,
 * user-supplied commands, or persistent edits. The only commands are the four
 * built-in presets, a keepalive and reset. An expired pipe resets the transform.
 */
public final class DisplayFilterTool {
    private static final int COLOR_MATRIX=1015;
    private static final String DESCRIPTOR="android.ui.ISurfaceComposer";
    private static void apply(IBinder sf,float[] matrix) throws Exception {
        Parcel in=Parcel.obtain(),out=Parcel.obtain();
        try{
            in.writeInterfaceToken(DESCRIPTOR);
            in.writeInt(matrix==null?0:1);
            if(matrix!=null)for(float v:matrix)in.writeFloat(v);
            if(!sf.transact(COLOR_MATRIX,in,out,0))throw new UnsupportedOperationException();
            if(out.dataAvail()>=4)out.readException();
        }finally{out.recycle();in.recycle();}
    }
    private static void status(String value){
        System.out.println("FluxFilter/"+value);
        System.out.flush();
    }
    private static boolean conflict() throws Exception {
        // Check only display settings. Do not write the system settings database.
        for(String key:new String[]{"night_display_activated","reduce_bright_colors_activated",
                "accessibility_display_inversion_enabled","accessibility_display_daltonizer_enabled"}){
            Process p=new ProcessBuilder("/system/bin/settings","--user","current","get","secure",key)
                .redirectErrorStream(true).start();
            try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))){
                String value=in.readLine();
                if("1".equals(value))return true;
                if(!"0".equals(value)&&!"null".equals(value))throw new IllegalStateException();
            }finally{p.destroy();}
        }
        return false;
    }
    public static void main(String[] args){
        if(android.os.Process.myUid()!=0||args.length!=0)return;
        IBinder sf=null;
        boolean changed=false;
        try{
            if(conflict()){status("conflict");return;}
            sf=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class)
                .invoke(null,"SurfaceFlinger");
            if(sf==null||!DESCRIPTOR.equals(sf.getInterfaceDescriptor()))throw new UnsupportedOperationException();
            StructPollfd pipe=new StructPollfd();
            pipe.fd=FileDescriptor.in;pipe.events=(short)OsConstants.POLLIN;
            byte[] command=new byte[1];
            status("ready");
            while(Os.poll(new StructPollfd[]{pipe},8000)>0){
                if((pipe.revents&OsConstants.POLLIN)==0||Os.read(pipe.fd,command,0,1)!=1)break;
                int code=command[0];
                if(code=='K')continue;
                if(code<'0'||code>'3')break;
                apply(sf,DisplayGrade.matrix(code-'0'));
                changed=true;status("applied");
            }
        }catch(Throwable failure){status("unsupported");}
        finally{
            if(changed){
                try{apply(sf,null);status("reset");}
                catch(Throwable failure){status("resetFailed");}
            }
        }
    }
}
