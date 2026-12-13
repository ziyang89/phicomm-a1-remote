package home.air.a1;

import java.util.*;
import static home.air.a1.Pack.map;

final class Automation {
    static final String[] labels={"关机","开机","开灯","关灯","自动模式","手动模式","开童锁","关童锁","灯环常亮","取消常亮","切换开关","切换灯环","切换模式","下一灯效","面板操作","切换童锁","切换常亮","清除此映射"};
    static Map<String,Object> action(int i){
        String name;Map<String,Object> params;
        switch(i){
            case 0: case 1:name="fan.set";params=map("on",i==1);break;
            case 2: case 3:name="light.set";params=map("enabled",i==2);break;
            case 4: case 5:name="fan.mode.set";params=map("mode",i==4?"auto":"manual");break;
            case 6: case 7:name="child_lock.set";params=map("enabled",i==6);break;
            case 8: case 9:name="light_always.set";params=map("enabled",i==8);break;
            case 10: case 11: case 15: case 16:
                name=i==10?"fan.set":i==11?"light.set":i==15?"child_lock.set":"light_always.set";params=map("toggle",true);break;
            case 12:name="fan.mode.toggle";params=map();break;
            case 13:name="light_effect.next";params=map();break;
            case 14:name="fan.panel";params=map();break;
            case 17:name="none";params=map();break;
            default:throw new IllegalArgumentException("未知动作");
        }
        return map("action",name,"params",params);
    }
    static int index(Map<String,Object> item){
        for(int i=0;i<labels.length;i++){
            Map<String,Object> action=action(i);
            if(action.get("action").equals(item.get("action"))&&action.get("params").equals(item.get("params")))return i;
        }
        return -1;
    }
    static String describe(Map<String,Object> item){
        int i=index(item);return i<0?item.get("action")+" "+item.get("params"):labels[i];
    }
    static Map<String,Object> countdown(int minutes){
        if(minutes<1||minutes>1440)throw new IllegalArgumentException("倒计时应为 1 至 1440 分钟");
        Map<String,Object> task=action(0);task.putAll(map("enabled",true,"trigger","countdown","seconds",minutes*60));return task;
    }
    static Map<String,Object> night(Map<String,Object> source,int index,Map<String,Object> value){
        if(!(source.get("revision") instanceof Number)||!(source.get("windows") instanceof List))throw new IllegalArgumentException("请重新读取夜间时段");
        List<Object> list=new ArrayList<>((List<?>)source.get("windows"));
        if(index==-1&&value!=null)list.add(value);
        else if(index<0||index>=list.size())throw new IllegalArgumentException("找不到时段");
        else if(value==null)list.remove(index);else list.set(index,value);
        if(list.size()>4)throw new IllegalArgumentException("最多 4 个时段");
        return map("revision",source.get("revision"),"windows",list);
    }
}
