package home.air.a1;

import android.content.*;
import android.os.*;
import android.widget.Toast;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static home.air.a1.Pack.map;

final class QuickControl {
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static final String POWER="home.air.a1.POWER",QUIET="home.air.a1.QUIET",AUTO="home.air.a1.AUTO";
    private static boolean writing;
    static void run(Context context,String action,String target,Consumer<Boolean> finish){
        Context app=context.getApplicationContext();SharedPreferences prefs=app.getSharedPreferences("a1",0);
        String id=prefs.getString("id",""),ip=prefs.getString("ip","");
        if(action!=null&&writing){finish.accept(null);return;}
        if(action!=null)writing=true;
        long start=SystemClock.elapsedRealtime();Handler main=new Handler(Looper.getMainLooper());
        worker.execute(()->{
            Boolean state=null;String error=null;
            try{
                if(id.isEmpty()||!id.equals(target)||!AirClient.local(ip))throw new AirClient.Fault("请先打开悟净遥控确认设备");
                AirClient c=new AirClient(ip,"",id,1000);
                Map<String,Object> s=c.status();
                if(action!=null){
                    if(!id.equals(prefs.getString("id",""))||SystemClock.elapsedRealtime()-start>3000)throw new AirClient.Fault("操作已过期，请重试");
                    try{
                        if(POWER.equals(action))c.command("fan.set",map("on",!running(s)));
                        else if(QUIET.equals(action))c.command("fan.set",map("on",true,"mode","manual","speed",20));
                        else if(AUTO.equals(action))c.command("fan.set",map("on",true,"mode","auto"));
                    }catch(AirClient.Fault e){throw e;}catch(IOException uncertain){error="未收到回执，请核对状态";}
                    s=c.status();
                }
                state=running(s);
            }catch(AirClient.Fault e){error=e.getMessage();}catch(Exception e){error="无法确认 A1 状态，请检查 Wi-Fi";}
            final Boolean now=state;final String issue=error;
            main.post(()->{
                if(action!=null){writing=false;Toast.makeText(app,issue!=null?issue:Boolean.TRUE.equals(now)?"悟净 A1 已开启":"悟净 A1 已关闭",Toast.LENGTH_SHORT).show();}
                finish.accept(now);
            });
        });
    }
    private static boolean running(Map<String,Object> s){return Boolean.TRUE.equals(s.getOrDefault("requested_fan_on",s.get("fan_on")));}
}
