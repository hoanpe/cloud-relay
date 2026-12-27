package dev.mayrelay.tracking;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Converts a front camera YUV_420_888 frame into a single reusable mirrored RGB buffer.
 * Rotation is the clockwise sensor/display correction. Supports interleaved or planar UV. */
public final class Yuv {
    private final int width,height;
    private final ByteBuffer rgb;
    private final byte[] pixels;
    private byte[] rowY,rowU,rowV;
    public Yuv(int width,int height){
        this.width=width;this.height=height;
        pixels=new byte[width*height*3];
        rgb=ByteBuffer.allocateDirect(pixels.length).order(ByteOrder.nativeOrder());
    }
    public int width(int rot){return rot%180==0?width:height;}
    public int height(int rot){return rot%180==0?height:width;}
    private static byte clip(int val){return (byte)Math.min(255,Math.max(0,val>>8));}
    private static byte[] row(ByteBuffer src, int offset,int need,byte[] array){
        if(array==null||array.length<need)array=new byte[need];
        src.position(offset);src.get(array,0,need);
        return array;
    }
    public ByteBuffer convert(ByteBuffer y,ByteBuffer u,ByteBuffer v,int sy,int su,int sv,int pu,int pv,int rot){
        int startY=y.position(),startU=u.position(),startV=v.position();
        int line=width(rot);
        int du=rot==90?line:rot==270?-line:rot==180?1:-1;
        for(int j=0;j<height;j++){
            rowY=row(y,startY+j*sy,width,rowY);
            if((j&1)==0){
                rowU=row(u,startU+(j/2)*su,((width-1)/2)*pu+1,rowU);
                rowV=row(v,startV+(j/2)*sv,((width-1)/2)*pv+1,rowV);
            }
            int index=switch(rot) {
                case 90 -> j;
                case 180 -> (height-j-1)*width;
                case 270 -> (width-1)*line+height-j-1;
                default -> j*width+width-1;
            };
            for(int i=0;i<width;i++,index+=du){
                int yy=Math.max(0,(rowY[i]&255)-16)*298+128;
                int uu=(rowU[(i/2)*pu]&255)-128,vv=(rowV[(i/2)*pv]&255)-128;
                int p=index*3;
                pixels[p]=clip(yy+409*vv);
                pixels[p+1]=clip(yy-100*uu-208*vv);
                pixels[p+2]=clip(yy+516*uu);
            }
        }
        y.position(startY);u.position(startU);v.position(startV);
        rgb.clear();rgb.put(pixels);rgb.flip();return rgb;
    }
    public void clear(){
        Arrays.fill(pixels,(byte)0);
        if(rowY!=null)Arrays.fill(rowY,(byte)0);
        if(rowU!=null)Arrays.fill(rowU,(byte)0);
        if(rowV!=null)Arrays.fill(rowV,(byte)0);
        rgb.clear();rgb.put(pixels);rgb.flip();
    }
}
