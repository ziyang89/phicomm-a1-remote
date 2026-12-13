package home.air.a1;

import android.app.*;
import android.os.SystemClock;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static home.air.a1.Pack.map;

final class TimerPage extends Panel {
    private final LinearLayout tasks,nights;
    private final List<Runnable> clocks=new ArrayList<>();
    private int load;
    TimerPage(MainActivity host){
        super(host);LinearLayout quick=card("倒计时关机");
        group(quick,new String[]{"15 分钟","30 分钟","1 小时"},i->countdown(15<<i));
        group(quick,new String[]{"2 小时","4 小时","自定义"},i->{
            if(i<2)countdown(120<<i);else{
                Form f=new Form(map("minutes",90));f.number("minutes","分钟（1–1440）",1,1440);f.show("倒计时关机",v->countdown(n(v,"minutes")));
            }
        });
        LinearLayout schedules=card("定时任务");
        group(schedules,new String[]{"＋ 每周","＋ 单次"},i->schedule(i==0));
        tasks=a.box(false);a.full(schedules,tasks,6);
        nights=card("夜间模式");button(root,"刷新任务和时段",this::refresh);
        hint(root,"定时与倒计时共用 8 个位置，夜间最多 4 个时段。任务由 A1 执行。");
    }
    private void countdown(int minutes){a.send("schedules.put",Automation.countdown(minutes));}
    private static String time(int m){return String.format(Locale.ROOT,"%02d:%02d",m/60,m%60);}
    private static String days(int bits){
        if(bits==127)return "每天";String s="周";for(int i=0;i<7;i++)if((bits&(1<<i))!=0)s+="一二三四五六日".charAt(i);return s;
    }
    private void chooseDays(Form f){
        int[] mask={n(f.source,"days",127)};TextView b=button(f.body,days(mask[0]),()->{});
        b.setOnClickListener(v->{
            boolean[] set=new boolean[7];for(int i=0;i<7;i++)set[i]=(mask[0]&(1<<i))!=0;
            new AlertDialog.Builder(a).setTitle("重复日期").setMultiChoiceItems(new String[]{"周一","周二","周三","周四","周五","周六","周日"},set,(d,i,on)->set[i]=on)
                .setNegativeButton("取消",null).setPositiveButton("确定",(d,w)->{
                    int bits=0;for(int i=0;i<7;i++)if(set[i])bits|=1<<i;
                    if(bits!=0){mask[0]=bits;b.setText(days(bits));}else a.toast("请至少选择一天");
                }).show();
        });f.inputs.put("days",()->mask[0]);
    }
    private void chooseTime(Form f,String key,String label,int fallback){
        int[] value={n(f.source,key,fallback)};TextView b=button(f.body,label+time(value[0]),()->{});
        b.setOnClickListener(v->new TimePickerDialog(a,(picker,h,m)->{value[0]=60*h+m;b.setText(label+time(value[0]));},value[0]/60,value[0]%60,true).show());
        f.inputs.put(key,()->value[0]);
    }
    private void schedule(boolean weekly){
        Form f=new Form(map());Calendar date=Calendar.getInstance();date.add(Calendar.MINUTE,30);
        SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);
        if(weekly){hint(f.body,"按 A1 的时区执行");chooseDays(f);}else{
            hint(f.body,"按手机本地时间选择");TextView day=button(f.body,fmt.format(date.getTime()),()->{});
            day.setOnClickListener(v->new DatePickerDialog(a,(picker,y,m,d)->{date.set(y,m,d);day.setText(fmt.format(date.getTime()));},date.get(Calendar.YEAR),date.get(Calendar.MONTH),date.get(Calendar.DAY_OF_MONTH)).show());
        }
        chooseTime(f,"minute","执行时间   ",date.get(Calendar.HOUR_OF_DAY)*60+date.get(Calendar.MINUTE));
        f.choice("op","执行动作",Arrays.copyOf(Automation.labels,10));
        f.show(weekly?"每周任务":"单次任务",v->{
            int minute=n(v,"minute");Map<String,Object> p=Automation.action(n(v,"op"));p.put("enabled",true);
            if(weekly)p.putAll(map("trigger","weekly","minute",minute,"days",n(v,"days")));
            else{
                date.set(Calendar.HOUR_OF_DAY,minute/60);date.set(Calendar.MINUTE,minute%60);date.set(Calendar.SECOND,0);date.set(Calendar.MILLISECOND,0);
                long seconds=date.getTimeInMillis()/1000;require(seconds>System.currentTimeMillis()/1000&&seconds<=Integer.MAX_VALUE,"请选择未来的时间，最晚到 2038 年 1 月 19 日");
                p.putAll(map("trigger","once","at",seconds));
            }
            a.send("schedules.put",p);
        });
    }
    @Override void reset(){load++;clocks.clear();tasks.removeAllViews();nights.removeAllViews();a.full(nights,a.text("夜间模式",17,a.ink,true),0);}
    @Override void render(){for(Runnable r:clocks)r.run();}
    @Override void refresh(){
        reset();int k=load;
        a.query(c->rows(c.commandResult("schedules.get",map("offset",0,"limit",8)),"items"),list->{
            if(k!=load)return;hint(tasks,"已用 "+list.size()+" / 8");for(Map<String,Object> task:list)taskRow(task);
        });
        a.query(c->{Map<String,Object> d=c.feature("night.get");rows(d,"windows");return d;},d->{
            if(k!=load)return;List<Map<String,Object>> windows=rows(d,"windows");
            if(windows.isEmpty())hint(nights,"暂无夜间时段");
            for(int i=0;i<windows.size();i++){
                final int pos=i;Map<String,Object> w=windows.get(i);
                hint(nights,days(n(w,"days"))+"   "+time(n(w,"start"))+" – "+time(n(w,"end"))+
                    (yes(w,"fan")?"\n风速 "+n(w,"min_speed")+"–"+n(w,"max_speed")+"%":"")+(yes(w,"light")?"   亮度上限 "+n(w,"brightness")+"/255":""));
                group(nights,new String[]{"编辑","删除"},j->{if(j==0)night(d,pos,w);else a.confirm("删除时段","移除此夜间限制？",()->a.send("night.set",Automation.night(d,pos,null)));});
            }
            if(windows.size()<4)button(nights,"＋ 添加夜间时段",()->night(d,-1,map("max_speed",30,"fallback_speed",30,"fan",1,"light",1)));
        });
    }
    private void taskRow(Map<String,Object> t){
        int id=n(t,"id");boolean enabled=yes(t,"enabled");String title="#"+id+"   "+Automation.describe(t)+(enabled?"   ·   启用":"   ·   已停用");
        hint(tasks,title);String trigger=String.valueOf(t.get("trigger"));
        if("countdown".equals(trigger)){
            long end=SystemClock.elapsedRealtime()+1000L*n(t,"remaining_seconds");TextView left=hint(tasks,"");
            Runnable r=()->{long s=Math.max(0,(end-SystemClock.elapsedRealtime()+999)/1000);left.setText(enabled&&s>0?String.format(Locale.ROOT,"剩余 %02d:%02d:%02d",s/3600,s/60%60,s%60):"倒计时 "+n(t,"seconds")/60+" 分钟"+(enabled?" · 请刷新状态":""));};clocks.add(r);r.run();
        }else if("weekly".equals(trigger))hint(tasks,days(n(t,"days"))+"   "+time(n(t,"minute"))+"  ·  设备时间");
        else hint(tasks,new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date(1000L*n(t,"at")))+"  ·  手机时间");
        group(tasks,new String[]{enabled?"停用":"启用","删除"},i->{
            if(i==0)a.send("schedules.enable",map("id",id,"enabled",!enabled));
            else a.confirm("删除定时任务",title,()->a.send("schedules.delete",map("id",id)));
        });
    }
    private void night(Map<String,Object> source,int pos,Map<String,Object> value){
        Form f=new Form(value);chooseDays(f);chooseTime(f,"start","开始   ",1320);chooseTime(f,"end","结束   ",420);
        f.check("fan","限制风速");f.number("min_speed","最低风速 %",0,100);f.number("max_speed","最高风速 %",1,100);
        f.number("fallback_speed","传感器离线风速 %",0,100);f.check("block_start","阻止自动启动");
        f.check("light","限制灯光");f.number("brightness","亮度上限（0–255，0 为熄灯）",0,255);
        f.show("夜间模式",v->{
            require(n(v,"start")!=n(v,"end"),"开始与结束时间不能相同");require(n(v,"min_speed")<=n(v,"max_speed"),"最低风速不能超过最高风速");
            a.send("night.set",Automation.night(source,pos,v));
        });
    }
}
