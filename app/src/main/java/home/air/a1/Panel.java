package home.air.a1;

import android.app.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import static home.air.a1.Pack.map;

abstract class Panel {
    final MainActivity a;
    final LinearLayout root;
    Panel(MainActivity host){a=host;root=a.box(false);}
    void render(){}
    void refresh(){}
    void reset(){}
    void enable(boolean enabled){enableTree(root,enabled);root.setAlpha(enabled?1f:.54f);}
    static void enableTree(View v,boolean enabled){
        v.setEnabled(enabled);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)enableTree(g.getChildAt(i),enabled);}
    }
    static int n(Map<?,?> data,String key){return n(data,key,0);}
    static int n(Map<?,?> data,String key,int fallback){Object v=data.get(key);return v instanceof Number?((Number)v).intValue():fallback;}
    static boolean yes(Map<?,?> d,String k){return Boolean.TRUE.equals(d.get(k))||n(d,k)==1;}
    @SuppressWarnings("unchecked") static Map<String,Object> obj(Object o){return o instanceof Map?(Map<String,Object>)o:map();}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> rows(Map<?,?> data,String key){
        Object raw=data.get(key);if(!(raw instanceof List))throw new IllegalArgumentException("缺少列表 "+key);
        for(Object entry:(List<?>)raw)if(!(entry instanceof Map))throw new IllegalArgumentException("列表内容错误");
        return (List<Map<String,Object>>)raw;
    }
    LinearLayout card(String label){
        LinearLayout p=a.box(false);p.setBackground(a.shape(a.surface,22));p.setPadding(a.dp(16),a.dp(14),a.dp(16),a.dp(16));
        a.full(root,p,14);if(!label.isEmpty())a.full(p,a.text(label,17,a.ink,true),0);return p;
    }
    TextView hint(LinearLayout p,String label){TextView t=a.text(label,14,a.sub,false);t.setLineSpacing(a.dp(3),1);a.full(p,t,6);return t;}
    TextView button(LinearLayout p,String label,Runnable r){TextView t=a.button(label,v->r.run());a.full(p,t,8);return t;}
    void group(LinearLayout p,String[] options,IntConsumer click){
        LinearLayout row=a.box(true);a.full(p,row,8);
        for(int i=0;i<options.length;i++){
            final int k=i;if(i>0)row.addView(new View(a),a.dp(5),1);
            a.stretch(row,a.button(options[i],v->click.accept(k)));
        }
    }
    Switch toggle(LinearLayout p,String label,Consumer<Boolean> change){
        Switch s=new Switch(a);s.setText(label);s.setTextSize(16);s.setTextColor(a.ink);s.setMinHeight(a.dp(48));
        s.setOnClickListener(v->change.accept(s.isChecked()));a.full(p,s,0);return s;
    }
    class Slider {
        final SeekBar bar=new SeekBar(a);final TextView label;
        String name;private boolean dragging;
        Slider(LinearLayout p,String name,int min,int max,IntConsumer onStop){
            this.name=name;label=hint(p,name);bar.setContentDescription(name);bar.setMax(max);bar.setMin(min);bar.setMinimumHeight(a.dp(48));a.full(p,bar,0);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar b){dragging=true;}
                public void onStopTrackingTouch(SeekBar b){dragging=false;onStop.accept(b.getProgress());}
                public void onProgressChanged(SeekBar b,int v,boolean user){if(user){show(v);if(!dragging)onStop.accept(v);}}
            });
        }
        void show(int v){label.setText(name+"   ·   "+v+(bar.getMax()==100?"%":""));}
        void set(int v){if(!dragging){bar.setProgress(v);show(bar.getProgress());bar.setContentDescription(name);}}
    }
    class Form {
        final LinearLayout body=a.box(false);
        final Map<String,Supplier<Object>> inputs=new LinkedHashMap<>();
        final Map<String,Object> source;
        Form(Map<String,Object> s){source=s;body.setPadding(a.dp(22),a.dp(6),a.dp(22),a.dp(12));}
        EditText field(String label,Object initial,int type){
            hint(body,label);EditText e=new EditText(a);e.setSingleLine();e.setInputType(type);e.setText(String.valueOf(initial));
            e.setSelectAllOnFocus(true);e.setSaveEnabled(false);e.setContentDescription(label);a.full(body,e,0);return e;
        }
        void string(String key,String label,boolean secret){
            EditText e=field(label,source.getOrDefault(key,""),InputType.TYPE_CLASS_TEXT|(secret?InputType.TYPE_TEXT_VARIATION_PASSWORD:0));
            if(secret)e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            inputs.put(key,()->{String s=e.getText().toString();return secret?s:s.trim();});
        }
        void number(String key,String label,int min,int max){numeric(key,label,min,max,false);}
        void decimal(String key,String label,double min,double max){numeric(key,label,min,max,true);}
        void numeric(String key,String label,double min,double max,boolean real){
            Object original=source.getOrDefault(key,0);
            String initial=real?Float.toString(((Number)original).floatValue()):original.toString();
            EditText e=field(label,initial,InputType.TYPE_CLASS_NUMBER|(min<0?InputType.TYPE_NUMBER_FLAG_SIGNED:0)|(real?InputType.TYPE_NUMBER_FLAG_DECIMAL:0));
            inputs.put(key,()->{
                String value=e.getText().toString().trim().replace(',','.');
                try{
                    double x=Double.parseDouble(value);if(x>=min&&x<=max){if(real)return x;if(x==Math.rint(x))return (int)x;}
                }catch(NumberFormatException ignored){}
                e.requestFocus();throw new IllegalArgumentException(label+" 应在 "+min+" 至 "+max+" 之间");
            });
        }
        void choice(String key,String label,String... options){
            hint(body,label);Spinner s=new Spinner(a);s.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,options));
            s.setSelection(Math.max(0,Math.min(options.length-1,n(source,key))));s.setMinimumHeight(a.dp(48));a.full(body,s,0);inputs.put(key,s::getSelectedItemPosition);
        }
        void check(String key,String label){CheckBox c=new CheckBox(a);c.setText(label);c.setChecked(yes(source,key));a.full(body,c,4);inputs.put(key,()->c.isChecked()?1:0);}
        void show(String title,Consumer<Map<String,Object>> save){
            ScrollView view=new ScrollView(a);view.addView(body);
            AlertDialog dialog=new AlertDialog.Builder(a).setTitle(title).setView(view).setNegativeButton("取消",null).setPositiveButton("确定",null).show();
            dialog.getButton(-1).setOnClickListener(v->{
                try{
                    Map<String,Object> values=map();inputs.forEach((key,get)->values.put(key,get.get()));
                    if(source.get("revision") instanceof Number)values.put("revision",source.get("revision"));
                    save.accept(values);dialog.dismiss();
                }catch(IllegalArgumentException e){a.toast(e.getMessage());}
            });
        }
    }
    static void require(boolean ok,String error){if(!ok)throw new IllegalArgumentException(error);}
}
