package dev.mayrelay.model;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.*;
import android.os.Bundle;
import dev.mayrelay.model.vrm.VrmAvatar;
import dev.mayrelay.render.Quad;
import dev.mayrelay.tracking.Pose;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static android.opengl.EGL14.*;
import static android.opengl.GLES20.*;

/** Instrumentation only. Exercise the actual shaders in an Android pbuffer.
 * No screen capture, tracking, network, or calls into a PC renderer. */
final class DeviceGles implements AutoCloseable {
    private static final int N=240;
    private final EGLDisplay display;
    private final EGLContext context;
    private final EGLSurface surface;
    private final Quad quad;
    private final ByteBuffer rgba=ByteBuffer.allocateDirect(N*N*4);
    private static void require(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    DeviceGles(){
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        int[] count=new int[2];
        require(eglInitialize(display,count,0,count,1),"initialize");
        var configs=new EGLConfig[1];
        int[] request={EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,
          EGL_DEPTH_SIZE,16,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_NONE};
        require(eglChooseConfig(display,request,0,configs,0,1,count,0)&&count[0]>0,"config");
        context=eglCreateContext(display,configs[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE},0);
        surface=eglCreatePbufferSurface(display,configs[0],new int[]{EGL_WIDTH,N,EGL_HEIGHT,N,EGL_NONE},0);
        require(eglMakeCurrent(display,surface,surface,context),"pbuffer");
        quad=new Quad();
    }
    private boolean fullBody;
    private int[] draw(Avatar avatar,Pose pose,long time){
        glViewport(0,0,N,N);glDisable(GL_SCISSOR_TEST);glDepthMask(true);
        glClearColor(182/255f,176/255f,235/255f,1);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        Scene scene=new Scene();scene.fullBody=fullBody;
        avatar.draw(quad,pose,scene,1,time);
        rgba.clear();glReadPixels(0,0,N,N,GL_RGBA,GL_UNSIGNED_BYTE,rgba);
        require(glGetError()==GL_NO_ERROR,"GL draw or readback error");
        int[] pixels=new int[N*N];
        for(int y=0;y<N;y++)for(int x=0;x<N;x++){
            int k=4*((N-1-y)*N+x);
            pixels[y*N+x]=0xff000000|((rgba.get(k)&255)<<16)|((rgba.get(k+1)&255)<<8)|(rgba.get(k+2)&255);
        }
        return pixels;
    }
    private int test(Avatar avatar,boolean checkMotion,File thumbnail)throws Exception{
        try{
            avatar.upload();
            var p=new Pose();
            int[] idle=draw(avatar,p,1000);
            int different=0;
            for(int color:idle)if(color!=0xffb6b0eb)different++;
            require(different>250,"blank avatar");
            if(checkMotion){
                p.blinkR=p.jaw=.9f;p.roll=.2f;p.yaw=.4f;
                int[] moved=draw(avatar,p,1060);
                require(!Arrays.equals(idle,moved),"unchanged avatar");
            }
            if(thumbnail!=null){
                Bitmap image=Bitmap.createBitmap(idle,N,N,Bitmap.Config.ARGB_8888);
                try(var f=new FileOutputStream(thumbnail)){
                    require(image.compress(Bitmap.CompressFormat.PNG,100,f),"preview");
                }finally{image.recycle();}
            }
            return different;
        }finally{avatar.close();}
    }
    void verify(Context app,Catalog library,Bundle result,boolean write,boolean vrm1)throws Exception{
        for(var item:library.list())if(item.sample){
            var loaded=library.open(item,512);
            File file=write&&item==Catalog.COSMIC?new File(app.getCacheDir(),"may-cosmic-preview.png"):null;
            int pixels=test(loaded.avatar,true,file);
            result.putInt("gl_"+item.id,pixels);
        }
        if(vrm1){
            try(var input=new FileInputStream(new File(app.getCacheDir(),"may-test-vrm1.vrm"))){
                var imported=library.add(input,4096);
                fullBody=imported.scene.fullBody;
                imported.avatar.close();
                try {
                    var external=(VrmAvatar)library.open(imported.item,4096).avatar;
                    require(!external.legacy,"Expected VRMC_vrm 1.0");
                    result.putInt("triangles",external.triangles());
                    result.putInt("gl_spec_vrm1",test(external,true,
                        write?new File(app.getCacheDir(),"may-vrm-preview.png"):null));
                } finally {library.remove(imported.item);}
            }
        }
    }
    @Override public void close(){
        quad.close();eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
        eglDestroySurface(display,surface);eglDestroyContext(display,context);
        eglReleaseThread();eglTerminate(display);
    }
}
