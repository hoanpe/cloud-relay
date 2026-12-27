package dev.mayrelay.model;

/** Per-avatar controls, written by the UI and sampled by the GL thread. */
public final class Scene {
    public volatile float size=1,offsetX,offsetY,pan,tilt,distance=1,light=1,lightX=-.36f;
    public volatile int color=0xff00ed44;
    public volatile boolean fullBody=false,effects=true;
}
