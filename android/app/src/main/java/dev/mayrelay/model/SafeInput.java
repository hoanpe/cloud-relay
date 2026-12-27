package dev.mayrelay.model;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.json.JSONObject;
import org.json.JSONException;

public final class SafeInput {
    private SafeInput() {}
    public static final int MIB=1024*1024;
    public static final class Invalid extends IOException {
        public final String code;
        public Invalid(String code) {super(code);this.code=code;}
    }
    public static void require(boolean condition,String code)throws Invalid{
        if(!condition)throw new Invalid(code);
    }
    public static byte[] read(InputStream in,int limit)throws IOException{
        require(limit>0,"size");
        ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(8192,limit));
        byte[] chunk=new byte[16384];
        for(int n;(n=in.read(chunk))!=-1;){
            require(n>0 && n<=limit-out.size(),"size");
            out.write(chunk,0,n);
        }
        return out.toByteArray();
    }
    public static JSONObject json(byte[] data,int start,int length,int maximum)throws IOException,JSONException{
        require(start>=0 && length>1 && length<=maximum && (long)start+length<=data.length,"json");
        String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data,start,length)).toString().trim();
        require(text.startsWith("{") && text.endsWith("}"),"json");
        int depth=0,tokens=0;
        boolean quoted=false,escape=false;
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);
            if(escape){escape=false;continue;}
            if(quoted && ch=='\\'){escape=true;continue;}
            if(ch=='"'){quoted=!quoted;continue;}
            if(quoted)continue;
            // Require strict quoted strings, no comments or single-quoted alternatives.
            if(ch=='\'' || ch=='/' || ch=='#')throw new Invalid("json");
            if(ch=='{'||ch=='['){require(++depth<=40,"depth");tokens++;}
            if(ch=='}'||ch==']')require(--depth>=0 && (depth!=0 || i==text.length()-1),"json");
            if(ch==':'||ch==',')tokens++;
            if(tokens>250000)throw new Invalid("complex");
        }
        require(depth==0&&!quoted,"json");
        return new JSONObject(text);
    }
    public static int positiveInt(org.json.JSONArray a,int index,int cap)throws JSONException,Invalid{
        double v=a.getDouble(index);
        require(v==Math.rint(v)&&v>=1&&v<=cap,"size");
        return (int)v;
    }
    public static String title(String text)throws Invalid {
        String trimmed=text.trim();
        require(!trimmed.isEmpty()&&trimmed.codePointCount(0,trimmed.length())<=48,"name");
        for(int i=0;i<trimmed.length();i++){
            int c=trimmed.charAt(i);
            require(!Character.isISOControl(c) && Character.getType(c)!=Character.FORMAT,"name");
        }
        return trimmed;
    }
    static int pngLength(byte[] bytes,int offset) {
        return (bytes[offset]&255)<<24 | (bytes[offset+1]&255)<<16 |
                (bytes[offset+2]&255)<<8 | (bytes[offset+3]&255);
    }
    public static void png(byte[] blob,int width,int height)throws Invalid{
        require(blob.length>=33 && pngLength(blob,0)==0x89504e47 && pngLength(blob,4)==0x0d0a1a0a
                && pngLength(blob,8)==13 && pngLength(blob,12)==0x49484452
                && pngLength(blob,16)==width && pngLength(blob,20)==height,"texture");
    }
}
