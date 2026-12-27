package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Strictly local glTF 2 binary. Accessors point into one size-limited byte array.
 * Offset arithmetic uses long before narrowing. Sparse accessors stay sparse. */
final class Glb {
    private static final int MAGIC=0x46546c67, JSON=0x4e4f534a, BIN=0x004e4942;
    static final int U8=5121,U16=5123,U32=5125,F32=5126;
    static final JSONArray EMPTY=new JSONArray();
    private static final Set<String> ALLOWED=Set.of("VRM","VRMC_vrm","VRMC_springBone","VRMC_materials_mtoon",
            "KHR_texture_transform","KHR_materials_unlit","KHR_materials_emissive_strength");
    final JSONObject root,extensions,vrm;
    final boolean legacy;
    final String title;
    final byte[] bytes;
    final ByteBuffer data;
    final View[] views;
    final Access[] accessors;
    private int sparseBudget=1_500_000;

    static JSONArray array(JSONObject obj,String key,int max)throws JSONException,Invalid{
        if(!obj.has(key))return EMPTY;
        JSONArray a=obj.getJSONArray(key);
        require(a.length()<=max,"complex");
        return a;
    }
    static int whole(Object value,int max)throws Invalid{
        require(value instanceof Number,"index");
        double x=((Number)value).doubleValue();
        require(x>=0&&x==Math.rint(x)&&x<=max,"index");
        return (int)x;
    }
    static int idx(JSONObject o,String key,int n)throws JSONException,Invalid{return whole(o.get(key),n-1);}
    static int idx(JSONArray a,int i,int n)throws JSONException,Invalid{return whole(a.get(i),n-1);}
    static int opt(JSONObject o,String key,int fallback,int max)throws JSONException,Invalid{
        return o.has(key)?whole(o.get(key),max):fallback;
    }
    static float number(double v,float limit)throws Invalid{
        require(Double.isFinite(v)&&Math.abs(v)<=limit,"number");return (float)v;
    }
    static float[] vector(JSONObject obj,String key,float... fallback)throws JSONException,Invalid{
        if(!obj.has(key))return fallback;
        var a=obj.getJSONArray(key);
        require(a.length()==fallback.length,"vector");
        for(int i=0;i<fallback.length;i++)fallback[i]=number(a.getDouble(i),10000);
        return fallback;
    }
    private static void fill(InputStream in,byte[] b,int at)throws IOException{
        while(at<b.length){
            int n=in.read(b,at,b.length-at);
            require(n>0,"truncated");at+=n;
        }
    }
    Glb(InputStream in,int maxBytes)throws JSONException,IOException{
        byte[] header=new byte[20];
        fill(in,header,0);
        var h=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        require(h.getInt()==MAGIC&&h.getInt()==2,"format");
        int total=h.getInt(),jlen=h.getInt();
        require(total>=32&&total%4==0&&total<=maxBytes,"size");
        require(jlen>0&&jlen%4==0&&jlen<=3*MIB&&jlen<=total-28&&h.getInt()==JSON,"json");
        bytes=new byte[total];
        System.arraycopy(header,0,bytes,0,20);
        fill(in,bytes,20);require(in.read()==-1,"size");
        data=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int start=28+jlen,chunk=total-start;
        require(data.getInt(start-8)==chunk&&data.getInt(start-4)==BIN,"buffer");
        root=json(bytes,20,jlen,3*MIB);
        require("2.0".equals(root.getJSONObject("asset").getString("version")),"format");
        JSONArray required=array(root,"extensionsRequired",24);
        for(int i=0;i<required.length();i++)require(ALLOWED.contains(required.getString(i)),"extension");
        extensions=root.getJSONObject("extensions");
        legacy=extensions.has("VRM");
        require(legacy!=extensions.has("VRMC_vrm"),"vrm");
        vrm=extensions.getJSONObject(legacy?"VRM":"VRMC_vrm");
        String version=vrm.optString("specVersion",legacy?"0.0":"");
        require(legacy?version.startsWith("0."):"1.0".equals(version),"version");
        JSONObject meta=vrm.getJSONObject("meta");
        title=title(meta.optString(legacy?"title":"name","VRM"));
        JSONArray buffers=array(root,"buffers",1);require(buffers.length()==1,"buffer");
        JSONObject buffer=buffers.getJSONObject(0);
        require(!buffer.has("uri"),"external");
        int declared=whole(buffer.get("byteLength"),chunk);
        require(chunk-declared<4&&declared>0,"buffer");
        JSONArray v=array(root,"bufferViews",8192);
        views=new View[v.length()];
        for(int i=0;i<v.length();i++){
            var o=v.getJSONObject(i);
            require(idx(o,"buffer",1)==0&&!o.has("extensions"),"extension");
            int offset=opt(o,"byteOffset",0,declared);
            int length=whole(o.get("byteLength"),declared-offset);
            int stride=opt(o,"byteStride",0,252);
            require(length>0&&stride%4==0,"buffer");
            views[i]=new View(start+offset,length,stride);
        }
        JSONArray a=array(root,"accessors",4096);
        accessors=new Access[a.length()];
        for(int i=0;i<a.length();i++)accessors[i]=new Access(a.getJSONObject(i));
    }

