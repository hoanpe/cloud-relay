package dev.mayrelay.model;

import static dev.mayrelay.model.SafeInput.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A ZIP is never unpacked to disk. Paths, duplicates, sizes and decode budgets are bounded. */
public final class SpritePack {
    public static final int MAX_FILE=16*MIB;
    private static final Set<String> GROUPS=Set.of("body","head","backHair","hair","pendant","face",
            "brow","eyeL","eyeR","pupilL","pupilR","mouth");
    private static final Set<String> STATES=Set.of("always","openL","openR","blinkL","blinkR",
            "neutral","talk","smile","blush");
    public static final class Layer {
        public final String group,when,key;
        public final int x,y,width,height;
        byte[] png;
        Layer(JSONObject json,Map<String,byte[]> images,int w,int h)throws IOException,JSONException{
            group=json.getString("group");when=json.optString("when","always");
            require(GROUPS.contains(group)&&STATES.contains(when),"layer");
            key=json.getString("file");
            png=images.get(key);
            require(png!=null,"missing");
            JSONArray rect=json.getJSONArray("rect");require(rect.length()==4,"layer");
            x=rect.getInt(0);y=rect.getInt(1);
            width=positiveInt(rect,2,2048);height=positiveInt(rect,3,2048);
            require(x>=0&&y>=0&&(long)x+width<=w&&(long)y+height<=h,"layer");
            png(png,width,height);
        }
    }
    public final String name;
    public final Layer[] layers;
    public final int width,height;
    public final float pivotX,pivotY;
    public final long pixels;
    private SpritePack(JSONObject doc,Map<String,byte[]> files,long maxPixels)throws JSONException,IOException{
        require("mayrelay.sprite/1".equals(doc.getString("format")),"format");
        name=title(doc.getString("name"));
        JSONArray size=doc.getJSONArray("size");
        width=positiveInt(size,0,2048);height=positiveInt(size,1,2048);
        JSONArray pivot=doc.getJSONArray("pivot");
        pivotX=(float)pivot.getDouble(0);pivotY=(float)pivot.getDouble(1);
        require(pivotX>=0&&pivotX<=width&&pivotY>=0&&pivotY<=height,"layer");
        JSONArray entries=doc.getJSONArray("layers");
        require(entries.length()>0&&entries.length()<=48,"complex");
        layers=new Layer[entries.length()];
        Set<String> used=new HashSet<>();
        long count=0;
        for(int i=0;i<layers.length;i++){
            Layer layer=new Layer(entries.getJSONObject(i),files,width,height);
            count+=(long)layer.width*layer.height;
            require(count<=maxPixels,"memory");
            used.add(layer.key);
            layers[i]=layer;
        }
        pixels=count;
        require(used.size()==files.size(),"extra");
    }
    public static SpritePack load(InputStream input,long maxPixels)throws IOException,JSONException {
        Map<String,byte[]> images=new HashMap<>();
        int remaining=24*MIB;
        try(ZipInputStream stream=new ZipInputStream(input)){
            ZipEntry entry;
            while((entry=stream.getNextEntry())!=null){
                String key=entry.getName();
                boolean manifest=key.equals("model.json");
                require(!entry.isDirectory() && (manifest||key.matches("[a-zA-Z0-9_-]{1,64}\\.png")),"path");
                require(!images.containsKey(key)&&images.size()<49,"duplicate");
                int limit=Math.min(remaining,manifest?65536:8*MIB);
                require(entry.getSize()<=limit,"size");
                byte[] bytes=read(stream,limit);
                require(bytes.length>0,"empty");
                images.put(key,bytes);
                remaining-=bytes.length;
                stream.closeEntry();
            }
        }
        byte[] manifest=images.remove("model.json");
        require(manifest!=null,"missing");
        return new SpritePack(json(manifest,0,manifest.length,65536),images,maxPixels);
    }
}
