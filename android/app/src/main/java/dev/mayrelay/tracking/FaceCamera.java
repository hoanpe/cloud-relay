package dev.mayrelay.tracking;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.util.Range;

import com.google.mediapipe.framework.image.ByteBufferImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.function.IntSupplier;

/** All camera frames stay on this worker. No surfaces are shared with Stage. */
public final class FaceCamera implements AutoCloseable {
    private final Context app;
    private final Motion motion;
    private final Pose pose=new Pose();
    private final HandlerThread thread=new HandlerThread("May-LocalFace");
    private final Handler worker;
    private final IntSupplier displayDegrees;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private FaceLandmarker tracker;
    private Yuv pixels;
    private int sensor;
    private boolean realtime;
    private CameraCharacteristics selected;
    public volatile int inputAge=-1,frameRate=-1,conversionMs=-1;
    public volatile boolean fast=true;
    private static boolean available(int[] list,int value){
        if(list!=null)for(int x:list)if(x==value)return true;
        return false;
    }
    private void configureLatency(CaptureRequest.Builder request){
        if(!fast||selected==null)return;
        var c=selected;
        try{
            var ranges=c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
            Range<Integer> best=null;
            int desired=rate>=20?60:30;
            if(ranges!=null)for(var r:ranges){
                if(r.getUpper()>desired||r.getUpper()<24)continue;
                if(best==null||r.getUpper()>best.getUpper()||
                        r.getUpper().equals(best.getUpper())&&r.getLower()>best.getLower())best=r;
            }
            if(best!=null){
                request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,best);frameRate=best.getUpper();
            }
            if(available(c.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES),CaptureRequest.NOISE_REDUCTION_MODE_OFF))
                request.set(CaptureRequest.NOISE_REDUCTION_MODE,CaptureRequest.NOISE_REDUCTION_MODE_OFF);
            if(available(c.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES),CaptureRequest.EDGE_MODE_OFF))
                request.set(CaptureRequest.EDGE_MODE,CaptureRequest.EDGE_MODE_OFF);
            if(available(c.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES),0))
                request.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
            if(c.getAvailableCaptureRequestKeys().contains(CaptureRequest.CONTROL_ENABLE_ZSL))
                request.set(CaptureRequest.CONTROL_ENABLE_ZSL,false);
        }catch(IllegalArgumentException ignored){}
    }
    private long next,lastStamp=-1,window;
    private int seen;
    private volatile boolean requested,closed;
    public volatile int rate=15,actual=-1,inferenceMs=-1;
    public volatile String status="off";
    public volatile String format="";
    public FaceCamera(Context ctx,Motion controller,IntSupplier displayDegrees){
        this.app=ctx.getApplicationContext();
        this.motion=controller;this.displayDegrees=displayDegrees;
        thread.start();worker=new Handler(thread.getLooper());
    }
    public void enable(boolean on){
        if(closed||on==requested)return;
        requested=on;
        worker.post(()->{
            if(!on){release();status="off";}
            else if(requested && !closed && reader==null)open();
        });
    }
    private void fail(String error,Throwable detail){
        if(detail!=null)Log.w("CloudRelay","Tracker "+error+" "+detail.getClass().getSimpleName());
        status=error;requested=false;release();
    }
    private Size choose(Size[] sizes){
        // Prefer a camera-provided 4:3 stream close to VGA. Smaller on low-RAM devices.
        Size best=null;double penalty=Double.MAX_VALUE;
        int width=rate<=10||fast?320:640;
        if(sizes!=null)for(Size s:sizes){
            int w=s.getWidth(),h=s.getHeight();
            if(w<160||h<120||(long)w*h>1920*1080)continue;
            double d=Math.abs(w-width)+Math.abs(1.0*w/h-4.0/3)*240;
            if(d<penalty){best=s;penalty=d;}
        }
        return best;
    }
    @SuppressLint("MissingPermission")
    private void open(){
        status="opening";
        if(app.checkSelfPermission(Manifest.permission.CAMERA)!= PackageManager.PERMISSION_GRANTED){fail("permission",null);return;}
        try{
            CameraManager manager=app.getSystemService(CameraManager.class);
            String front=null;Size size=null;
            for(String id:manager.getCameraIdList()){
                var c=manager.getCameraCharacteristics(id);
                if(!Integer.valueOf(CameraCharacteristics.LENS_FACING_FRONT).equals(c.get(CameraCharacteristics.LENS_FACING)))continue;
                StreamConfigurationMap map=c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if(map==null)continue;
                size=choose(map.getOutputSizes(ImageFormat.YUV_420_888));
                if(size==null)continue;
                Integer angle=c.get(CameraCharacteristics.SENSOR_ORIENTATION);
                sensor=angle!=null?angle:270;
                realtime=Integer.valueOf(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME)
                        .equals(c.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE));
                selected=c;front=id;break;
            }
            if(front==null){fail("no_camera",null);return;}
            try{
                tracker=FaceLandmarker.createFromOptions(app,FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build())
                        .setRunningMode(RunningMode.VIDEO)
                        .setNumFaces(1).setOutputFaceBlendshapes(true)
                        .setOutputFacialTransformationMatrixes(true).build());
            }catch(LinkageError|RuntimeException e){fail("tracker",e);return;}
            if(!requested||closed){release();return;}
            format=size.getWidth()+" × "+size.getHeight();
            pixels=new Yuv(size.getWidth(),size.getHeight());
            reader=ImageReader.newInstance(size.getWidth(),size.getHeight(),ImageFormat.YUV_420_888,3);
            reader.setOnImageAvailableListener(this::onFrame,worker);
            var opening=reader;
            manager.openCamera(front,new CameraDevice.StateCallback(){
                @Override public void onOpened(CameraDevice device){
                    if(!requested||closed||reader!=opening){device.close();return;}
                    camera=device;configure(device);
                }
                @Override public void onDisconnected(CameraDevice device){
                    device.close();
                    if(reader==opening)fail("camera_error",null);
                }
                @Override public void onError(CameraDevice device,int err){
                    device.close();
                    if(reader==opening)fail("camera_error",null);
                }
            },worker);
        }catch(Exception|OutOfMemoryError e){fail("camera_error",e);}
    }
    private void configure(CameraDevice device){
        try{
            var output=reader.getSurface();
            var config=new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,
                    Collections.singletonList(new OutputConfiguration(output)),worker::post,
                    new CameraCaptureSession.StateCallback(){
                @Override public void onConfigured(CameraCaptureSession open){
                    if(camera!=device||!requested||closed){open.close();return;}
                    session=open;
                    try{
                        var request=device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        request.addTarget(output);
                        configureLatency(request);
                        try{session.setRepeatingRequest(request.build(),null,worker);}
                        catch(IllegalArgumentException ex){
                            request=device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                            request.addTarget(output);frameRate=-1;session.setRepeatingRequest(request.build(),null,worker);
                        }
                        status="search";
                    }catch(Exception e){fail("camera_error",e);}
                }
                @Override public void onConfigureFailed(CameraCaptureSession s){
                    if(camera==device)fail("camera_error",null);
                }
            });
            device.createCaptureSession(config);
        }catch(Exception e){fail("camera_error",e);}
    }
    private void onFrame(ImageReader from){
        if(from!=reader||!requested||closed)return;
        try(Image image=from.acquireLatestImage()){
            long current=SystemClock.elapsedRealtime();
            if(image==null||current<next)return;
            next=current+Math.max(1,1000/Math.max(1,rate)-3);
            int rot=(sensor+displayDegrees.getAsInt())%360;
            var planes=image.getPlanes();
            Image.Plane y=planes[0],u=planes[1],v=planes[2];
            ByteBuffer rgb=pixels.convert(y.getBuffer(),u.getBuffer(),v.getBuffer(),
                    y.getRowStride(),u.getRowStride(),v.getRowStride(),u.getPixelStride(),v.getPixelStride(),rot);
            conversionMs=(int)(SystemClock.elapsedRealtime()-current);
            long stamp=Math.max(lastStamp+1,image.getTimestamp()/1000000L);lastStamp=stamp;
            inputAge=realtime&&stamp<=current&&current-stamp<1000?(int)(current-stamp):-1;
            try(MPImage input=new ByteBufferImageBuilder(rgb,pixels.width(rot),pixels.height(rot),MPImage.IMAGE_FORMAT_RGB).build()){
                FaceLandmarkerResult r=tracker.detectForVideo(input,stamp);
                if(!requested||closed)return;
                if(!r.faceLandmarks().isEmpty() && r.facialTransformationMatrixes().isPresent()
                        && !r.facialTransformationMatrixes().get().isEmpty()){
                    pose.clear();pose.matrix(r.facialTransformationMatrixes().get().get(0));
                    if(r.faceBlendshapes().isPresent()&&!r.faceBlendshapes().get().isEmpty()){
                        for(var value:r.faceBlendshapes().get().get(0))pose.blend(value.categoryName(),value.score());
                    }
                    long sensorMs=image.getTimestamp()/1000000L;
                    boolean reliable=realtime&&sensorMs>0&&sensorMs<=current&&current-sensorMs<500;
                    pose.sourceMs=reliable?sensorMs:current;
                    pose.sourceKind=reliable?1:2;
                    motion.found(pose,SystemClock.elapsedRealtime());status="face";
                } else status="search";
            }
            inferenceMs=(int)(SystemClock.elapsedRealtime()-current);
            if(window==0)window=current;
            else if(current-window>=1000){
                actual=(int)Math.round(seen*1000.0/(current-window));
                seen=0;window=current;
            }
            seen++;
        }catch(RuntimeException|LinkageError|OutOfMemoryError e){
            if(from==reader&&requested)fail("tracker",e);
        }
    }
    private void release(){
        motion.reset();
        if(session!=null){session.close();session=null;}
        if(camera!=null){camera.close();camera=null;}
        if(reader!=null){reader.setOnImageAvailableListener(null,null);reader.close();reader=null;}
        if(tracker!=null){tracker.close();tracker=null;}
        if(pixels!=null){pixels.clear();pixels=null;}
        actual=inferenceMs=inputAge=frameRate=conversionMs=-1;selected=null;lastStamp=-1;seen=0;window=next=0;
    }
    @Override public void close(){
        closed=true;requested=false;
        worker.post(()->{release();thread.quitSafely();});
    }
}
