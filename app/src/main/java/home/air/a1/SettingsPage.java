package home.air.a1;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static home.air.a1.Pack.map;

final class SettingsPage extends Panel {
    private final TextView summary,sensor,otaInfo;
    private final LinearLayout local;
    private AirClient backupClient;
    SettingsPage(MainActivity host){
        super(host);
        local=card("手机设置");group(local,new String[]{"管理设备","显示主题"},i->{if(i==0)a.devices.menu();else theme();});
        LinearLayout device=card("净化器");summary=hint(device,"");
        group(device,new String[]{"修改名称","时间与时区"},i->{if(i==0)rename();else a.read("time.get",this::time);});
        group(device,new String[]{"网页密码","更换 Wi-Fi"},i->credentials(i==1));
        LinearLayout control=card("净化设置");sensor=hint(control,"");
        button(control,"自动调速与传感器阈值",()->a.read("linkage.get",this::linkage));
        group(control,new String[]{"滤芯管理","按键事件"},i->{if(i==0)a.read("filter.get",this::filter);else buttons();});
        LinearLayout system=card("设备维护");otaInfo=hint(system,"");
        group(system,new String[]{"运行诊断","设备日志"},i->{if(i==0)a.read("diagnostics.get",this::diagnostics);else logs(0);});
        group(system,new String[]{"配置备份","固件更新"},i->{if(i==0)backup();else ota();});
        button(system,"重启与恢复设置",this::maintenance).setTextColor(a.warn);
        hint(root,"悟净遥控 1.1.1   ·   局域网直连");
    }
    @Override void enable(boolean on){super.enable(on);root.setAlpha(1);enableTree(local,true);}
    @Override void reset(){summary.setText("");sensor.setText("");otaInfo.setText("");}
    @Override void render(){
        Map<String,Object> s=a.status;int mins=n(s,"uptime_seconds")/60;
        summary.setText(s.get("name")+"   ·   "+s.get("device_id")+"\n"+s.get("ssid")+"   ·   "+a.client.address+"\n运行 "+mins/60+" 小时 "+mins%60+" 分钟   ·   MQTT "+(yes(s,"mqtt_connected")?"在线":"未连接"));
        Map<String,Object> sensors=obj(s.get("sensors"));
        sensor.setText(yes(sensors,"valid")?"PM2.5  "+sensors.get("pm25")+"   ·   甲醛  "+sensors.get("formaldehyde")+"\n温度  "+sensors.get("temperature")+" ℃   ·   湿度  "+sensors.get("humidity")+"%":"暂无有效传感器数据，可设置离线风速。");
        otaInfo.setText("OpenIoT  "+s.get("version")+(yes(s,"ota_active")?"   ·   升级中 "+s.get("ota_progress")+"%":""));
    }
    private void theme(){
        new AlertDialog.Builder(a).setTitle("显示主题").setSingleChoiceItems(new String[]{"跟随系统","浅色","深色"},a.prefs.getInt("theme",0),(d,i)->{
            a.prefs.edit().putInt("theme",i).apply();d.dismiss();a.recreate();
        }).show();
    }
    private static int bytes(Object text){return text.toString().getBytes(StandardCharsets.UTF_8).length;}
    private void rename(){Form f=new Form(a.status);f.string("name","设备名称",false);f.show("修改名称",v->{
        require(bytes(v.get("name"))>0&&bytes(v.get("name"))<=63,"名称需为 1–63 字节");a.send("name.set",v);
    });}
    private void time(Map<String,Object> data){
        Form f=new Form(data);f.string("ntp_host","NTP 时间服务器",false);f.number("timezone_minutes","UTC 偏移分钟数（中国为 480）",-720,840);
        f.show("时间与时区",v->{require(bytes(v.get("ntp_host"))>0&&bytes(v.get("ntp_host"))<=63,"请检查服务器地址");a.send("time.set",v);});
    }
    private void credentials(boolean wifi){
        Form f=new Form(map("ssid",a.status.get("ssid")));
        hint(f.body,"设备使用明文 HTTP，请只在可信的家庭网络中操作。");
        if(wifi)f.string("ssid","新 Wi-Fi 名称",false);
        f.string("password",wifi?"Wi-Fi 密码（开放网络留空）":"新网页密码（留空移除密码）",true);f.string("repeat","再次输入密码",true);
        f.show(wifi?"更换 Wi-Fi":"修改网页密码",v->{
            String pass=(String)v.get("password");require(pass.equals(v.remove("repeat")),"两次密码不一致");
            if(wifi)require(bytes(v.get("ssid"))>0&&bytes(v.get("ssid"))<=32&&(pass.isEmpty()||bytes(pass)>=8&&bytes(pass)<=63),"请检查 Wi-Fi 名称和密码长度");
            else require(bytes(pass)<=32,"网页密码最多 32 字节");
            String id=(String)a.status.get("device_id"),ip=a.client.address;
            String detail=wifi?"将尝试连接 “"+v.get("ssid")+"”。设备地址可能改变，请在新网络重新发现。":pass.isEmpty()?"移除网页密码后，同一网络中的设备可以直接控制 A1。":"网页密码修改后，其他客户端需要重新连接。";
            a.confirm("确认修改 · "+id,detail,()->a.send("config.set",map("section",wifi?"wifi":"auth","values",v),()->{
                if(wifi)a.toast("已提交 Wi-Fi 设置，请确认连接结果");else a.connect(new AirClient(ip,pass,id));
            }));
        });
    }
    private void filter(Map<String,Object> d){
        boolean weighted="weighted_estimate".equals(d.get("model"));
        new AlertDialog.Builder(a).setTitle("滤芯剩余 "+n(d,"remaining_percent")+"% · 已用 "+n(d,"used_seconds")/3600+" 小时")
            .setItems(new String[]{"额定寿命  ·  "+n(d,"lifetime_hours")+" 小时",weighted?"当前按风量估算，切换为时间":"当前按时间估算，切换为风量","更换滤芯后清零"},(dialog,i)->{
                if(i==0){Form f=new Form(d);f.number("lifetime_hours","额定使用小时（1–20000）",1,20000);f.show("滤芯寿命",v->a.send("filter.set",v));}
                else if(i==1)a.send("filter.model.set",map("weighted",!weighted));
                else a.confirm("已更换新滤芯？","累计使用时间和风量将清零。",()->a.send("filter.reset",map()));
            }).show();
    }
    private void linkage(Map<String,Object> d){
        Form f=new Form(d);f.check("enabled","启用自动调速");f.choice("mode","控制方式","固定风速","线性调速","PID 调速");
        f.number("min_speed","最低风速 %",0,100);f.number("max_speed","最高风速 %",1,100);f.number("fallback_speed","离线风速 %",0,100);f.number("fixed_speed","固定风速 %",1,100);
        f.choice("statistic","多传感器统计方式","平均值","最大值","最小值","中位数","去极值平均","主备切换");
        f.check("hysteresis_enabled","使用启停回差");f.number("debounce_seconds","条件持续时间（秒）",0,3600);f.number("min_switch_seconds","最短运行及待机时间（秒）",0,3600);
        String[] keys={"pm","hcho","co2"},names={"PM2.5","甲醛","CO₂"};
        for(int i=0;i<3;i++){
            String k=keys[i];int max=new int[]{5000,10,65535}[i];d.put("use_"+k,(n(d,"metrics")>>i)&1);
            f.check("use_"+k,"参与调速 · "+names[i]);f.decimal("on_"+k,"启动阈值",i==2?1:0,max);
            f.decimal("target_"+k,"目标值 / 停机阈值",new double[]{.01,.001,1}[i],max);
            f.decimal("low_"+k,"线性下限",0,max);f.decimal("high_"+k,"线性上限",i==2?1:0,max);
        }
        f.decimal("kp","PID 比例系数",0,1000);f.decimal("ki","PID 积分系数",0,100);f.decimal("kd","PID 微分系数",0,1000);
        f.show("自动调速",v->{
            require(n(v,"min_speed")<=n(v,"max_speed"),"最低风速不能超过最高风速");int mask=0;
            for(int i=0;i<keys.length;i++){
                String key=keys[i];boolean used=yes(v,"use_"+key);v.remove("use_"+key);if(used)mask|=1<<i;
                require((Double)v.get("low_"+key)<(Double)v.get("high_"+key),names[i]+" 上限应大于下限");
                if(used&&yes(v,"hysteresis_enabled"))require((Double)v.get("on_"+key)>(Double)v.get("target_"+key),names[i]+" 启动阈值应高于目标值");
            }
            require(mask>0,"至少选择一项调速指标");if(mask!=n(d,"metrics"))v.put("metrics",mask);
            v.entrySet().removeIf(e->!e.getKey().equals("revision")&&e.getValue() instanceof Number&&d.get(e.getKey()) instanceof Number&&((Number)e.getValue()).floatValue()==((Number)d.get(e.getKey())).floatValue());
            if(v.size()>1)a.send("linkage.set",v);else a.toast("设置未变化");
        });
    }
    private void buttons(){
        a.query(c->{
            List<Map<String,Object>> all=new ArrayList<>();int off=0;
            while(off<102){Map<String,Object> page=c.commandResult("buttons.get",map("offset",off,"limit",8));
                all.addAll(rows(page,"items"));int next=n(page,"next");if(next<=off||all.size()>=n(page,"count"))break;off=next;}
            return all;
        },list->{
            List<String> labels=new ArrayList<>();labels.add("＋ 添加或替换事件");
            for(Map<String,Object> item:list)labels.add("按键 "+(n(item,"key")+1)+"  ·  "+(n(item,"clicks")>0?"点击 "+n(item,"clicks")+" 次":"长按 "+n(item,"seconds")+" 秒")+"  ·  "+Automation.describe(item));
            new AlertDialog.Builder(a).setTitle("面板按键").setItems(labels.toArray(new String[0]),(d,i)->buttonEvent(i==0?map():list.get(i-1))).show();
        });
    }
    private void buttonEvent(Map<String,Object> item){
        int ix=Automation.index(item);boolean add=item.isEmpty();int seconds=n(item,"seconds");
        Form f=new Form(map("key",n(item,"key"),"gesture",seconds>0?29+seconds:n(item,"clicks",1)-1,"op",ix+1));
        String[] gestures=new String[34];for(int i=0;i<34;i++)gestures[i]=i<30?"点击 "+(i+1)+" 次":"长按 "+(i-29)+" 秒";
        if(add){f.choice("key","面板位置","按键 1","按键 2","按键 3");f.choice("gesture","触发方式",gestures);}
        else hint(f.body,"按键 "+(n(item,"key")+1)+"  ·  "+gestures[n(f.source,"gesture")]);
        String[] labels=new String[Automation.labels.length+1];labels[0]="请选择动作";System.arraycopy(Automation.labels,0,labels,1,Automation.labels.length);
        f.choice("op","动作",labels);f.show("设置按键事件",v->{
            int k=n(v,"op")-1;require(k>=0,"请选择动作");Map<String,Object> p=Automation.action(k);
            int gesture=n(add?v:f.source,"gesture"),key=n(add?v:f.source,"key");p.putAll(map("key",key,"clicks",gesture<30?gesture+1:0,"seconds",gesture>=30?gesture-29:0));
            a.confirm("覆盖此按键映射？","按键 "+(key+1)+" · "+gestures[gesture]+" → "+Automation.labels[k],()->a.send("buttons.set",p,this::buttons));
        });
    }
    private void logs(int after){
        a.query(c->c.commandResult("logs.get",map("after",after,"limit",8)),d->{
            StringBuilder s=new StringBuilder();for(Map<String,Object> row:rows(d,"records"))s.append("#").append(row.get("sequence")).append("  ").append(row.get("module")).append(" · ").append(row.get("level")).append("\n").append(row.get("message")).append("\n\n");
            AlertDialog.Builder dlg=new AlertDialog.Builder(a).setTitle("设备日志").setMessage(s.length()==0?"暂无记录":s.toString()).setNegativeButton("关闭",null);
            if(n(d,"next")<n(d,"latest"))dlg.setPositiveButton("下一页",(x,y)->logs(n(d,"next")));dlg.show();
        });
    }
    private void diagnostics(Map<String,Object> data){
        StringBuilder msg=new StringBuilder();String[] titles={"","复位代码","运行毫秒","运行秒数","","","","","启动原因","","","健康状态","异常信息"};
        if(data.get("fields") instanceof List)for(Object row:(List<?>)data.get("fields")){
            if(!(row instanceof List)||((List<?>)row).size()!=2)continue;
            List<?> pair=(List<?>)row;if(!(pair.get(0) instanceof Number))continue;int i=((Number)pair.get(0)).intValue();
            if(i>0&&i<titles.length&&!titles[i].isEmpty())msg.append(titles[i]).append("   ").append(pair.get(1)).append("\n");
        }
        msg.append("风机   ").append(yes(a.status,"fan_ready")?"就绪":"未就绪").append("\n面板   ").append(yes(a.status,"panel_ready")?"就绪":"未就绪");a.message("运行诊断",msg.toString());
    }
    private void backup(){
        if(!yes(a.status,"web_password_set")){a.message("配置备份","当前固件要求先设置设备网页密码，设置后即可导出备份。");return;}
        a.confirm("导出设备备份","备份含网络及访问密码，请保存到受保护的本地目录。",()->{
            backupClient=a.client;
            Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"A1-"+a.status.get("device_id")+".bin");
            try{a.startActivityForResult(pick,85);}catch(ActivityNotFoundException e){a.toast("请安装系统文件选择器");}
        });
    }
    void saveBackup(Uri uri){
        AirClient c=backupClient;backupClient=null;if(c==null||c!=a.client){a.toast("请重新选择备份设备");return;}
        ContentResolver resolver=a.getContentResolver();
        new Thread(()->{
            try{byte[] data=c.backup();try(OutputStream stream=resolver.openOutputStream(uri,"wt")){
                if(stream==null)throw new IOException("无法打开目标文件");stream.write(data);
            }finally{Arrays.fill(data,(byte)0);}a.ui.post(()->a.toast("备份已保存"));}
            catch(Exception e){a.ui.post(()->a.toast("备份失败 · "+e.getMessage()));}
        },"A1-backup").start();
    }
    private void ota(){
        a.read("ota.check.get",d->{
            String version=String.valueOf(d.get("version"));boolean ready=yes(d,"available")&&!yes(d,"busy");
            AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle("固件更新").setMessage("当前  "+a.status.get("version")+"\n状态  "+d.get("state")+"  "+version+"  "+d.get("error"))
                .setNegativeButton("关闭",null).setNeutralButton("刷新",(x,y)->ota());
            if(ready)dialog.setPositiveButton("安装更新",(x,y)->a.confirm("升级至 "+version+"？","设备 "+a.status.get("device_id")+" 将下载并安装固件。请保持供电和网络连接。",()->a.read("ota.check.get",latest->{
                if(yes(latest,"available")&&version.equals(latest.get("version"))&&Objects.equals(d.get("source"),latest.get("source")))a.send("ota.install",map());else a.toast("版本信息有变化，请重新检查");
            })));
            else if(!yes(d,"busy"))dialog.setPositiveButton("检查更新",(x,y)->a.read("ota.sources.get",sources->{
                if(!(sources.get("sources") instanceof List)){a.toast("无可用更新源");return;}
                String[] names=((List<?>)sources.get("sources")).toArray(new String[0]);
                new AlertDialog.Builder(a).setTitle("选择更新源").setItems(names,(dlg,i)->a.send("ota.check",map("source",names[i]),this::ota)).show();
            }));dialog.show();
        });
    }
    private void maintenance(){
        String[] actions={"重启设备","恢复网络设置","恢复出厂设置"};
        String[] notes={"设备会短暂离线。","将清除 Wi-Fi、网页密码和配对信息，之后需要重新配网。","设备配置、网络、配对和滤芯记录将被重置。此操作无法撤销。"};
        new AlertDialog.Builder(a).setTitle("重启与恢复").setItems(actions,(d,i)->a.confirm(actions[i]+"？",a.status.get("device_id")+"\n"+notes[i],()->{
            if(i==0)a.send("system.reboot",map());else a.confirm("最后确认",actions[i]+"\n"+notes[i],()->a.send("system.reset",map("full",i==2)));
        })).show();
    }
}
