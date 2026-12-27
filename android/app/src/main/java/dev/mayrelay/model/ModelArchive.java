package dev.mayrelay.model;

import static dev.mayrelay.model.SafeInput.*;
import android.content.Context;
import dev.mayrelay.model.vrm.VrmAvatar;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Archive names are labels only. Only the selected payload is expanded. */
final class ModelArchive {
    static final int MAX=512*MIB;
    private static ZipFile open(File file)throws IOException{
        try{return new ZipFile(file);}
        catch(ZipException|IllegalArgumentException badName){
            return new ZipFile(file,java.nio.charset.Charset.forName("Shift_JIS"));
        }
    }
    static void choose(List<ZipEntry> entries,String selected)throws IOException{
        require(entries.size()<=128,"complex");
        if(selected!=null){
            entries.removeIf(e->!e.getName().equals(selected));
            require(entries.size()==1,"zip_format");
            return;
        }
        if(entries.size()<2)return;
        // Select only a unique clean name with matching base variants in the same folder.
        Set<String> stems=new HashSet<>();
        for(ZipEntry e:entries){
            String name=e.getName().toLowerCase(Locale.ROOT);
            stems.add(name.substring(0,name.lastIndexOf('.')));
        }
        List<ZipEntry> primary=new ArrayList<>();
        for(ZipEntry e:entries){
            String name=e.getName().toLowerCase(Locale.ROOT);
            String stem=name.substring(0,name.lastIndexOf('.'));
            String base=stem.replaceFirst("[-_ .]+(base|basebody|bodybase|base[-_ ]body)$","");
            if(stem.equals(base)||!stems.contains(base))primary.add(e);
        }
        if(primary.size()==1){entries.clear();entries.addAll(primary);return;}
        List<String> paths=new ArrayList<>();
        for(ZipEntry e:entries)paths.add(e.getName());
        throw new Catalog.Candidates(paths);
    }
    static boolean unpack(Context app,File staged,boolean small,String selected)throws Exception{
        File output=null;
        try{
            try(ZipFile zip=open(staged)){
                require(zip.size()<=4096,"complex");
                List<ZipEntry> vrms=new ArrayList<>(),fbxs=new ArrayList<>(),images=new ArrayList<>();
                boolean pack=false;
                List<ZipEntry> unity=new ArrayList<>();
                byte[] embedded=null;
                var entries=zip.entries();
                while(entries.hasMoreElements()){
                    ZipEntry e=entries.nextElement();
                    String name=e.getName().toLowerCase(Locale.ROOT);
                    if(e.isDirectory()||name.startsWith("__macosx/")||name.contains("/._"))continue;
                    require(name.length()<=1024,"path");
                    if(name.equals("model.json"))pack=true;
                    if(name.endsWith(".unitypackage"))unity.add(e);
                    if(name.endsWith(".vrm"))vrms.add(e);
                    else if(name.endsWith(".fbx"))fbxs.add(e);
                    else if(name.matches(".*\\.(png|jpe?g)"))images.add(e);
                }
                if(!vrms.isEmpty())choose(vrms,selected);
                else if(!fbxs.isEmpty())choose(fbxs,selected);
                else if(!unity.isEmpty()&&!pack)choose(unity,selected);
                if(vrms.isEmpty()&&fbxs.isEmpty()&&!pack&&!unity.isEmpty()){
                    require(unity.size()==1,"zip_many");
                    ZipEntry entry=unity.get(0);
                    try(InputStream input=zip.getInputStream(entry)){embedded=UnityModel.read(input);}
                    String path=entry.getName();
                    fbxs.add(new ZipEntry(path.substring(0,path.lastIndexOf('.'))+".fbx"));
                    images.sort(Comparator.comparingInt(e->e.getName().toLowerCase(Locale.ROOT).contains("texture")?0:1));
                }
                if(vrms.isEmpty()&&fbxs.isEmpty()){
                    require(pack,"zip_format");
                    require(staged.length()<=SpritePack.MAX_FILE,"pack_size");
                    return false;
                }
                int cap=VrmAvatar.maxSize(small);
                require(staged.getParentFile().getUsableSpace()>cap+20L*MIB,"storage");
                output=File.createTempFile("stage-",".part",staged.getParentFile());
                try(FileOutputStream out=new FileOutputStream(output)){
                    if(!vrms.isEmpty()){
                        require(vrms.size()==1,"zip_many");
                        ZipEntry model=vrms.get(0);
                        require(model.getSize()>0&&model.getSize()<=cap,"vrm_size");
                        CRC32 crc=new CRC32();
                        try(InputStream input=zip.getInputStream(model)){
                            byte[] buf=new byte[32768];long remaining=model.getSize();
                            for(int n;(n=input.read(buf))!=-1;){
                                require(n>0&&n<=remaining,"zip_format");
                                remaining-=n;crc.update(buf,0,n);out.write(buf,0,n);
                            }
                            require(remaining==0&&crc.getValue()==model.getCrc(),"zip_format");
                        }
                    }else{
                        require(!small,"memory");
                        require(images.size()<=256,"complex");
                        images.add(0,fbxs.get(0));
                        FbxConverter.run(app,zip,images,out,cap,embedded);
                    }
                    out.getFD().sync();
                }
            }
            require(output.renameTo(staged),"storage");
            return true;
        }catch(ZipException e){throw new Invalid("zip_format");}
        finally{if(output!=null&&output.exists())output.delete();}
    }
}
