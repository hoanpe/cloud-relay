package dev.mayrelay.render;

import android.app.ActivityManager;
import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Capability queries are recommendations. Only sender stats identify a running encoder. */
public final class DeviceProfile {
    public final long ramMiB;
    public final int heap,gles,recommended;
    public final boolean lowRam,front,avc720,avc1080,avc60;
    public final String abi=Build.SUPPORTED_ABIS[0];
    private final Map<String,Boolean> hardware=new HashMap<>();
    public DeviceProfile(Context c){
        ActivityManager am=c.getSystemService(ActivityManager.class);
        var mem=new ActivityManager.MemoryInfo();am.getMemoryInfo(mem);
        ramMiB=mem.totalMem/1048576L;heap=am.getMemoryClass();lowRam=am.isLowRamDevice();
        gles=am.getDeviceConfigurationInfo().reqGlEsVersion;
        boolean face=false;
        try{
            var camera=c.getSystemService(CameraManager.class);
            for(String id:camera.getCameraIdList())if(Integer.valueOf(CameraCharacteristics.LENS_FACING_FRONT)
                    .equals(camera.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING))){
                face=true;break;
            }
        }catch(Exception ignored){}
        front=face;
        boolean sd=false,hd=false,fast=false;
        try{
            for(MediaCodecInfo info:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){
                if(!info.isEncoder())continue;
                hardware.put(info.getName().toLowerCase(Locale.ROOT),info.isHardwareAccelerated());
                hardware.put(info.getCanonicalName().toLowerCase(Locale.ROOT),info.isHardwareAccelerated());
                if(!info.isHardwareAccelerated())continue;
                for(String mime:info.getSupportedTypes())if(mime.equalsIgnoreCase("video/avc")){
                    try{
                        var caps=info.getCapabilitiesForType(mime);
                        boolean surface=false;
                        for(int format:caps.colorFormats)
                            if(format==MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)surface=true;
                        if(!surface)continue;
                        var video=caps.getVideoCapabilities();
                        sd|=video.areSizeAndRateSupported(1280,720,30);
                        hd|=video.areSizeAndRateSupported(1920,1080,30);
                        fast|=video.areSizeAndRateSupported(1920,1080,60);
                    }catch(RuntimeException ignored){}
                }
            }
        }catch(RuntimeException ignored){}
        avc720=sd;avc1080=hd;avc60=fast;
        recommended=lowRam||heap<128||ramMiB<1950?1:
                !avc720||heap<=160||ramMiB<3250||gles<0x30000?Adaptive.ECO:
                avc1080&&ramMiB>=7400&&heap>=256&&gles>=0x30001?Adaptive.HIGH:Adaptive.BALANCED;
    }
    public Boolean hardware(String encoder){
        return encoder==null?null:hardware.get(encoder.toLowerCase(Locale.ROOT));
    }
}
