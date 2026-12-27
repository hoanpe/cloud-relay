package dev.mayrelay.render;

public final class Quality {
    public final int width,height,fps,kbps;
    public Quality(int height,int fps,int bitrateKbps){
        if (height!=360 && height!=480 && height!=720 && height!=1080)
            throw new IllegalArgumentException("height");
        this.height=height;
        width=height==480?854:height*16/9;
        this.fps=Math.max(10,Math.min(60,fps));
        kbps=Math.max(200,Math.min(20000,bitrateKbps));
    }
    public static final Quality BALANCED=new Quality(720,30,2500);
}