    static final class View {
        final int at,length,stride;
        View(int at,int length,int stride){this.at=at;this.length=length;this.stride=stride;}
        int address(int offset,int count,int unit,int align)throws Invalid{
            int step=stride==0?unit:stride;
            require(step>=unit&&step%align==0&&(at+offset)%align==0&&offset>=0&&count>0
                    &&offset+(long)(count-1)*step+unit<=length,"bounds");
            return at+offset;
        }
    }
    Access attr(JSONObject o,String key,int n,int expected)throws JSONException,Invalid{
        Access a=accessors[idx(o,key,accessors.length)];
        require(a.width==n&&(expected<0||expected==a.count),"attribute");
        return a;
    }
    int unsigned(int p,int type)throws Invalid{
        if(type==U8)return data.get(p)&255;
        if(type==U16)return data.getShort(p)&65535;
        int value=data.getInt(p);
        require(type==U32&&value>=0,"index");
        return value;
    }
    static int bytes(int t)throws Invalid{
        return switch(t){
            case 5120,U8 -> 1;
            case 5122,U16 -> 2;
            case U32,F32 -> 4;
            default -> throw new Invalid("component");
        };
    }
    final class Access {
        final int type,width,count,component,base,stride;
        final boolean normalized;
        int sparseAt,sparseCount,sparseType,sparseSize,sparseValues;
        Access(JSONObject a)throws JSONException,Invalid{
            type=whole(a.get("componentType"),F32);component=bytes(type);
            width=switch(a.getString("type")){
                case "SCALAR" -> 1;
                case "VEC2" -> 2;
                case "VEC3" -> 3;
                case "VEC4" -> 4;
                case "MAT4" -> 16;
                default -> throw new Invalid("component");
            };
            int element=component*width;
            count=whole(a.get("count"),900000);
            require(count>0,"attribute");
            normalized=a.optBoolean("normalized",false);
            require(!normalized||(type!=U32&&type!=F32),"attribute");
            if(a.has("bufferView")){
                View v=views[idx(a,"bufferView",views.length)];
                base=v.address(opt(a,"byteOffset",0,v.length),count,element,component);
                stride=v.stride==0?element:v.stride;
            }else{
                require(!a.has("byteOffset"),"bounds");base=-1;stride=0;
            }
            if(a.has("sparse")){
                JSONObject s=a.getJSONObject("sparse"),is=s.getJSONObject("indices"),vs=s.getJSONObject("values");
                sparseCount=whole(s.get("count"),count);
                sparseBudget-=sparseCount;
                require(sparseBudget>=0&&sparseCount>0,"complex");
                sparseType=whole(is.get("componentType"),U32);sparseSize=bytes(sparseType);
                require(sparseType==U8||sparseType==U16||sparseType==U32,"component");
                View ii=views[idx(is,"bufferView",views.length)],vv=views[idx(vs,"bufferView",views.length)];
                require(ii.stride==0&&vv.stride==0,"bounds");
                sparseAt=ii.address(opt(is,"byteOffset",0,ii.length),sparseCount,sparseSize,sparseSize);
                sparseValues=vv.address(opt(vs,"byteOffset",0,vv.length),sparseCount,element,component);
                int prev=-1;
                for(int i=0;i<sparseCount;i++){
                    int k=unsigned(sparseAt+i*sparseSize,sparseType);
                    require(k>prev&&k<count,"sparse");prev=k;
                }
            }
        }
        int pos(int i)throws Invalid{
            require(i>=0&&i<count,"index");
            int lo=0,hi=sparseCount-1;
            while(lo<=hi){
                int mid=(lo+hi)>>>1;
                int j=unsigned(sparseAt+mid*sparseSize,sparseType);
                if(j==i)return sparseValues+mid*component*width;
                if(j<i)lo=mid+1;else hi=mid-1;
            }
            return base==-1?-1:base+stride*i;
        }
        int index(int i)throws Invalid{
            int p=pos(i);
            return p<0?0:unsigned(p,type);
        }
        float f(int i,int col)throws Invalid{
            int p=pos(i);
            if(p<0)return 0;
            p+=component*col;
            return switch(type){
                case F32 -> number(data.getFloat(p),100000);
                case 5120 -> normalized?Math.max(-1,data.get(p)/127f):data.get(p);
                case U8 -> (data.get(p)&255)/(normalized?255f:1);
                case 5122 -> normalized?Math.max(-1,data.getShort(p)/32767f):data.getShort(p);
                case U16 -> (data.getShort(p)&65535)/(normalized?65535f:1);
                default -> throw new Invalid("component");
            };
        }
    }
}
