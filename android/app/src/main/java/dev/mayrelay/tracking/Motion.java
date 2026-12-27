package dev.mayrelay.tracking;

import static dev.mayrelay.tracking.Pose.*;

/** Single-producer camera samples, single-consumer display clock. No image ownership. */
public final class Motion {
    private final Pose raw=new Pose(),zero=new Pose(),out=new Pose();
    private long lastSeen=-1,previous=-1;
    public volatile float sensitivity=1f,smoothing=.45f;
    public volatile String expression="auto";
    public synchronized void found(Pose p,long nowMs){raw.set(p);lastSeen=nowMs;}
    public synchronized void reset(){lastSeen=-1;raw.clear();zero.clear();}
    public synchronized boolean tracked(long nowMs){return lastSeen>=0 && nowMs-lastSeen<380;}
    public synchronized boolean calibrate(long nowMs){
        if(!tracked(nowMs))return false;
        zero.set(raw);
        zero.blinkL=Math.min(.3f,zero.blinkL);zero.blinkR=Math.min(.3f,zero.blinkR);
        zero.jaw=Math.min(.3f,zero.jaw);zero.smile=Math.min(.5f,zero.smile);
        return true;
    }
    public synchronized void sample(long now,Pose result){
        float delta=previous<0?33:clip(now-previous,1,120);
        previous=now;
        boolean face=tracked(now);
        float gain=clip(sensitivity,.25f,2.5f);
        float smooth=clip(smoothing,0,1);
        float tau=face?20+smooth*170:215;
        float k=(float)(1-Math.exp(-delta/tau));
        float fast=(float)(1-Math.exp(-delta/(face?10+smooth*58:100)));
        out.yaw+=k*((face?clip((raw.yaw-zero.yaw)*gain,-.82f,.82f):0)-out.yaw);
        out.pitch+=k*((face?clip((raw.pitch-zero.pitch)*gain,-.52f,.52f):0)-out.pitch);
        out.roll+=k*((face?clip((raw.roll-zero.roll)*gain,-.64f,.64f):0)-out.roll);
        out.gazeX+=k*((face?clip((raw.gazeX-zero.gazeX)*gain*1.4f,-1,1):0)-out.gazeX);
        out.gazeY+=k*((face?clip((raw.gazeY-zero.gazeY)*gain*1.4f,-1,1):0)-out.gazeY);
        long phase=now%4560;
        float restingBlink=weight(1-Math.abs(phase-2270)/94f);
        float l=face?weight((raw.blinkL-zero.blinkL-.06f)*1.85f):restingBlink;
        float r=face?weight((raw.blinkR-zero.blinkR-.06f)*1.85f):restingBlink;
        float jaw=face?weight((raw.jaw-zero.jaw-.015f)*1.6f*gain):0;
        float smile=face?weight((raw.smile-zero.smile)*1.8f*gain):0;
        float brow=face?clip((raw.brow-zero.brow)*gain,-1,1):0;
        switch(expression){
            case "joy":smile=1;brow=.35f;break;
            case "wink":l=1;smile=1;break;
            case "surprise":jaw=Math.max(.7f,jaw);brow=1;break;
            case "calm":l=r=1;smile=.35f;break;
            default:break;
        }
        out.blinkL+=fast*(l-out.blinkL);out.blinkR+=fast*(r-out.blinkR);
        out.jaw+=fast*(jaw-out.jaw);out.smile+=k*(smile-out.smile);out.brow+=k*(brow-out.brow);
        result.set(out);
        result.sourceMs=face?raw.sourceMs:0;
        result.sourceKind=face?raw.sourceKind:0;
    }
}
