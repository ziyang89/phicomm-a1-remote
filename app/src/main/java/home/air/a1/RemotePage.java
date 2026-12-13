package home.air.a1;

import android.content.res.ColorStateList;
import android.widget.*;
import java.util.*;
import static home.air.a1.Pack.map;

final class RemotePage extends Panel {
    private final SpeedDial dial;
    private final TextView power,auto,manual,filter,detail;
    private final Slider speed,brightness;
    private final Switch lock,ring;
    private final ProgressBar life;
    private boolean running,automatic;
    RemotePage(MainActivity host){
        super(host);dial=new SpeedDial(a,a.ink,a.sub,a.accent);root.addView(dial,-1,a.dp(188));
        power=button(root,"正在连接",()->a.send("fan.set",map("on",!running)));power.setTextSize(17);power.setMinHeight(a.dp(54));
        LinearLayout tune=card(""),row=a.box(true);a.full(tune,row,0);
        auto=a.button("自动模式",v->{if(!automatic)a.send("fan.mode.set",map("mode","auto"));});
        manual=a.button("手动模式",v->{if(automatic)a.send("fan.mode.set",map("mode","manual"));});
        a.stretch(row,auto);a.stretch(row,manual);
        speed=new Slider(tune,"风速",1,100,x->a.send("fan.set",map("speed",x,"mode",automatic?"auto":"manual","on",running)));
        group(tune,new String[]{"静音 20%","日常 50%","强劲 100%"},i->a.send("fan.set",map("on",true,"mode","manual","speed",new int[]{20,50,100}[i])));
        LinearLayout aux=card("");ring=toggle(aux,"灯环",v->a.send("light.set",map("enabled",v)));
        brightness=new Slider(aux,"亮度",0,100,v->a.send("light.set",map("brightness",v)));
        lock=toggle(aux,"面板童锁",v->a.send("child_lock.set",map("enabled",v)));
        LinearLayout usage=card("滤芯寿命");filter=hint(usage,"");life=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        life.setProgressTintList(ColorStateList.valueOf(a.accent));a.full(usage,life,6);detail=hint(root,"");
    }
    @Override void reset(){dial.show(-1,"连接中");detail.setText("");filter.setText("");life.setProgress(0);power.setText("正在连接");}
    @Override void render(){
        Map<String,Object> s=a.status;running=yes(s,s.containsKey("requested_fan_on")?"requested_fan_on":"fan_on");automatic="auto".equals(s.get("fan_mode"));
        int actual=n(s,"applied_speed",n(s,"percentage"));
        dial.show(actual,Boolean.FALSE.equals(s.get("fan_ready"))?"风机未就绪":!running?"已关机":actual==0?"等待送风":automatic?"自动净化":"手动净化");
        power.setText(running?"关闭净化器":"开启净化器");a.paint(power,running?a.ink:a.accent,a.surface);
        a.paint(auto,automatic?a.accent:a.wash,automatic?a.surface:a.sub);a.paint(manual,automatic?a.wash:a.accent,automatic?a.sub:a.surface);
        speed.name=automatic?"自动风速上限":"手动风速";speed.set(n(s,automatic?"auto_max_speed":"speed"));
        ring.setChecked(yes(s,"led_enabled"));lock.setChecked(yes(s,"child_lock"));brightness.set(Math.round(n(s,"brightness")*100f/255));
        Map<String,Object> f=obj(s.get("filter"));int pct=n(f,"remaining_percent",-1),mins=n(f,"used_seconds")/60;
        life.setProgress(Math.max(0,pct));filter.setText(pct<0?"暂无数据":"剩余 "+pct+"%   ·   已使用 "+mins/60+" 小时 "+mins%60+" 分钟"+(yes(f,"replacement_due")?"   ·   建议更换":""));
        detail.setText("OpenIoT  "+s.get("version")+"   ·   "+s.get("device_id"));
    }
}
