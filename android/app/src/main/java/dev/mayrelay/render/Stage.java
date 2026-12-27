package dev.mayrelay.render;

import android.content.Context;

import dev.mayrelay.model.Avatar;
import dev.mayrelay.model.Scene;
import dev.mayrelay.tracking.Motion;
import dev.mayrelay.tracking.Pose;
import android.graphics.SurfaceTexture;
import android.graphics.Bitmap;
import android.opengl.EGL14;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.TextureView;

import org.webrtc.CapturerObserver;
import org.webrtc.EglBase;
import org.webrtc.EglRenderer;
import org.webrtc.GlRectDrawer;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoFrame;

import java.util.function.Consumer;

import static android.opengl.GLES20.*;

public final class Stage implements TextureView.SurfaceTextureListener {
    private static boolean initialized;
    private static synchronized void initialize(Context c) {
        if(initialized)return;
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions
                .builder(c.getApplicationContext()).setEnableInternalTracer(false).createInitializationOptions());
        initialized=true;
    }
    private final HandlerThread thread=new HandlerThread("May-GL");
    private final Handler gl;
    private final EglBase root;
    private final EglRenderer preview=new EglRenderer("MayPreview");
    private final SurfaceTextureHelper frames;
    private final Consumer<String> report;
    private volatile boolean closed;
    private volatile boolean visible;
    private CapturerObserver encoder;
    private EglBase surface;
    private Quad quad;
    private Pattern pattern;
    public volatile boolean measuring;
    public final FrameClock frameClock=new FrameClock();
    private FrameStrip strip;
    private volatile GpuTimer timer;
    private Consumer<Bitmap> capture;
    private volatile float drawMs=-1;
    public float gpuMs(){GpuTimer t=timer;return t==null?-1:t.milliseconds;}
    public float drawMs(){return drawMs;}
    public void thumbnail(Consumer<Bitmap> result){
        if(!closed)gl.post(()->capture=result);
    }
    public final Motion motion=new Motion();
    private final Pose pose=new Pose();
    private Scene scene=new Scene();
    private Avatar avatar;
    private volatile int textureLimit=1024;
    public int textureLimit(){return textureLimit;}
    public void show(Avatar next,Scene options,Consumer<String> ready){
        if(closed){if(next!=null)next.close();return;}
        gl.post(()->{
            if(closed||quad==null){if(next!=null)next.close();ready.accept("gpu");return;}
            try{
                if(next!=null)next.upload();
                else if(pattern==null)pattern=new Pattern();
            }catch(RuntimeException|OutOfMemoryError e){
                Log.w("CloudRelay","Avatar upload "+e.getClass().getSimpleName());
                if(next!=null)next.close();ready.accept("gpu");return;
            }
            if(avatar!=null)avatar.close();
            if(next!=null&&pattern!=null){pattern.close();pattern=null;}
            avatar=next;scene=options;
            ready.accept("");
        });
    }
    private volatile Quality quality=Quality.BALANCED;
    private Quality active;
    private long nextFrame;
    private long rendered;
    private long lastMeasure,counter;
    private volatile int fps=-1;
    private volatile String gpu="";
    private volatile long presented;
    private final Runnable loop=this::tick;

    /** Must be constructed on a worker thread and closed after the sender has stopped. */
    public Stage(Context context, Consumer<String> onError) {
        initialize(context);
        report=onError;
        root=EglBase.create();
        frames=SurfaceTextureHelper.create("May-Texture",root.getEglBaseContext());
        if(frames==null){root.release();throw new IllegalStateException("SurfaceTextureHelper");}
        preview.init(root.getEglBaseContext(),EglBase.CONFIG_PLAIN,new GlRectDrawer());
        frames.startListening(this::deliver);
        thread.start();
        gl=new Handler(thread.getLooper());
        gl.post(this::startGL);
    }
    public EglBase.Context context(){return root.getEglBaseContext();}
    public Quality quality(){return quality;}
    public void setQuality(Quality next){quality=next;}
    public String gpu(){return gpu;}
    public long count(){return presented;}
    public int fps(){return fps;}

    // Only the texture drawn below can reach WebRTC. No Activity, camera or screen surface.
    private synchronized void deliver(VideoFrame frame){
        if(closed || !visible) return;
        preview.onFrame(frame);
        if(encoder!=null)encoder.onFrameCaptured(frame);
        presented++;
        long now=SystemClock.elapsedRealtime();
        if(lastMeasure==0) {lastMeasure=now;counter=presented;}
        if(now-lastMeasure>=1000){
            fps=(int)Math.round((presented-counter)*1000.0/(now-lastMeasure));
            lastMeasure=now;counter=presented;
        }
    }
    public synchronized void route(CapturerObserver observer){
        if(encoder!=null)encoder.onCapturerStopped();
        encoder=observer;
        if(encoder!=null)encoder.onCapturerStarted(true);
    }
    private void startGL(){
        try {
            int[] config={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,
                    EGL14.EGL_DEPTH_SIZE,16,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_NONE};
            surface=EglBase.createEgl14(config);
            resize();
            gpu=glGetString(GL_RENDERER)+" · "+glGetString(GL_VERSION);
            int[] limits=new int[1];glGetIntegerv(GL_MAX_TEXTURE_SIZE,limits,0);textureLimit=limits[0];
            quad=new Quad();
            timer=new GpuTimer();
            Log.i("CloudRelay","GLES "+gpu);
            tick();
        } catch(Throwable e) {fail(e);}
    }

    private void resize(){
        Quality q=quality;
        if(active!=null && active.width==q.width && active.height==q.height){active=q;return;}
        if(surface.hasSurface()){surface.detachCurrent();surface.releaseSurface();}
        frames.setTextureSize(q.width,q.height);
        surface.createSurface(frames.getSurfaceTexture());
        surface.makeCurrent();
        glViewport(0,0,q.width,q.height);
        active=q;
    }
    private void tick(){
        if(closed)return;
        if(!visible){nextFrame=0;gl.postDelayed(loop,120);return;}
        try {
            if(active!=quality)resize();
            long now=System.nanoTime();
            long interval=1_000_000_000L/active.fps;
            if(nextFrame==0 || nextFrame<now-interval)nextFrame=now;
            if(avatar==null&&pattern==null){gl.postDelayed(loop,24);return;}
            long renderMs=SystemClock.elapsedRealtime();
            timer.start();
            if(avatar==null)pattern.draw(quad,active.width,active.height,rendered);
            else {
                int bg=scene.color;
                glDisable(GL_SCISSOR_TEST);glDepthMask(true);
                glClearColor(((bg>>16)&255)/255f,((bg>>8)&255)/255f,(bg&255)/255f,1);
                glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
                long ms=SystemClock.elapsedRealtime();
                motion.sample(ms,pose);
                avatar.draw(quad,pose,scene,(float)active.width/active.height,ms);
            }
            if(measuring&&avatar!=null){
                if(strip==null)strip=new FrameStrip();
                strip.draw(quad,frameClock,rendered,renderMs,pose.sourceMs,pose.sourceKind);
            }
            timer.end();
            if(capture!=null){
                Consumer<Bitmap> pending=capture;capture=null;
                try{pending.accept(PreviewCapture.take(active.width,active.height));}
                catch(OutOfMemoryError|RuntimeException ex){Log.w("CloudRelay","Preview omitted");}
            }
            rendered++;
            surface.swapBuffers(now);
            float dt=(System.nanoTime()-now)/1e6f;
            drawMs=drawMs<0?dt:.95f*drawMs+.05f*dt;
            nextFrame+=interval;
            gl.postDelayed(loop,Math.max(1L,(nextFrame-System.nanoTime()+500000L)/1000000L));
        } catch(Throwable e) {fail(e);}
    }
    private void fail(Throwable e){
        Log.e("CloudRelay","Render stopped",e);
        report.accept(e.getClass().getSimpleName()+" · "+e.getMessage());
    }

    public synchronized void setVisible(boolean value) {
        visible=value;lastMeasure=0;
        if(!value){fps=-1;drawMs=-1;}
    }
    public void attach(TextureView view) {
        view.setSurfaceTextureListener(this);
        if(view.isAvailable())onSurfaceTextureAvailable(view.getSurfaceTexture(),view.getWidth(),view.getHeight());
    }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture tex,int width,int height) {
        if(!closed){preview.createEglSurface(tex);preview.setLayoutAspectRatio((float)width/Math.max(1,height));}
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture tex,int w,int h) {
        if(!closed&&w>0&&h>0)preview.setLayoutAspectRatio((float)w/h);
    }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture tex) {
        if(closed)return true;
        preview.releaseEglSurface(tex::release);return false;
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture tex){}
    public void close(){
        closed=true;route(null);
        gl.removeCallbacks(loop);
        gl.post(()->{
            try{
                if(avatar!=null)avatar.close();
                if(pattern!=null)pattern.close();
                if(strip!=null)strip.close();
                if(timer!=null)timer.close();
                if(quad!=null)quad.close();
                if(surface!=null)surface.release();
            } finally {
                frames.stopListening();
                preview.release();
                frames.dispose();
                root.release();
                thread.quitSafely();
            }
        });
    }
}
