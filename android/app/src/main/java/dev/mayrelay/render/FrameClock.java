package dev.mayrelay.render;

/** Midpoint offset estimate from the fastest HTTPS poll in a sliding time window.
 * Only used by the opt-in measurement strip. No pose or image data. */
public final class FrameClock {
    private static final int WINDOW=32;
    private final long[] times=new long[WINDOW],offsets=new long[WINDOW];
    private final int[] delays=new int[WINDOW];
    private int write;
    private volatile long epochOffset,validThrough;
    private volatile int rtt=255;
    public synchronized void clear(){
        validThrough=0;rtt=255;java.util.Arrays.fill(times,0);
    }
    public synchronized void sample(long start,long serverMs,long end){
        long delta=end-start;
        if(serverMs<=0||delta<0||delta>254)return;
        long offset=serverMs-start-delta/2;
        if(end<validThrough&&Math.abs(epochOffset-offset)>500)clear();
        int index=write++%WINDOW;
        times[index]=end;offsets[index]=offset;delays[index]=(int)delta;
        for(int i=0;i<WINDOW;i++)if(times[i]>0&&end-times[i]<24000&&delays[i]<delays[index])index=i;
        epochOffset=offsets[index];rtt=delays[index];validThrough=times[index]+25000;
    }
    public int errorWindow(long now){return now>=validThrough?255:rtt;}
    int localTime(long now){return (int)((now+epochOffset)&0xffffffL);}
    static int encode(int value){
        value&=0xffffff;
        int xor=0;for(int i=0;i<24;i+=4)xor^=(value>>>i)&15;
        return 0x80000001|(value<<6)|(xor<<2);
    }
    static int flags(long renderMs,long cameraMs,int rtt,int kind){
        long age=renderMs-cameraMs;
        if(cameraMs<=0||age<0||age>510){kind=0;age=511;}
        return (22<<19)|((kind&3)<<17)|((rtt&255)<<9)|(int)age;
    }
}
