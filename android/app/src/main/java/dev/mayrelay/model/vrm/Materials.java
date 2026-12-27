package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Glb.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;

final class Materials {
    static final int OPAQUE=0,MASK=1,BLEND=2;
    static final class Image {
        final int start,size,width,height;
        int sample=1;
        boolean used;
        Image(Glb g,JSONObject obj,int cap)throws Invalid,JSONException{
            require(!obj.has("uri"),"external");
            var v=g.views[idx(obj,"bufferView",g.views.length)];
            require(v.stride==0&&v.length>=24&&v.length<=16*MIB,"texture");
            start=v.at;size=v.length;
            ByteBuffer b=ByteBuffer.wrap(g.bytes,start,size).slice().order(ByteOrder.BIG_ENDIAN);
            switch(obj.getString("mimeType")){
                case "image/png":
                    require(b.getLong(0)==0x89504e470d0a1a0aL&&b.getInt(8)==13&&b.getInt(12)==0x49484452,"texture");
                    width=b.getInt(16);height=b.getInt(20);break;
                case "image/jpeg":
                    require((b.getShort(0)&65535)==0xffd8,"texture");
                    int off=2,w=0,h=0;
                    while(off<=size-9){
                        require((b.get(off++)&255)==255,"texture");
                        while(off<size-8&&(b.get(off)&255)==255)off++;
                        int marker=b.get(off++)&255,bytes=b.getShort(off)&65535;
                        require(bytes>=2&&off+bytes<=size,"texture");
                        if(marker==192||marker==193||marker==194){
                            require(bytes>=8,"texture");h=b.getShort(off+3)&65535;w=b.getShort(off+5)&65535;break;
                        }
                        off+=bytes;
                    }
                    width=w;height=h;break;
                default:throw new Invalid("texture");
            }
            require(width>0&&height>0&&width<=4096&&height<=4096,"texture");
            while(Math.max(width,height)>cap*sample)sample*=2;
        }
        int pixels(){return ((width+sample-1)/sample)*((height+sample-1)/sample);}
    }
    static final class Paint {
        int image=-1,mode,wrapX=10497,wrapY=10497,texCoord;
        float[] color={1,1,1,1},scale={1,1},offset={0,0};
        float cutoff=.5f,sin,cos=1;
        boolean twoSided;
    }
    final Image[] images;
    final Paint[] paints;
    int decodedPixels;
    private static int wrap(JSONObject s,String axis)throws Invalid,JSONException{
        int value=opt(s,axis,10497,65535);
        require(value==33071||value==10497||value==33648,"sampler");return value;
    }
    static float gamma(float linear){
        return linear<=.0031308f?linear*12.92f:1.055f*(float)Math.pow(linear,1/2.4)-.055f;
    }
    Materials(Glb g,int limit,boolean small)throws Invalid,JSONException{
        var root=g.root;
        var imageArray=array(root,"images",96);
        images=new Image[imageArray.length()];
        int maxSide=Math.max(128,Math.min(limit,small?1024:4096));
        long budget=0;
        for(int i=0;i<images.length;i++){
            var im=images[i]=new Image(g,imageArray.getJSONObject(i),maxSide);
            budget+=(long)im.width*im.height;
            require(budget<=180_000_000,"memory");
        }
        var tex=array(root,"textures",128);
        var samplers=array(root,"samplers",128);
        for(int i=0;i<tex.length();i++){
            var t=tex.getJSONObject(i);idx(t,"source",images.length);
            if(t.has("sampler"))idx(t,"sampler",samplers.length());
        }
        JSONArray mats=array(root,"materials",128);
        paints=new Paint[mats.length()+1];
        paints[mats.length()]=new Paint();
        for(int i=0;i<mats.length();i++){
            JSONObject m=mats.getJSONObject(i);
            Paint p=paints[i]=new Paint();
            p.twoSided=m.optBoolean("doubleSided",false);
            p.mode=switch(m.optString("alphaMode","OPAQUE")){
                case "OPAQUE" -> OPAQUE;
                case "MASK" -> MASK;
                case "BLEND" -> BLEND;
                default -> throw new Invalid("material");
            };
            p.cutoff=number(m.optDouble("alphaCutoff",.5),1);
            require(p.cutoff>=0,"material");
            JSONObject pbr=m.optJSONObject("pbrMetallicRoughness");
            if(pbr==null)continue;
            p.color=vector(pbr,"baseColorFactor",1,1,1,1);
            for(int j=0;j<4;j++){
                require(p.color[j]>=0&&p.color[j]<=1,"material");
                if(j<3)p.color[j]=gamma(p.color[j]);
            }
            JSONObject info=pbr.optJSONObject("baseColorTexture");
            if(info==null)continue;
            var t=tex.getJSONObject(idx(info,"index",tex.length()));
            p.image=idx(t,"source",images.length);
            images[p.image].used=true;
            p.texCoord=opt(info,"texCoord",0,1);
            if(t.has("sampler")){
                JSONObject s=samplers.getJSONObject(idx(t,"sampler",samplers.length()));
                p.wrapX=wrap(s,"wrapS");p.wrapY=wrap(s,"wrapT");
            }
            var ex=info.optJSONObject("extensions");
            var transform=ex==null?null:ex.optJSONObject("KHR_texture_transform");
            if(transform!=null){
                p.scale=vector(transform,"scale",1,1);p.offset=vector(transform,"offset",0,0);
                float a=number(transform.optDouble("rotation",0),1000);
                p.sin=(float)Math.sin(a);p.cos=(float)Math.cos(a);
                p.texCoord=opt(transform,"texCoord",p.texCoord,1);
            }
        }
        // Reduce the largest referenced textures first. Embedded thumbnails and
        // normal/specular maps are not decoded by this renderer.
        int target=small?3_000_000:limit<=512?5_000_000:limit<=1024?9_500_000:limit>=4096?56_000_000:19_000_000;
        for(Image im:images)if(im.used)decodedPixels+=im.pixels();
        while(decodedPixels>target){
            Image big=null;
            for(Image im:images)if(im.used&&(big==null||im.pixels()>big.pixels()))big=im;
            require(big!=null&&big.sample<32,"memory");
            decodedPixels-=big.pixels();big.sample*=2;decodedPixels+=big.pixels();
        }
    }
}
