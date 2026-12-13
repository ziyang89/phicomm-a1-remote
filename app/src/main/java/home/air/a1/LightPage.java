package home.air.a1;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import static home.air.a1.Pack.map;

final class LightPage extends Panel {
    static final String[] effects={"风速条","固定颜色","呼吸","彩虹","分段数据","彩色呼吸"};
    private final Switch ring,always,follow;
    private final Slider brightness,rate;
    private final TextView[] chips=new TextView[6];
    private final TextView swatch;
    private final LinearLayout effectsBox;
    private Map<String,Object> config;
    LightPage(MainActivity host){
        super(host);LinearLayout top=card("灯环");
        ring=toggle(top,"开启灯环",v->a.send("light.set",map("enabled",v)));
        always=toggle(top,"保持常亮",v->a.send("light_always.set",map("enabled",v)));
        brightness=new Slider(top,"亮度",0,100,x->a.send("light.set",map("brightness",x)));
        effectsBox=card("灯光效果");
        for(int i=0;i<6;i+=3){
            LinearLayout row=a.box(true);a.full(effectsBox,row,8);
            for(int j=i;j<i+3;j++){
                int k=j;if(j>i)row.addView(new View(a),a.dp(4),1);
                chips[j]=a.button(effects[j],v->save("effect",k));a.stretch(row,chips[j]);
            }
        }
        rate=new Slider(effectsBox,"变化速度",1,10,x->save("speed",x));
        follow=toggle(effectsBox,"亮度随风速变化",v->save("follow_fan",v?1:0));
        button(effectsBox,"分段数据设置",this::segments);
        LinearLayout color=card("RGB 颜色");swatch=button(color,"调色",this::rgb);
        hint(color,"固定颜色和呼吸效果使用这里设置的颜色。");
        button(root,"重新读取灯效",this::refresh);
    }
    private void save(String key,int value){
        if(config!=null)a.send("light_effect.set",map("revision",config.get("revision"),key,value));
    }
    @Override void enable(boolean on){super.enable(on);enableTree(effectsBox,on&&config!=null);}
    @Override void reset(){config=null;swatch.setText("调色");}
    @Override void render(){
        Map<String,Object> s=a.status;ring.setChecked(yes(s,"led_enabled"));always.setChecked(yes(s,"led_always_on"));
        brightness.set(Math.round(n(s,"brightness")*100f/255));color(swatch,n(s,"red"),n(s,"green"),n(s,"blue"));
    }
    @Override void refresh(){
        config=null;enableTree(effectsBox,false);
        a.read("light_effect.get",d->{
            if(!(d.get("revision") instanceof Number))return;
            config=d;enableTree(effectsBox,true);rate.set(n(d,"speed"));follow.setChecked(yes(d,"follow_fan"));
            for(int i=0;i<6;i++){
                boolean selected=i==n(d,"effect");chips[i].setSelected(selected);
                a.paint(chips[i],selected?a.accent:a.wash,selected?a.surface:a.sub);
            }
        });
    }
    private void color(TextView v,int r,int g,int b){
        int c=Color.rgb(r,g,b);a.paint(v,c,Color.luminance(c)>.18?Color.BLACK:Color.WHITE);
        v.setText(String.format(Locale.ROOT,"#%06X   ·   调色",c&0xffffff));
    }
    private void rgb(){
        Form f=new Form(map());TextView preview=hint(f.body,"");preview.setMinHeight(a.dp(54));preview.setGravity(Gravity.CENTER);
        int[] rgb={n(a.status,"red"),n(a.status,"green"),n(a.status,"blue")};color(preview,rgb[0],rgb[1],rgb[2]);
        for(int i=0;i<3;i++){
            int k=i;Slider s=new Slider(f.body,new String[]{"红","绿","蓝"}[i],0,255,x->{});
            s.bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
                public void onProgressChanged(SeekBar b,int x,boolean user){rgb[k]=x;s.show(x);color(preview,rgb[0],rgb[1],rgb[2]);}
            });s.set(rgb[k]);
        }
        f.show("选择颜色",v->a.send("light.set",map("color",map("r",rgb[0],"g",rgb[1],"b",rgb[2]))));
    }
    private void segments(){
        Map<String,Object> d=config;if(d==null)return;
        List<Map<String,Object>> parts=rows(d,"segment");Form f=new Form(d);
        f.number("segments","显示段数（1–4）",1,4);
        f.decimal("quality_pm","空气质量基准 · PM2.5",.01,5000);f.decimal("quality_hcho","空气质量基准 · 甲醛",.001,10);
        for(int i=0;i<parts.size();i++){
            hint(f.body,"第 "+(i+1)+" 段");Map<String,Object> p=parts.get(i);String prefix=i+".";
            for(String k:new String[]{"source","display","minimum","maximum","suitable_low","suitable_high"})f.source.put(prefix+k,p.get(k));
            f.choice(prefix+"source","数据来源","温度","湿度","PM2.5","甲醛","空气质量","风速");
            f.choice(prefix+"display","显示方式","数值","适宜度","数值和适宜度");
            f.decimal(prefix+"minimum","最小值",-100,10000);f.decimal(prefix+"maximum","最大值",-100,10000);
            f.decimal(prefix+"suitable_low","适宜下限",-100,10000);f.decimal(prefix+"suitable_high","适宜上限",-100,10000);
        }
        f.show("分段数据",v->{
            List<Map<String,Object>> out=new ArrayList<>();
            for(int i=0;i<parts.size();i++){
                Map<String,Object> p=map();for(String k:new String[]{"source","display","minimum","maximum","suitable_low","suitable_high"})p.put(k,v.remove(i+"."+k));
                require((Double)p.get("minimum")<(Double)p.get("maximum")&&(Double)p.get("suitable_low")<=(Double)p.get("suitable_high"),"请检查第 "+(i+1)+" 段的上下限");out.add(p);
            }
            v.put("segment",out);a.send("light_effect.set",v);
        });
    }
}
