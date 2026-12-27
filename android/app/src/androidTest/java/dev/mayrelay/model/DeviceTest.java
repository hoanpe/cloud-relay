package dev.mayrelay.model;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Host runs adb shell am instrument -w dev.mayrelay.test/dev.mayrelay.model.DeviceTest.
 * No test runner dependency, camera, network, device file picker, or user avatar access. */
public final class DeviceTest extends Instrumentation {
    private int passed;
    private static final String TEST_DIR="testModels";
    private Bundle settings;
    @Override public void onCreate(Bundle args){
        super.onCreate(args);settings=args==null?new Bundle():args;start();
    }
    private void check(boolean value,String title){
        if(!value)throw new AssertionError(title);
        passed++;
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        int code=Activity.RESULT_OK;
        try{
            var context=getTargetContext();
            result.putInt("api",Build.VERSION.SDK_INT);
            result.putString("abi",Build.SUPPORTED_ABIS[0]);
            Catalog library=new Catalog(context,TEST_DIR);
            for(var i:library.list())if(!i.sample)library.remove(i);
            if("yes".equals(settings.getString("graphics"))){
                try(var gl=new DeviceGles()){
                    gl.verify(context,library,result,"yes".equals(settings.getString("thumbnail")),
                            "yes".equals(settings.getString("vrm1")));
                }
                check(result.getInt("gl_cosmic-bot")>0,"GLES sample pass");
                if("yes".equals(settings.getString("thumbnail"))){
                    result.putInt("checks",passed);finish(code,result);return;
                }
            }
            int initial=library.list().size();
            for(var original:library.list()){
                var thumbnail=library.thumbnail(original);
                check(thumbnail!=null&&thumbnail.getWidth()<=256,"sample thumbnail");
                thumbnail.recycle();
                Catalog.Loaded imported;
                try(InputStream input=context.getAssets().open(original.stem()+original.suffix())){
                    imported=library.add(input,1024);
                }
                imported.avatar.close();
                var item=imported.item;
                check(!item.sample&&original.three==item.three,"type");
                check(item.original.equals(original.original),"name");
                check(library.list().size()==initial+1,"added");
                library.select(item);
                library.rename(item,"Mây · テスト");
                Scene s=imported.scene;
                s.offsetX=.3f;s.color=0xff07c121;s.distance=1.25f;s.effects=false;
                library.save(item,s);
                library=new Catalog(context,TEST_DIR);
                check(item.id.equals(library.active()),"active");
                check(library.name(item).equals("Mây · テスト"),"rename");
                var reopened=library.open(item,512);
                check(reopened.scene.offsetX==.3f&&reopened.scene.distance==1.25f&&
                        reopened.scene.color==0xff07c121&&!reopened.scene.effects,"scene");
                check(library.scene(original).offsetX==0,"separate preferences");
                reopened.avatar.close();
                library.remove(item);
                check(library.list().size()==initial,"removed");
                check(library.active().equals(Catalog.SUONG.id),"fallback");
                try{library.remove(original);throw new AssertionError("packaged asset");}
                catch(SafeInput.Invalid e){check("sample".equals(e.code),"protected");}
            }
            try(var bytes=new ByteArrayOutputStream()){
                try(var zip=new java.util.zip.ZipOutputStream(bytes);
                    var input=context.getAssets().open(Catalog.COSMIC.stem()+".vrm")){
                    zip.putNextEntry(new java.util.zip.ZipEntry("avatar/model.vrm"));
                    byte[] block=new byte[8192];
                    for(int n;(n=input.read(block))!=-1;)zip.write(block,0,n);
                    zip.closeEntry();
                }
                var loaded=library.add(new ByteArrayInputStream(bytes.toByteArray()),512);
                loaded.avatar.close();
                check(loaded.item.three,"nested VRM in ZIP");
                library.remove(loaded.item);
            }
            for(byte[] bad:new byte[][]{
                    new byte[0],new byte[]{80,75,3,4,0,0,0,23},new byte[]{103,108,84,70,2,0,0,0},
                    "<script>bad()</script>".getBytes(StandardCharsets.UTF_8)}){
                try{library.add(new ByteArrayInputStream(bad),1024);throw new AssertionError("corrupt file");}
                catch(IOException e){check(library.list().size()==initial,"clean rollback");}
            }
            try(var bytes=new ByteArrayOutputStream()){
                try(var zip=new java.util.zip.ZipOutputStream(bytes)){
                    for(String name:new String[]{"one.vrm","two.vrm"}){
                        zip.putNextEntry(new java.util.zip.ZipEntry(name));
                        zip.write(1);zip.closeEntry();
                    }
                }
                try{library.add(new ByteArrayInputStream(bytes.toByteArray()),512);throw new AssertionError("ambiguous archive");}
                catch(Catalog.Candidates e){check(e.paths.size()==2,"multiple candidates");}
            }
            for(String suffix:new String[]{"-base","_Base"," Base Body",".basebody"}){
                var pair=new java.util.ArrayList<java.util.zip.ZipEntry>();
                pair.add(new java.util.zip.ZipEntry("folder/model"+suffix+".fbx"));
                pair.add(new java.util.zip.ZipEntry("folder/model.fbx"));
                ModelArchive.choose(pair,null);
                check(pair.size()==1&&pair.get(0).getName().equals("folder/model.fbx"),"full avatar");
            }
            var options=new java.util.ArrayList<java.util.zip.ZipEntry>();
            options.add(new java.util.zip.ZipEntry("a.vrm"));options.add(new java.util.zip.ZipEntry("b.vrm"));
            ModelArchive.choose(options,"b.vrm");
            check(options.size()==1&&options.get(0).getName().equals("b.vrm"),"selected entry");
            var pending=context.getDir(TEST_DIR,0).list((dir,name)->name.endsWith(".part"));
            check(pending!=null&&pending.length==0,"no staging files");
        }catch(Throwable e){
            code=Activity.RESULT_CANCELED;
            result.putString("failed",android.util.Log.getStackTraceString(e));
        }
        result.putInt("checks",passed);
        finish(code,result);
    }
}
