package dev.mayrelay.model;

import dev.mayrelay.render.Quad;
import dev.mayrelay.tracking.Pose;

/** Parsing and decoding run off GL. Upload, draw and close run on the render thread. */
public interface Avatar {
    void upload();
    void draw(Quad quad, Pose pose, Scene scene, float aspect, long timeMs);
    void close();
}
