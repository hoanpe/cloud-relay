package dev.mayrelay.render;

import static android.opengl.GLES20.*;
import java.nio.ByteBuffer;

/** One nearest-filtered 32×3 diagnostic texture. Central row stays compatible
 * with tools/frame-audit.mjs. Not created during ordinary use. */
final class FrameStrip {
    private final int id;
    private final ByteBuffer cells=ByteBuffer.allocateDirect(32*3*4);
    FrameStrip(){
        int[] ids=new int[1];glGenTextures(1,ids,0);id=ids[0];
        glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,id);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,32,3,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
    }
    private void row(int v){
        int bits=FrameClock.encode(v);
        for(int i=31;i>=0;i--)cells.putInt((bits&(1<<i))!=0?0xffffffff:0x050505ff);
    }
    void draw(Quad q,FrameClock c,long idNumber,long now,long source,int kind){
        cells.clear();
        row(c.localTime(now));row((int)idNumber);row(FrameClock.flags(now,source,c.errorWindow(now),kind));
        cells.flip();
        q.begin(1000,1000);
        glBindTexture(GL_TEXTURE_2D,id);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,32,3,GL_RGBA,GL_UNSIGNED_BYTE,cells);
        q.draw(id,50,830,900,144,1);q.end();
    }
    void close(){Quad.free(id);}
}
