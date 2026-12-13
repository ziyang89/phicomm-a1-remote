package home.air.a1;

import java.io.*;
import java.net.*;
import java.util.*;
import static home.air.a1.Pack.map;

final class AirClient {
    final String address;
    private final String auth;
    private String id;
    private final int timeout;

    AirClient(String address,String password,String expectedId) {
        this(address,password,expectedId,0);
    }

    AirClient(String address,String password,String expectedId,int timeout) {
        this.timeout=timeout;
        if (!local(address)) throw new IllegalArgumentException("请输入局域网 IPv4 地址");
        this.address=address;
        this.id=expectedId;
        auth=password.isEmpty()?null:"Basic "+Base64.getEncoder().encodeToString(
            ("admin:"+password).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static boolean local(String ip) {
        if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] parts=ip.split("\\.");
        for(String p:parts) if ((p.length()>1 && p.startsWith("0")) || Integer.parseInt(p)>255) return false;
        int b=Integer.parseInt(parts[1]);
        return parts[0].equals("10") || (parts[0].equals("172") && b>=16 && b<=31)
            || (parts[0].equals("192") && b==168);
    }

    static final class Fault extends IOException {
        Fault(String message) { super(message); }
    }

    private Map<String,Object> exchange(String path,byte[] body) throws IOException {
        return Pack.decode(fetch(path,body,"application/msgpack"));
    }

    byte[] backup() throws IOException {
        Map<String,Object> current=status();
        if(!Boolean.TRUE.equals(current.get("web_password_set")))throw new Fault("请先设置网页密码");
        byte[] bytes=fetch("config/backup",null,"application/octet-stream");
        if(bytes.length<=104||bytes.length>16384||!new String(bytes,0,8,java.nio.charset.StandardCharsets.US_ASCII).equals("PHCBACK1"))throw new Fault("备份格式错误");
        java.nio.ByteBuffer header=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();crc.update(bytes,104,bytes.length-104);
        if(header.getInt(88)!=1||header.getInt(96)!=bytes.length-104||header.getInt(100)!=(int)crc.getValue())throw new Fault("备份校验失败");
        return bytes;
    }

    private byte[] fetch(String path,byte[] body,String mime) throws IOException {
        URL url=new URL("http://"+address+"/api/v1/"+path);
        HttpURLConnection c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        try {
            c.setConnectTimeout(timeout>0?timeout:2800); c.setReadTimeout(timeout>0?timeout:3800);
            c.setInstanceFollowRedirects(false); c.setUseCaches(false);
            c.setRequestProperty("Accept",mime);
            c.setRequestProperty("Connection","close");
            if (auth!=null) c.setRequestProperty("Authorization",auth);
            if (body!=null) {
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setFixedLengthStreamingMode(body.length);
                c.setRequestProperty("Content-Type","application/msgpack");
                try(OutputStream out=c.getOutputStream()) { out.write(body); }
            }
            int code=c.getResponseCode();
            if (code==401 || code==403) throw new Fault("请在“切换设备”中填写网页密码");
            if (code==503 || code==429) throw new Fault("设备忙，请稍后再试");
            if (code!=200 || c.getContentType()==null || !c.getContentType().startsWith(mime))
                throw new Fault("请检查地址和 OpenIoT 固件版本");
            try(InputStream in=c.getInputStream()) {
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                byte[] b=new byte[2048]; int n;
                while((n=in.read(b))!=-1) {
                    if(data.size()+n>65536) throw new Fault("设备响应过大");
                    data.write(b,0,n);
                }
                return data.toByteArray();
            }
        } finally { c.disconnect(); }
    }

    @SuppressWarnings("unchecked")
    Map<String,Object> status() throws IOException {
        Map<String,Object> reply=exchange("status",null);
        if (!"ok".equals(reply.get("code")) || !(reply.get("data") instanceof Map)) throw new Fault("无法获取设备状态");
        Map<String,Object> d=(Map<String,Object>)reply.get("data");
        String found=String.valueOf(d.get("device_id"));
        if (!"a1".equals(d.get("model")) || !found.matches("[a-fA-F0-9]{12}") || !(d.get("fan_on") instanceof Boolean))
            throw new Fault("此地址未找到悟净 A1");
        if (!id.isEmpty() && !id.equalsIgnoreCase(found)) throw new Fault("设备已更换，请重新确认连接地址");
        id=found;
        return d;
    }

    @SuppressWarnings("unchecked")
    Map<String,Object> commandResult(String action, Map<String,Object> params) throws IOException {
        if (id.isEmpty()) throw new Fault("请先连接设备");
        String request="a"+UUID.randomUUID().toString().replace("-","").substring(0,15);
        Map<String,Object> response=exchange("command",Pack.encode(map(
            "request_id",request,"action",action,"params",params)));
        if (!request.equals(response.get("request_id"))) throw new Fault("未收到匹配的回执，请核对实际状态");
        if ("conflict".equals(response.get("code"))) throw new Fault("配置已变更，请重新读取再保存");
        if ("capacity".equals(response.get("code"))) throw new Fault("定时任务已满，请先删除旧任务");
        if (!"accepted".equals(response.get("code")) && !"ok".equals(response.get("code")))
            throw new Fault("设备未接受操作 · "+response.get("code"));
        return response.get("data") instanceof Map ? (Map<String,Object>)response.get("data") : Collections.emptyMap();
    }

    Map<String,Object> feature(String action)throws IOException{
        return commandResult(action,map());
    }

    void command(String action, Map<String,Object> params) throws IOException {
        commandResult(action,params);
    }
}
