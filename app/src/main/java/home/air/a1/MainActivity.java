package home.air.a1;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import static home.air.a1.Pack.map;
import static home.air.a1.Panel.*;

public final class MainActivity extends Activity {
    int ink=0xff143b40,sub=0xff507173,accent=0xff00796e,wash=0xffeaf4f2,surface=Color.WHITE,warn=0xff973f28;
    final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=QuickControl.worker;
    private final Runnable poll=()->sync(null,null,null);
    SharedPreferences prefs;
    AirClient client;
    Map<String,Object> status=map();
    private int generation,index;
    private boolean active,online,busy,dark;
    private ScrollView scroll;
    private final TextView[] tabs=new TextView[4];
    private TextView title,network,connect;
    private Panel[] pages;
    Devices devices;
    SettingsPage settings;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("a1",MODE_PRIVATE);
        int theme=prefs.getInt("theme",0);
        dark=theme==2 || (theme==0 && (getResources().getConfiguration().uiMode&48)==Configuration.UI_MODE_NIGHT_YES);
        if(dark){
            setTheme(R.style.DarkTheme);
            ink=0xffe8f6f4;sub=0xffacc9c5;accent=0xff61d9ca;wash=0xff223b3c;surface=0xff17282b;warn=0xffffb79b;
        }
        String saved=prefs.getString("ip","");
        if(AirClient.local(saved))client=new AirClient(saved,"",prefs.getString("id",""));
        devices=new Devices(this);
        LinearLayout root=box(false);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            dark?new int[]{0xff122b2d,0xff0e191c}:new int[]{0xffddf6f0,0xfff2f7f7}));
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(i.left,i.top,i.right,i.bottom);return w;
        });
        scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=box(false);scroll.addView(body);
        int side=Math.max(dp(16),(getResources().getDisplayMetrics().widthPixels-dp(550))/2);
        body.setPadding(side,dp(16),side,dp(24));
        LinearLayout header=box(true),brand=box(false);
        title=text("悟净 A1",25,ink,true);brand.addView(title);
        network=text("",13,sub,false);brand.addView(network);stretch(header,brand);
        connect=button("切换设备",v->devices.menu());paint(connect,surface,accent);header.addView(connect);full(body,header,0);
        settings=new SettingsPage(this);
        pages=new Panel[]{new RemotePage(this),new LightPage(this),new TimerPage(this),settings};
        for(Panel page:pages)full(body,page.root,0);
        LinearLayout nav=box(true);nav.setBackgroundColor(surface);nav.setElevation(dp(5));nav.setPadding(dp(8),dp(7),dp(8),dp(7));
        String[] labels={"遥控","灯光","定时","设置"};
        for(int i=0;i<4;i++){
            final int n=i;tabs[i]=button(labels[i],v->select(n));stretch(nav,tabs[i]);
        }
        full(root,nav,0);setContentView(root);select(state==null?0:state.getInt("page"));
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putInt("page",index);super.onSaveInstanceState(b);}
    @Override protected void onStart(){
        super.onStart();active=true;
        if(client==null){
            network.setText("请连接家庭 Wi-Fi 并选择设备");enable();devices.menu();
        }else reconnect();
    }
    @Override protected void onStop(){
        active=false;generation++;busy=false;ui.removeCallbacksAndMessages(null);devices.stop();super.onStop();
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==85 && result==RESULT_OK && data!=null && data.getData()!=null)settings.saveBackup(data.getData());
    }
    void select(int page){
        index=page;
        for(int i=0;i<4;i++){
            pages[i].root.setVisibility(i==page?View.VISIBLE:View.GONE);
            paint(tabs[i],i==page?wash:surface,i==page?accent:sub);tabs[i].setSelected(i==page);
        }
        scroll.scrollTo(0,0);if(online&&!busy)pages[index].refresh();
    }
    void connect(AirClient next){
        if(busy)return;
        client=next;status=map();title.setText("悟净 A1");
        for(Panel p:pages)p.reset();
        reconnect();
    }
    private void reconnect(){
        generation++;online=false;network.setText("连接中  ·  "+client.address);network.setTextColor(sub);
        enable();ui.removeCallbacks(poll);ui.post(poll);
    }
    private void enable(){
        connect.setEnabled(!busy);
        for(Panel p:pages)p.enable(online&&!busy);
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    void message(String name,String msg){new AlertDialog.Builder(this).setTitle(name).setMessage(msg).setPositiveButton("知道了",null).show();}
    void confirm(String name,String detail,Runnable action){
        new AlertDialog.Builder(this).setTitle(name).setMessage(detail).setNegativeButton("取消",null)
            .setPositiveButton("确认",(d,w)->action.run()).show();
    }
    private boolean ready(){
        if(active&&online&&!busy)return true;
        toast(busy?"正在同步，请稍候":"设备离线，请先连接 A1");return false;
    }
    interface Job<T>{T run(AirClient c)throws Exception;}
    <T> void query(Job<T> job,Consumer<T> done){
        if(!ready())return;
        final int token=generation;final AirClient session=client;final int page=index;
        worker.execute(()->{
            try{
                T value=job.run(session);
                ui.post(()->{if(active&&token==generation&&page==index)done.accept(value);});
            }catch(Exception e){ui.post(()->{if(active&&token==generation&&page==index)toast("读取失败 · "+e.getMessage());});}
        });
    }
    void read(String action,Consumer<Map<String,Object>> done){query(c->c.feature(action),done);}
    void send(String action,Map<String,Object> args){send(action,args,null);}
    void send(String action,Map<String,Object> args,Runnable after){
        if(!ready())return;
        generation++;busy=true;enable();network.setText("正在同步…");ui.removeCallbacks(poll);sync(action,args,after);
    }
    private void sync(String action,Map<String,Object> args,Runnable after){
        if(!active)return;
        int ticket=generation;AirClient session=client;
        worker.execute(()->{
            String issue=null;
            if(action!=null){
                if(action.startsWith("system.")||action.equals("ota.install")||action.equals("config.set")||action.equals("filter.reset")){
                    try{session.status();}catch(IOException e){ui.post(()->{
                        if(!active||ticket!=generation)return;
                        busy=false;toast("未能核对设备，操作已取消");reconnect();
                    });return;}
                }
                try{session.command(action,args);}
                catch(AirClient.Fault e){issue=e.getMessage();}
                catch(IOException e){issue="未收到回执，请核对设备状态";}
            }
            final String error=issue;
            Map<String,Object> value=null;String offline="请检查家庭 Wi-Fi 和设备地址";
            try{value=session.status();}catch(AirClient.Fault e){offline=e.getMessage();}catch(IOException ignored){}
            final Map<String,Object> result=value;final String reason=offline;
            ui.post(()->{
                if(!active||ticket!=generation)return;
                boolean wasOnline=online;online=result!=null;busy=false;
                if(online){
                    status=result;devices.remember(result);title.setText("悟净  ·  "+result.get("name"));
                    network.setTextColor(accent);network.setText("已连接  ·  "+session.address);
                    for(Panel p:pages)p.render();
                }else{
                    network.setTextColor(warn);network.setText("离线  ·  "+reason);
                }
                enable();
                if(error!=null)toast(error);
                else if(action!=null){
                    if(after!=null)after.run();
                    else if(index!=0)toast(online?"设备已接受操作":"已收到回执，等待设备重新连接");
                }
                if(ticket!=generation)return;
                if(online&&(!wasOnline||action!=null))pages[index].refresh();
                ui.removeCallbacks(poll);ui.postDelayed(poll,online?(action==null?3500:900):6500);
            });
        });
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int fill,int radius){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));return g;}
    void paint(TextView b,int bg,int fg){
        b.setTextColor(fg);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26008980),shape(bg,16),null));
    }
    LinearLayout box(boolean row){
        LinearLayout b=new LinearLayout(this);b.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)b.setGravity(Gravity.CENTER_VERTICAL);return b;
    }
    TextView text(String s,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    TextView button(String name,View.OnClickListener click){
        Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(15);b.setMinHeight(dp(48));b.setMinimumWidth(0);
        b.setStateListAnimator(null);b.setPadding(dp(8),dp(5),dp(8),dp(5));paint(b,wash,accent);b.setOnClickListener(click);return b;
    }
    void full(LinearLayout parent,View v,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);parent.addView(v,lp);}
    void stretch(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
}
