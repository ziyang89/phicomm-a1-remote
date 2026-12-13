package home.air.a1;

import java.util.*;
import static home.air.a1.Pack.map;

public final class ProtocolCheck {
    static void check(boolean result){if(!result)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Map<String,Object> task=Automation.countdown(1440);
        check(task.equals(map("trigger","countdown","enabled",true,"seconds",86400,"action","fan.set","params",map("on",false))));
        Map<String,Object> old=map("revision",12,"windows",Arrays.asList(map("start",1320,"end",420),map("start",450,"end",520)));
        Map<String,Object> changed=Automation.night(old,0,null);
        check(changed.equals(map("revision",12,"windows",Collections.singletonList(map("start",450,"end",520)))));
        check(((List<?>)old.get("windows")).size()==2);
        Map<String,Object> added=Automation.night(Automation.night(old,-1,map()),-1,map());
        try{Automation.night(added,-1,map());throw new AssertionError();}catch(IllegalArgumentException expected){}
        for(int i=0;i<Automation.labels.length;i++)check(i==Automation.index(Pack.decode(Pack.encode(Automation.action(i)))));
        Map<String,Object> features=map("night",changed,"threshold",0.08,"offset",-720,"task",task,"label","悟净","array",Collections.nCopies(18,254));
        for(int i=0;i<24;i++)features.put("v"+i,i);
        byte[] packed=Pack.encode(features);check((packed[0]&255)==222);
        Map<String,Object> reply=Pack.decode(packed);check(reply.get("array").equals(features.get("array"))&&reply.get("night").equals(changed));
        check(reply.get("threshold").equals(.08)&&((Number)reply.get("offset")).intValue()==-720);
        for(int end=0;end<packed.length;end++)try{Pack.decode(Arrays.copyOf(packed,end));throw new AssertionError();}catch(java.io.IOException expected){}
        check(!AirClient.local("8.8.8.8")&&AirClient.local("192.168.1.100")&&!AirClient.local("192.168.1.256"));
        System.out.println("MessagePack, automation limits, night preservation and input validation OK");
    }
}
