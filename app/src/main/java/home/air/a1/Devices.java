package home.air.a1;

import android.app.*;
import android.content.*;
import android.net.nsd.*;
import android.widget.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static home.air.a1.Pack.map;

final class Devices {
    final MainActivity a;
    final SharedPreferences prefs;
    final NsdManager nsd;
    Search search;
    Devices(MainActivity activity){a=activity;prefs=a.prefs;nsd=a.getSystemService(NsdManager.class);}
    Set<String> ids(){return new TreeSet<>(prefs.getStringSet("devices",Collections.emptySet()));}
    void remember(Map<String,Object> status){
        String id=(String)status.get("device_id"),ip=a.client.address,name=String.valueOf(status.get("name"));
        if(id.equals(prefs.getString("id",""))&&ip.equals(prefs.getString("ip",""))&&name.equals(prefs.getString("name."+id,"")))return;
        Set<String> saved=ids();saved.add(id);
        prefs.edit().putStringSet("devices",saved).putString("ip",ip).putString("id",id).putString("ip."+id,ip).putString("name."+id,name).apply();
        A1Widget.refresh(a);
    }
    void menu(){
        List<String> saved=new ArrayList<>(ids());List<String> options=new ArrayList<>(Arrays.asList("输入地址或网页密码","发现局域网中的 A1"));
        for(String id:saved)options.add(prefs.getString("name."+id,"A1")+"  ·  "+prefs.getString("ip."+id,"")+"\n"+id);
        new AlertDialog.Builder(a).setTitle("连接悟净 A1").setItems(options.toArray(new String[0]),(d,i)->{
            if(i==0)edit(a.client==null?"":a.client.address,"");else if(i==1)discover();else{
                String id=saved.get(i-2),ip=prefs.getString("ip."+id,"");
                AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle(id).setMessage(ip)
                    .setPositiveButton("连接",(x,y)->a.connect(new AirClient(ip,"",id)))
                    .setNeutralButton("编辑地址或密码",(x,y)->edit(ip,id));
                if(!id.equals(prefs.getString("id","")))dialog.setNegativeButton("移除记录",(x,y)->{
                    Set<String> list=ids();list.remove(id);prefs.edit().putStringSet("devices",list).remove("ip."+id).remove("name."+id).apply();
                });dialog.show();
            }
        }).show();
    }
    private void edit(String ip,String id){
        Panel.Form f=a.settings.new Form(map("ip",ip));f.string("ip","局域网 IPv4 地址",false);f.string("password","网页密码（可留空，仅本次连接使用）",true);
        a.settings.hint(f.body,"设备使用明文 HTTP，请在可信家庭 Wi-Fi 下连接。");
        f.show(id.isEmpty()?"连接设备":"连接 "+id,v->a.connect(new AirClient((String)v.get("ip"),(String)v.get("password"),id)));
    }
    void stop(){Search old=search;search=null;if(old!=null)try{nsd.stopServiceDiscovery(old);}catch(RuntimeException ignored){}}
    private void discover(){
        stop();Search s=new Search();search=s;
        s.dialog.setOnDismissListener(d->{if(search==s)stop();});s.dialog.show();
        try{nsd.discoverServices("_openiot._udp.",NsdManager.PROTOCOL_DNS_SD,s);}
        catch(RuntimeException e){s.finish("无法启动发现，请手动输入地址");}
        a.ui.postDelayed(()->s.finish("发现结束，未找到时可手动输入地址"),12000);
    }
    private final class Search implements NsdManager.DiscoveryListener,NsdManager.ResolveListener {
        final List<String> hosts=new ArrayList<>(),found=new ArrayList<>();
        final Queue<NsdServiceInfo> pending=new ArrayDeque<>();
        final ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_list_item_1);
        final AlertDialog dialog=new AlertDialog.Builder(a).setTitle("正在发现附近的 A1…").setAdapter(adapter,(d,i)->edit(hosts.get(i),found.get(i))).setNegativeButton("关闭",null).create();
        boolean resolving;
        void finish(String title){if(search==this){dialog.setTitle(found.isEmpty()?title:"发现 "+found.size()+" 台 A1");stop();}}
        public void onDiscoveryStarted(String t){} public void onDiscoveryStopped(String t){} public void onStopDiscoveryFailed(String t,int code){}
        public void onStartDiscoveryFailed(String t,int code){a.ui.post(()->finish("请手动输入设备地址"));}
        public void onServiceLost(NsdServiceInfo info){}
        public void onServiceFound(NsdServiceInfo info){a.ui.post(()->{if(search==this){pending.add(info);next();}});}
        void next(){
            if(search!=this||resolving||pending.isEmpty())return;
            resolving=true;try{nsd.resolveService(pending.remove(),this);}catch(RuntimeException e){onResolveFailed(null,0);}
        }
        public void onResolveFailed(NsdServiceInfo s,int code){a.ui.post(()->{resolving=false;next();});}
        String attr(NsdServiceInfo info,String key){byte[] b=info.getAttributes().get(key);return b==null?"":new String(b,StandardCharsets.UTF_8);}
        public void onServiceResolved(NsdServiceInfo s){a.ui.post(()->{
            if(search!=this)return;
            String id=attr(s,"id"),ip=s.getHost() instanceof Inet4Address?s.getHost().getHostAddress():"";
            if("a1".equals(attr(s,"model"))&&AirClient.local(ip)&&id.matches("[a-fA-F0-9]{12}")&&!found.contains(id)){
                hosts.add(ip);found.add(id);adapter.add("悟净 A1  ·  "+ip+"\n"+id);
            }
            resolving=false;next();
        });}
    }
}
