package home.air.a1;

import java.util.*;
import static home.air.a1.Pack.map;

public class DeviceCheck {
    public static void main(String[] args) throws Exception {
        AirClient client=new AirClient(args[0],"",args[1]);
        Map<String,Object> s=client.status();
        System.out.println("Device "+s.get("model")+" version "+s.get("version")+" fan "+s.get("fan_state")+" mode "+s.get("fan_mode")+" speed "+s.get("applied_speed"));
        if (args.length>2 && args[2].equals("query")) {
            client.command("status.get",map());
            System.out.println("MessagePack command and matching response OK");
            for(String name:new String[]{"light_effect","night","linkage","schedules","buttons","filter","time","binding.status","diagnostics","logs","ota.sources","ota.check","ota.status"}){
                Map<String,Object> data=client.commandResult(name+".get",name.equals("logs")?map("after",0,"limit",8):map());
                if(data.isEmpty())throw new AssertionError(name+" empty");
                if(Arrays.asList("night","time","linkage","light_effect").contains(name)&&!(data.get("revision") instanceof Number))throw new AssertionError(name);
                if(name.equals("night")&&!(data.get("windows") instanceof List))throw new AssertionError("night windows");
                System.out.println(name+".get OK, fields="+data.size());
            }
        }
        if (args.length>2 && args[2].equals("same-light")) {
            Boolean enabled=(Boolean)s.get("led_enabled");
            client.command("light.set",map("enabled",enabled));
            if (!enabled.equals(client.status().get("led_enabled"))) throw new Exception("Light state changed");
            System.out.println("light.set accepted, current value preserved");
        }
    }
}
