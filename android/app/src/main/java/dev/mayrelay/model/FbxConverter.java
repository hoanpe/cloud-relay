package dev.mayrelay.model;

import static dev.mayrelay.model.SafeInput.*;
import android.content.Context;
import android.os.*;
import android.util.Base64;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import java.util.concurrent.*;
import org.json.JSONArray;

/** Offline renderer. No JavaScript bridge, file access or remote requests. */
final class FbxConverter extends WebViewClient {
    private static final String ROOT="https://may-import.invalid/";
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Context app;
    private final ZipFile zip;
    private final List<ZipEntry> files;
    private final String names;
    private WebView view;
    private volatile boolean failed;
    private byte[] embedded;
    private int remaining=96*MIB,largeImages=5;
    private byte[] compact(ZipEntry entry)throws IOException{
        require(largeImages-->0&&entry.getSize()<=72L*MIB,"texture");
        android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=zip.getInputStream(entry)){
            android.graphics.BitmapFactory.decodeStream(in,null,options);
        }
        require("image/png".equals(options.outMimeType)&&options.outWidth>0&&options.outWidth<=4096
                &&options.outHeight>0&&options.outHeight<=4096,"texture");
        options.inJustDecodeBounds=false;
        try(InputStream in=zip.getInputStream(entry)){
            var bitmap=android.graphics.BitmapFactory.decodeStream(in,null,options);
            require(bitmap!=null,"texture");
            try{
                var bytes=new ByteArrayOutputStream();
                require(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes)&&bytes.size()<=16*MIB,"texture");
                return bytes.toByteArray();
            }finally{bitmap.recycle();}
        }
    }
    private FbxConverter(Context app,ZipFile zip,List<ZipEntry> files){
        this.app=app;this.zip=zip;this.files=files;
        JSONArray labels=new JSONArray();
        for(ZipEntry e:files){
            String n=e.getName().replace('\\','/');
            labels.put(n.substring(n.lastIndexOf('/')+1));
        }
        names=labels.toString();
    }
    private static WebResourceResponse text(String type,String s){
        return new WebResourceResponse(type,"UTF-8",new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }
    @Override public synchronized WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
        String url=request.getUrl().toString();
        if(!url.startsWith(ROOT))return text("text/plain","");
        String path=url.substring(ROOT.length());

        try{
            if(path.isEmpty())return text("text/html","<!doctype html><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; script-src 'self'; connect-src 'self'\"><script src='/fbx.js'></script>");
            if(path.equals("fbx.js"))return new WebResourceResponse("application/javascript","UTF-8",app.getAssets().open(path));
            if(path.equals("names"))return text("application/json",names);
            if(!path.matches("[0-9]{1,3}"))return text("text/plain","");
            int id=Integer.parseInt(path);
            if(id==0&&embedded!=null)return new WebResourceResponse("application/octet-stream",null,new ByteArrayInputStream(embedded));
            ZipEntry e=files.get(id);
            long length=e.getSize();
            if(id>0&&length>16*MIB){
                byte[] png=compact(e);
                remaining-=png.length;require(remaining>=0,"size");
                return new WebResourceResponse("application/octet-stream",null,new ByteArrayInputStream(png));
            }
            require(length>0&&length<=remaining&&length<=(id==0?32:16)*MIB,"size");
            remaining-=(int)length;
            byte[] data=new byte[(int)length];
            try(DataInputStream in=new DataInputStream(zip.getInputStream(e))){
                in.readFully(data);require(in.read()==-1,"size");
            }
            return new WebResourceResponse("application/octet-stream",null,new ByteArrayInputStream(data));
        }catch(Exception|OutOfMemoryError e){failed=true;return text("text/plain","");}
    }
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){return true;}
    @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
        failed=true;v.destroy();view=null;return true;
    }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private void start(){
        try{
            view=new WebView(app);
            WebSettings settings=view.getSettings();
            settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
            settings.setBlockNetworkLoads(true);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
            settings.setJavaScriptEnabled(true);
            view.setWebViewClient(this);view.loadUrl(ROOT);
        }catch(RuntimeException e){failed=true;}
    }
    static void run(Context app,ZipFile zip,List<ZipEntry> files,OutputStream out,int cap,byte[] embedded)throws Exception{
        require(Looper.myLooper()!=Looper.getMainLooper(),"fbx");
        FbxConverter task=new FbxConverter(app,zip,files);
        task.embedded=embedded;
        task.ui.post(task::start);
        long deadline=SystemClock.elapsedRealtime()+120000;
        int written=0;
        try{
            while(!task.failed&&SystemClock.elapsedRealtime()<deadline){
                ArrayBlockingQueue<String> reply=new ArrayBlockingQueue<>(1);
                String js="window.readPart ? readPart("+written+") : '?'";
                task.ui.post(()->{
                    if(task.view!=null)task.view.evaluateJavascript(js,s->reply.offer(s==null?"null":s));
                });
                String raw=reply.poll(Math.max(1,deadline-SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);
                require(raw!=null&&raw.startsWith("\""),"fbx");
                String part=raw.substring(1,raw.length()-1);
                if(part.equals("?")){Thread.sleep(120);continue;}
                require(!part.equals("!"),"fbx");
                if(part.isEmpty()){require(written>0,"fbx");return;}
                byte[] bytes=Base64.decode(part,Base64.DEFAULT);
                written+=bytes.length;require(written<=cap,"vrm_size");
                out.write(bytes);
            }
            throw new Invalid("fbx");
        }finally{
            task.ui.post(()->{if(task.view!=null){task.view.destroy();task.view=null;}});
        }
    }
}
