package dev.mayrelay.model;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import dev.mayrelay.render.Quad;
import dev.mayrelay.tracking.Pose;
import java.io.IOException;
import static dev.mayrelay.tracking.Pose.*;

/** Lightweight sprite adapter. No framebuffer readback, masks, physics engine or per-frame arrays. */
public final class SpriteAvatar implements Avatar {
    private final SpritePack pack;
    private final Bitmap[] images;
    private final int[] textures;
    private float delayedRoll,delayedYaw;
    private long last;

    public SpriteAvatar(SpritePack pack,int textureLimit)throws IOException {
        this.pack=pack;
        images=new Bitmap[pack.layers.length];textures=new int[images.length];
        BitmapFactory.Options o=new BitmapFactory.Options();
        o.inScaled=false;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try{
            for(int i=0;i<images.length;i++){
                var layer=pack.layers[i];
                o.inSampleSize=1;
                while(Math.max(layer.width,layer.height)/o.inSampleSize>textureLimit)o.inSampleSize*=2;
                images[i]=BitmapFactory.decodeByteArray(layer.png,0,layer.png.length,o);
                if(images[i]==null)throw new SafeInput.Invalid("texture");
                layer.png=null;
            }
        }catch(IOException|RuntimeException|OutOfMemoryError e){releaseCPU();throw e;}
    }
    @Override public void upload(){
        for(int i=0;i<images.length;i++){
            textures[i]=Quad.texture(images[i]);
            images[i].recycle();images[i]=null;
        }
    }
    public void releaseCPU(){
        for(int i=0;i<images.length;i++)if(images[i]!=null){images[i].recycle();images[i]=null;}
    }
    private float opacity(String state,Pose f){
        float mouth=weight((f.jaw-.045f)*8);
        return switch(state){
            case "openL" -> 1-weight((f.blinkL-.46f)*4.6f);
            case "openR" -> 1-weight((f.blinkR-.46f)*4.6f);
            case "blinkL" -> weight((f.blinkL-.46f)*4.6f);
            case "blinkR" -> weight((f.blinkR-.46f)*4.6f);
            case "talk" -> mouth;
            case "neutral" -> (1-mouth)*(1-f.smile);
            case "smile" -> (1-mouth)*f.smile;
            case "blush" -> f.smile;
            default -> 1;
        };
    }
    @Override public void draw(Quad q,Pose f,Scene scene,float aspect,long ms){
        float h=pack.height,w=h*aspect;
        float k=clip(scene.size/scene.distance,.35f,2.65f);
        float baseX=(w-k*pack.width)*.5f+scene.offsetX*w;
        float baseY=h*(1-k+scene.offsetY);
        float unit=h/1152f;
        float breath=scene.effects?(float)Math.sin(ms*.0021)*4f:0;
        float yaw=clip(f.yaw+scene.pan,-.87f,.87f);
        float pitch=clip(f.pitch+scene.tilt,-.6f,.6f);
        float roll=f.roll*.72f;
        float spring=(float)(1-Math.exp(-Math.min(90,Math.max(1,ms-last))/138.0));
        delayedRoll+=spring*(roll-delayedRoll);delayedYaw+=spring*(yaw-delayedYaw);
        last=ms;
        float px=baseX+k*pack.pivotX,py=baseY+k*pack.pivotY;
        q.begin(w,h);
        for(int i=0;i<textures.length;i++){
            var a=pack.layers[i];
            float alpha=opacity(a.when,f);
            if(alpha<=.003f)continue;
            float dx=yaw*32,dy=pitch*20+breath;
            float angle=roll,sy=1,sx=1;
            boolean face=false;
            switch(a.group){
                case "body":
                    dx=yaw*10;dy=breath*.42f;angle=roll*.1f;break;
                case "backHair":
                    dx=delayedYaw*20;angle=scene.effects?delayedRoll*.50f:roll*.45f;break;
                case "hair":
                    dx+=yaw*11;
                    if(scene.effects)angle+=(delayedRoll-roll)*.24f;
                    break;
                case "pendant":
                    if(scene.effects)dx+=(delayedRoll-roll)*68+3*(float)Math.sin(ms*.004);
                    break;
                case "face":case "brow":case "eyeL":case "eyeR":
                case "pupilL":case "pupilR":case "mouth":face=true;break;
            }
            if(face){
                dx+=yaw*43;dy+=pitch*46;
                if(a.group.equals("brow"))dy-=f.brow*23;
                if(a.group.equals("pupilL")||a.group.equals("pupilR")){
                    dx+=f.gazeX*10;dy+=f.gazeY*6;
                }
                if(a.when.equals("openL")||a.when.equals("openR")){
                    sy=1-clip((a.when.equals("openL")?f.blinkL:f.blinkR)*1.15f,0,.88f);
                }else if(a.when.equals("talk")){
                    sy=.23f+f.jaw*.94f;sx=.88f+.19f*f.smile;
                    dy+=(sy-1)*22;
                }
            }
            float x=a.x+dx*unit+a.width*(1-sx)*.5f;
            float y=a.y+dy*unit+a.height*(1-sy)*.5f;
            // Extend the lower body below the viewport so a breath never opens a seam.
            if(a.group.equals("body")||a.group.equals("backHair"))sy*=1.035f;
            q.pivot(px,py,angle);
            q.draw(textures[i],baseX+k*x,baseY+k*y,k*a.width*sx,k*a.height*sy,alpha);
        }
        q.end();
    }
    @Override public void close(){
        releaseCPU();
        for(int i=0;i<textures.length;i++)if(textures[i]!=0){Quad.free(textures[i]);textures[i]=0;}
    }
}
