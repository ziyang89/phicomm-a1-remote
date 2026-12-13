package home.air.a1;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** MessagePack subset used by the OpenIoT A1 HTTP API. No reflection or object deserialization. */
final class Pack {
    static Map<String,Object> map(Object... pairs) {
        Map<String,Object> m = new LinkedHashMap<>();
        for (int i=0; i<pairs.length; i+=2) m.put((String)pairs[i],pairs[i+1]);
        return m;
    }

    static byte[] encode(Map<String,Object> value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        write(new DataOutputStream(bytes), value);
        return bytes.toByteArray();
    }

    private static void write(DataOutputStream out, Object v) throws IOException {
        if (v instanceof Map) {
            Map<?,?> m=(Map<?,?>)v;
            if (m.size()>65535) throw new IOException("参数过多");
            if(m.size()<=15)out.writeByte(0x80|m.size());else{out.writeByte(0xde);out.writeShort(m.size());}
            for (Map.Entry<?,?> e: m.entrySet()) { write(out,e.getKey()); write(out,e.getValue()); }
        } else if (v instanceof List) {
            List<?> list=(List<?>)v;
            if(list.size()>65535) throw new IOException("列表过长");
            if(list.size()<=15)out.writeByte(0x90|list.size());else{out.writeByte(0xdc);out.writeShort(list.size());}
            for(Object item:list) write(out,item);
        } else if (v instanceof Long) {
            long n=(Long)v;
            if(n>=0&&n<128)out.writeByte((int)n);else if(n>=0&&n<=0xffffffffL){out.writeByte(0xce);out.writeInt((int)n);}else{out.writeByte(0xd3);out.writeLong(n);}
        } else if (v instanceof Double || v instanceof Float) {
            out.writeByte(0xcb);out.writeDouble(((Number)v).doubleValue());
        } else if (v instanceof String) {
            byte[] str=((String)v).getBytes(StandardCharsets.UTF_8);
            if (str.length<32) out.writeByte(0xa0 | str.length);
            else if (str.length<=255) { out.writeByte(0xd9); out.writeByte(str.length); }
            else throw new IOException("文本过长");
            out.write(str);
        } else if (v instanceof Boolean) out.writeByte((Boolean)v ? 0xc3 : 0xc2);
        else if (v instanceof Integer || v instanceof Short || v instanceof Byte) {
            int n=((Number)v).intValue();
            if (n>=-32 && n<128) out.writeByte(n);
            else if(n>=0 && n<=255){out.writeByte(0xcc);out.writeByte(n);}
            else if(n>=0 && n<=65535){out.writeByte(0xcd);out.writeShort(n);}
            else if(n>=0){out.writeByte(0xce);out.writeInt(n);}
            else { out.writeByte(0xd2); out.writeInt(n); }
        } else throw new IOException("参数格式错误");
    }

    @SuppressWarnings("unchecked")
    static Map<String,Object> decode(byte[] data) throws IOException {
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
        Object root=read(in,0);
        if (!(root instanceof Map) || in.available()!=0) throw new IOException("设备返回格式异常");
        return (Map<String,Object>)root;
    }

    private static Object read(DataInputStream in,int depth) throws IOException {
        if (depth>12) throw new IOException("数据层数过多");
        int tag=in.readUnsignedByte();
        if (tag<128) return tag;
        if (tag>=224) return tag-256;
        int len;
        switch (tag) {
            case 0xc0: return null;
            case 0xc2: return false;
            case 0xc3: return true;
            case 0xca: return in.readFloat();
            case 0xcb: return in.readDouble();
            case 0xcc: return in.readUnsignedByte();
            case 0xcd: return in.readUnsignedShort();
            case 0xce: return in.readInt() & 0xffffffffL;
            case 0xcf: case 0xd3: return in.readLong();
            case 0xd0: return in.readByte();
            case 0xd1: return in.readShort();
            case 0xd2: return in.readInt();
            case 0xc4: case 0xd9: len=in.readUnsignedByte(); break;
            case 0xc5: case 0xda: case 0xdc: case 0xde: len=in.readUnsignedShort(); break;
            case 0xc6: case 0xdb: case 0xdd: case 0xdf: len=in.readInt(); break;
            default:
                if (tag>=0xc0) throw new IOException("无法识别设备数据");
                len=tag>=0xa0 ? tag&31 : tag&15;
        }
        if (len<0 || len>in.available()) throw new IOException("设备数据不完整");
        if ((tag>=0x80 && tag<0x90) || tag==0xde || tag==0xdf) {
            Map<String,Object> m=new HashMap<>();
            for(int i=0;i<len;i++) {
                Object key=read(in,depth+1);
                if (!(key instanceof String)) throw new IOException("无法识别设备字段");
                m.put((String)key,read(in,depth+1));
            }
            return m;
        }
        if ((tag>=0x90 && tag<0xa0) || tag==0xdc || tag==0xdd) {
            List<Object> list=new ArrayList<>();
            for(int i=0;i<len;i++) list.add(read(in,depth+1));
            return list;
        }
        byte[] s=new byte[len]; in.readFully(s);
        if (tag>=0xc4 && tag<=0xc6) return s;
        return new String(s,StandardCharsets.UTF_8);
    }
}
