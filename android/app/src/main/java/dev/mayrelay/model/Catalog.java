package dev.mayrelay.model;

import android.app.ActivityManager;
import dev.mayrelay.model.vrm.VrmAvatar;
import org.json.JSONArray;
import java.nio.charset.StandardCharsets;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;

import static dev.mayrelay.model.SafeInput.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Internal app storage only. User text is never used as a path. One worker
 * serializes model imports, opening, deletion and thumbnail writes.
 */
public final class Catalog {
    public static final Item SUONG=new Item("suong","Sương",false,true);
    public static final Item NANG=new Item("nang","Nắng",false,true);
    public static final Item HAIR_F=new Item("hair-female","HairSample_Female",true,true);
    public static final Item HAIR_M=new Item("hair-male","HairSample_Male",true,true);
    public static final Item COSMIC=new Item("cosmic-bot","Cosmic Bot",true,true);
    private static final Item[] SAMPLES={SUONG,NANG,HAIR_F,HAIR_M,COSMIC};
    private static final Pattern ENTRY=Pattern.compile("[0-9a-f]{32}\\.(vstage|vrm)");
    public static final class Item {
        public final String id,original;
        public final boolean three,sample;
        private Item(String id,String name,boolean three,boolean sample){
            this.id=id;original=name;this.three=three;this.sample=sample;
        }
        String stem(){return (three?"3d/":"2d/")+id;}
        String suffix(){return three?".vrm":".vstage";}
        public String type(){return three?"3D":"2D";}
    }
    public static final class Loaded {
        public final Item item;
        public final Avatar avatar;
        public final Scene scene;
        private Loaded(Item item,Avatar avatar,Scene scene){
            this.item=item;this.avatar=avatar;this.scene=scene;
        }
    }
    private final Context context;
    private final File dir;
    private final SharedPreferences prefs;
    private final boolean small;
    public Catalog(Context c){this(c,"models");}
    // A separate directory allows instrumentation to test imports without touching the real library.
    Catalog(Context c,String namespace){
        context=c.getApplicationContext();
        dir=context.getDir(namespace,Context.MODE_PRIVATE);
        prefs=context.getSharedPreferences(namespace,Context.MODE_PRIVATE);
        small=context.getSystemService(ActivityManager.class).isLowRamDevice()
                ||Runtime.getRuntime().maxMemory()<=160L*MIB;
        File[] stale=dir.listFiles(f->f.getName().matches("stage-[0-9]+\\.part"));
        if(stale!=null)for(File f:stale)if(f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
    }
    public String name(Item item){return prefs.getString(item.id+".name",item.original);}
    public void rename(Item item,String value)throws Invalid{
        prefs.edit().putString(item.id+".name",title(value)).apply();
    }
    public String active(){return prefs.getString("active",SUONG.id);}
    public void select(Item i){prefs.edit().putString("active",i.id).apply();}
    private File file(Item i){return new File(dir,i.id+i.suffix());}
    private File thumb(Item i){return new File(dir,i.id+".png");}
    public List<Item> list(){
        List<Item> result=new ArrayList<>(Arrays.asList(SAMPLES));
        String[] files=dir.list((folder,name)->ENTRY.matcher(name).matches());
        if(files==null)return result;
        Arrays.sort(files);
        for(String f:files){
            String id=f.substring(0,32);
            result.add(new Item(id,prefs.getString(id+".original","Avatar"),f.endsWith(".vrm"),false));
        }
        return result;
    }
    public void remove(Item i)throws IOException{
        require(!i.sample,"sample");
        require(file(i).delete(),"storage");
        new AtomicFile(thumb(i)).delete();
        var edit=prefs.edit();
        for(String key:prefs.getAll().keySet())if(key.startsWith(i.id+"."))edit.remove(key);
        if(active().equals(i.id))edit.remove("active");
        edit.apply();
    }
    public void save(Item i,Scene s){
        String k=i.id+".";
        prefs.edit().putFloat(k+"size",s.size).putFloat(k+"x",s.offsetX).putFloat(k+"y",s.offsetY)
                .putFloat(k+"pan",s.pan).putFloat(k+"tilt",s.tilt).putFloat(k+"distance",s.distance)
                .putFloat(k+"light",s.light).putFloat(k+"lightX",s.lightX)
                .putBoolean(k+"fullBody",s.fullBody).putInt(k+"color",s.color).putBoolean(k+"effects",s.effects).apply();
    }
    public Scene scene(Item i){
        Scene s=new Scene();
        String k=i.id+".";
        s.fullBody=prefs.getBoolean(k+"fullBody",i.three&&!i.sample&&!prefs.contains(k+"size"));
        s.size=prefs.getFloat(k+"size",s.size);
        s.offsetX=prefs.getFloat(k+"x",0);s.offsetY=prefs.getFloat(k+"y",0);
        s.pan=prefs.getFloat(k+"pan",0);s.tilt=prefs.getFloat(k+"tilt",0);
        s.distance=prefs.getFloat(k+"distance",s.distance);
        s.light=prefs.getFloat(k+"light",s.light);s.lightX=prefs.getFloat(k+"lightX",s.lightX);
        s.color=prefs.getInt(k+"color",s.color);s.effects=prefs.getBoolean(k+"effects",s.effects);
        return s;
    }
    private Bitmap embedded(Item item)throws Exception{
        JSONArray sources;
        try(var input=context.getAssets().open("3d/sources.json")){
            sources=new JSONArray(new String(read(input,8192),StandardCharsets.UTF_8));
        }
        for(int i=0;i<sources.length();i++){
            var entry=sources.getJSONObject(i);
            if(!entry.getString("id").equals(item.id))continue;
            try(var in=context.getAssets().open(item.stem()+item.suffix())){
                long start=entry.getLong("thumbnailOffset");
                require(in.skip(start)==start,"thumbnail");
                var o=new BitmapFactory.Options();o.inScaled=false;o.inSampleSize=8;
                // AssetInputStream has a native fast path that may reopen at offset zero.
                // A wrapper preserves the embedded image position in the GLB.
                return BitmapFactory.decodeStream(new BufferedInputStream(in,32768),null,o);
            }
        }
        return null;
    }
    public Bitmap thumbnail(Item i){
        if(i.sample&&i.three&&i!=COSMIC)try{return embedded(i);}catch(Exception|OutOfMemoryError e){return null;}
        try(InputStream in=i.sample?context.getAssets().open(i.stem()+".png"):new AtomicFile(thumb(i)).openRead()){
            BitmapFactory.Options o=new BitmapFactory.Options();o.inScaled=false;
            o.inSampleSize=i.sample&&i!=COSMIC?2:1;
            return BitmapFactory.decodeStream(in,null,o);
        }catch(Exception|OutOfMemoryError e){return null;}
    }
    public void writePreview(Item i,Bitmap image)throws IOException{
        if(i.sample||!file(i).exists())return;
        AtomicFile out=new AtomicFile(thumb(i));
        FileOutputStream stream=out.startWrite();
        try{
            require(image.compress(Bitmap.CompressFormat.PNG,100,stream),"storage");
            out.finishWrite(stream);
        }catch(Exception e){out.failWrite(stream);throw e;}
    }
    private Loaded decode(Item i,InputStream in,int textureLimit,boolean importing)throws Exception{
        if(i.three){
            VrmAvatar vrm=new VrmAvatar(in,textureLimit,small);
            if(importing)i=new Item(i.id,vrm.name,true,false);
            return new Loaded(i,vrm,scene(i));
        }
        var pack=SpritePack.load(in,small?6_000_000L:14_000_000L);
        if(importing)i=new Item(i.id,pack.name,false,false);
        return new Loaded(i,new SpriteAvatar(pack,textureLimit),scene(i));
    }
    public Loaded open(Item i,int textureLimit)throws Exception{
        try(InputStream in=i.sample?context.getAssets().open(i.stem()+i.suffix()):new FileInputStream(file(i))){
            return decode(i,in,textureLimit,false);
        }
    }
    /** Sniff the data, copy at most the file budget, validate and decode before atomic publication. */
    public static final class Candidates extends IOException {
        public final List<String> paths;
        Candidates(List<String> paths){super("zip_many");this.paths=List.copyOf(paths);}
    }
    public Loaded add(InputStream source,int textureLimit)throws Exception{
        return add(source,textureLimit,null);
    }
    public Loaded add(InputStream source,int textureLimit,String selected)throws Exception{
        require(source!=null,"read");
        require(list().size()-SAMPLES.length<64,"library");
        require(dir.getUsableSpace()>20L*MIB,"storage");
        File staged=File.createTempFile("stage-",".part",dir);
        Loaded next=null;
        try{
            boolean three;
            try(BufferedInputStream in=new BufferedInputStream(source);
                FileOutputStream out=new FileOutputStream(staged)){
                in.mark(8);
                int a=in.read(),b=in.read(),c=in.read(),d=in.read();
                in.reset();
                three=a=='g'&&b=='l'&&c=='T'&&d=='F';
                require(three||(a=='P'&&b=='K'&&c==3&&d==4),"format");
                int budget=three?VrmAvatar.maxSize(small):ModelArchive.MAX;
                long space=dir.getUsableSpace()-20L*MIB;
                byte[] buffer=new byte[32768];
                for(int n;(n=in.read(buffer))!=-1;){
                    require(n>0&&n<=budget,three?"vrm_size":"zip_size");
                    space-=n;require(space>=0,"storage");
                    budget-=n;
                    out.write(buffer,0,n);
                }
                out.getFD().sync();
            }
            if(!three)three=ModelArchive.unpack(context,staged,small,selected);
            String id=UUID.randomUUID().toString().replace("-","");
            try(InputStream in=new FileInputStream(staged)){
                next=decode(new Item(id,"",three,false),in,textureLimit,true);
            }
            require(!file(next.item).exists()&&staged.renameTo(file(next.item)),"storage");
            prefs.edit().putString(id+".original",next.item.original).apply();
            return next;
        }catch(Exception|OutOfMemoryError e){
            if(next!=null)next.avatar.close();
            throw e;
        }finally{if(staged.exists())staged.delete();}
    }
}
