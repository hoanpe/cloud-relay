package dev.mayrelay.render;

import static android.opengl.GLES20.*;
import android.graphics.Bitmap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** A single square read for a local imported-avatar thumbnail.
 * Called once on explicit import, never in normal video delivery. */
final class PreviewCapture {
    static Bitmap take(int width,int height){
        int stride=Math.max(1,height/168),size=Math.min(192,height/stride);
        int pixels=size*stride;
        ByteBuffer raw=ByteBuffer.allocateDirect(pixels*pixels*4).order(ByteOrder.nativeOrder());
        int[] argb=new int[size*size];
        glReadPixels((width-pixels)/2,(height-pixels)/2,pixels,pixels,GL_RGBA,GL_UNSIGNED_BYTE,raw);
        for(int y=0;y<size;y++){
            for(int x=0;x<size;x++){
                int k=((pixels-1-y*stride)*pixels+x*stride)*4;
                argb[y*size+x]=0xff000000|((raw.get(k)&255)<<16)|((raw.get(k+1)&255)<<8)|(raw.get(k+2)&255);
            }
        }
        if(glGetError()!=GL_NO_ERROR)return null;
        return Bitmap.createBitmap(argb,size,size,Bitmap.Config.ARGB_8888);
    }
    private PreviewCapture(){}
}
