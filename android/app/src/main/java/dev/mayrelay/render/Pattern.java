package dev.mayrelay.render;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import static android.opengl.GLES20.*;

/** Readable number and machine-readable strip are generated on the Android render thread. */
final class Pattern {
    private static final int[] MASK = {0x3f,6,0x5b,0x4f,0x66,0x6d,0x7d,7,0x7f,0x6f};
    private static final int[] SEG = {9,0,56,10, 65,9,10,52, 65,71,10,52,
            9,122,56,10, 0,71,10,52, 0,9,10,52, 9,61,56,10};
    private final int background;
    private int width,height;
    Pattern() {
        Bitmap b=Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        c.drawColor(0xff141421);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xff27263b);
        c.drawRoundRect(64,132,1216,422,34,34,p);
        p.setColor(0xffbba8ff);
        p.setTextSize(34);p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("Cloud Relay",66,87,p);
        p.setColor(0xffa7abc6);p.setTextSize(22);
        c.drawText("ANDROID   /   FRAME TEST",928,84,p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(21);
        c.drawText("R E N D E R E D    F R A M E",640,199,p);
        p.setColor(0xff34324b);
        c.drawRoundRect(64,482,1216,548,16,16,p);
        for(int i=0;i<=24;i++){
            float x=64+i*48;
            c.drawRect(x-1,566,x+1,i%4==0?590:580,p);
        }
        background=Quad.texture(b);b.recycle();
    }
    private void rectangle(int x,int y,int w,int h,int rgb){
        int x0=Math.round(x*width/1280f),y0=Math.round(y*height/720f);
        glScissor(x0,height-Math.round((y+h)*height/720f),
                Math.round((x+w)*width/1280f)-x0,Math.round((y+h)*height/720f)-y0);
        glClearColor(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1);
        glClear(GL_COLOR_BUFFER_BIT);
    }
    void draw(Quad q,int w,int h,long frame) {
        width=w;height=h;
        q.begin(1280,720);
        q.draw(background,0,0,1280,720,1);
        q.end();
        glEnable(GL_SCISSOR_TEST);
        int value=(int)(frame&0xffffffL),n=value;
        for(int i=7;i>=0;i--) {
            int digit=MASK[n%10];n/=10;
            for(int s=0;s<7;s++){
                int base=s*4;
                if((digit&(1<<s))!=0)
                    rectangle(270+i*95+SEG[base],242+SEG[base+1],SEG[base+2],SEG[base+3],0xf5f1ff);
            }
        }
        int travel=(int)(frame%240);
        int pos=64+Math.round((120-Math.abs(120-travel))*8.8f);
        rectangle(pos,475,96,80,0x77ebc5);
        int check=0;
        for(int i=0;i<24;i+=4)check^=(value>>i)&15;
        int word=0x80000001|(value<<6)|(check<<2);
        for(int i=0;i<32;i++)rectangle(64+i*36,628,36,44,(word&(1<<(31-i)))!=0?0xffffff:0x05050a);
        glDisable(GL_SCISSOR_TEST);
    }
    void close(){Quad.free(background);}
}
