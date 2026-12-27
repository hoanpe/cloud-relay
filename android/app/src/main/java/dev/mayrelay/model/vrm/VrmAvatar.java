package dev.mayrelay.model.vrm;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.Matrix;
import dev.mayrelay.model.Avatar;
import dev.mayrelay.model.Scene;
import dev.mayrelay.render.Quad;
import dev.mayrelay.tracking.Pose;
import java.io.InputStream;
import java.io.IOException;
import org.json.JSONException;

import static android.opengl.GLES20.*;
import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Materials.*;
import static dev.mayrelay.tracking.Pose.clip;

/** A mobile GLES 2 renderer. Texture inputs and shaders are never sourced from the network. */
public final class VrmAvatar implements Avatar {
    private static final String VS=
        "attribute vec3 position,normal;attribute vec2 uv;attribute vec4 color,joint,weight;"+
        "uniform mat4 bones["+Geometry.PALETTE+"];uniform mat4 vp;"+
        "varying vec2 tex;varying vec4 tint;varying vec3 norm;"+
        "void main(){mat4 b=bones[int(joint.x)]*weight.x+bones[int(joint.y)]*weight.y"+
        "+bones[int(joint.z)]*weight.z+bones[int(joint.w)]*weight.w;"+
        "vec4 p=b*vec4(position,1.0);gl_Position=vp*p;"+
        "norm=mat3(b)*normal;tex=uv;tint=color;}";
    private static final String FS=
        "precision mediump float;varying vec2 tex;varying vec4 tint;varying vec3 norm;"+
        "uniform vec4 factor;uniform sampler2D base;uniform vec4 params;uniform vec3 sun;"+
        "void main(){vec4 c=vec4(1.0);if(params.x>0.5){c=texture2D(base,tex);"+
        "c.rgb/=max(.00392,c.a);}c*=factor*tint;"+
        "if(params.y>0.5&&c.a<params.z)discard;if(params.y<1.5)c.a=1.0;"+
        "vec3 n=norm*inversesqrt(max(dot(norm,norm),.0001));"+
        "float d=dot(n,sun);float shade=mix(.83,1.035,smoothstep(-.28,.44,d));"+
        "vec3 light=mix(vec3(.96,.975,1.02),vec3(1.02,1.,.99),smoothstep(-.15,.7,d));"+
        "gl_FragColor=vec4(c.rgb*light*(shade*params.w),c.a);}";
    private final VrmModel model;
    public final String name;
    public final boolean legacy;
    private final Bitmap[] bitmaps;
    private final int[] textures,buffers;
    private final boolean[] powerOfTwo;
    private int program,p,n,u,c,j,w,vp,bones,sun,params,factor;
    private final float[] projection=new float[16],view=new float[16],combined=new float[16],
            palette=new float[16*Geometry.PALETTE],direction=new float[4];
    private final float frameY,frameHeight;
    public static int maxSize(boolean small){
        long budget=Runtime.getRuntime().maxMemory();
        return (int)Math.min((small?28:64)*MIB,Math.max(20L*MIB,budget/4));
    }
    public VrmAvatar(InputStream source,int textureLimit,boolean small)throws IOException,JSONException{
        Glb glb=new Glb(source,maxSize(small));
        model=new VrmModel(glb,textureLimit,small);name=model.name;legacy=model.legacy;
        var skeleton=model.skeleton;float h=skeleton.bodyHeight;
        float top=clip(model.geometry.top,skeleton.headY+h*.13f,skeleton.headY+h*.85f);
        frameHeight=clip((top-skeleton.headY)*2.28f,h*.385f,h*1.6f);
        frameY=top-frameHeight*.443f;
        var images=model.materials.images;
        bitmaps=new Bitmap[images.length];textures=new int[images.length];powerOfTwo=new boolean[images.length];
        buffers=new int[model.geometry.parts.length*3];
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inScaled=false;
        try{
            for(int i=0;i<images.length;i++){
                var im=images[i];if(!im.used)continue;
                opts.inSampleSize=im.sample;
                Bitmap bm=bitmaps[i]=BitmapFactory.decodeByteArray(glb.bytes,im.start,im.size,opts);
                require(bm!=null&&(long)bm.getWidth()*bm.getHeight()<=im.pixels(),"texture");
                powerOfTwo[i]=Integer.bitCount(bm.getWidth())==1&&Integer.bitCount(bm.getHeight())==1;
            }
        }catch(IOException|RuntimeException|OutOfMemoryError e){recycle();throw e;}
    }
    public int triangles(){return model.geometry.triangles;}
    public int batches(){return model.geometry.parts.length;}
    private void recycle(){
        for(int i=0;i<bitmaps.length;i++)if(bitmaps[i]!=null){bitmaps[i].recycle();bitmaps[i]=null;}
    }
    private static void check(){
        int error=glGetError();
        if(error!=GL_NO_ERROR)throw new IllegalStateException("GL "+error);
    }
    @Override public void upload(){
        program=Quad.program(VS,FS);glUseProgram(program);
        p=glGetAttribLocation(program,"position");n=glGetAttribLocation(program,"normal");
        u=glGetAttribLocation(program,"uv");c=glGetAttribLocation(program,"color");
        j=glGetAttribLocation(program,"joint");w=glGetAttribLocation(program,"weight");
        vp=glGetUniformLocation(program,"vp");bones=glGetUniformLocation(program,"bones[0]");
        sun=glGetUniformLocation(program,"sun");params=glGetUniformLocation(program,"params");
        factor=glGetUniformLocation(program,"factor");
        glActiveTexture(GL_TEXTURE0);glUniform1i(glGetUniformLocation(program,"base"),0);
        for(int i=0;i<bitmaps.length;i++)if(bitmaps[i]!=null){
            textures[i]=Quad.texture(bitmaps[i]);
            if(powerOfTwo[i]){
                glGenerateMipmap(GL_TEXTURE_2D);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
            }
            bitmaps[i].recycle();bitmaps[i]=null;
            check();
        }
        glGenBuffers(buffers.length,buffers,0);
        int slot=0;
        for(Geometry.Part part:model.geometry.parts){
            glBindBuffer(GL_ARRAY_BUFFER,buffers[slot++]);
            glBufferData(GL_ARRAY_BUFFER,part.positions.capacity()*4,part.positions,
                    part.delta!=null?GL_DYNAMIC_DRAW:GL_STATIC_DRAW);
            glBindBuffer(GL_ARRAY_BUFFER,buffers[slot++]);
            glBufferData(GL_ARRAY_BUFFER,part.attributes.capacity(),part.attributes,GL_STATIC_DRAW);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[slot++]);
            glBufferData(GL_ELEMENT_ARRAY_BUFFER,part.indices.capacity()*2,part.indices,GL_STATIC_DRAW);
            if(part.delta==null)part.positions=null;
            part.attributes=null;part.indices=null;
            check();
        }
        glBindBuffer(GL_ARRAY_BUFFER,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,0);
    }
    private void camera(Skeleton s,Scene scene,float aspect){
        float height=frameHeight,center=frameY;
        if(scene.fullBody){
            float top=clip(model.geometry.top,s.headY,s.headY+s.bodyHeight*2);
            float bottom=clip(model.geometry.bottom,s.headY-s.bodyHeight*2,s.headY-s.bodyHeight);
            height=(top-bottom)*1.24f;
            center=(top+bottom)*.5f;
        }
        float camera=height*2.28f*scene.distance;
        float half=height*.5f*scene.distance/scene.size;
        float near=Math.max(s.bodyHeight*.04f,camera*.20f),far=camera+s.bodyHeight*3.3f;
        float h=half*near/camera;
        Matrix.frustumM(projection,0,-h*aspect,h*aspect,-h,h,near,far);
        Matrix.setIdentityM(view,0);
        Matrix.translateM(view,0,scene.offsetX*half*aspect*2,-scene.offsetY*half*2,-camera);
        Matrix.rotateM(view,0,scene.tilt*57.29578f,1,0,0);
        Matrix.rotateM(view,0,(legacy?180:0)+scene.pan*57.29578f,0,1,0);
        Matrix.translateM(view,0,-s.headX,-center,-s.headZ);
        Matrix.multiplyMM(combined,0,projection,0,view,0);
        glUniformMatrix4fv(vp,1,false,combined,0);
        float x=scene.lightX,y=.56f,z=.85f,scale=1/M4.length(x,y,z);
        for(int i=0;i<3;i++)direction[i]=(x*view[i*4]+y*view[i*4+1]+z*view[i*4+2])*scale;
        glUniform3fv(sun,1,direction,0);
    }
    private void material(Paint paint,float luminance){
        if(paint.twoSided)glDisable(GL_CULL_FACE);else glEnable(GL_CULL_FACE);
        if(paint.mode==BLEND){glEnable(GL_BLEND);glDepthMask(false);}
        else{glDisable(GL_BLEND);glDepthMask(true);}
        int i=paint.image;
        if(i>=0){
            glBindTexture(GL_TEXTURE_2D,textures[i]);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,powerOfTwo[i]?paint.wrapX:GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,powerOfTwo[i]?paint.wrapY:GL_CLAMP_TO_EDGE);
        }
        glUniform4fv(factor,1,paint.color,0);
        glUniform4f(params,i>=0?1:0,paint.mode,paint.mode==MASK?paint.cutoff:.003f,luminance);
    }
    @Override public void draw(Quad q,Pose pose,Scene scene,float aspect,long ms){
        Skeleton s=model.skeleton;s.update(pose,ms,scene.effects);
        float[] values=model.expressions.sample(pose,s.expressionLook||s.leftEye<0||s.rightEye<0);
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(true);
        glDisable(GL_SCISSOR_TEST);glCullFace(GL_BACK);glFrontFace(GL_CCW);
        glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        glActiveTexture(GL_TEXTURE0);glUseProgram(program);
        camera(s,scene,aspect);
        glEnableVertexAttribArray(p);glEnableVertexAttribArray(n);glEnableVertexAttribArray(u);
        glEnableVertexAttribArray(c);glEnableVertexAttribArray(j);glEnableVertexAttribArray(w);
        int slot=0,lastMaterial=-1;
        for(Geometry.Part part:model.geometry.parts){
            if(lastMaterial!=part.material)material(model.materials.paints[lastMaterial=part.material],scene.light);
            if(part.skin<0)glUniformMatrix4fv(bones,1,false,s.nodes[part.node].world,0);
            else{
                Skeleton.Skin skin=s.skins[part.skin];
                for(int i=0;i<part.joints.length;i++)
                    System.arraycopy(skin.poses[part.joints[i]],0,palette,i*16,16);
                glUniformMatrix4fv(bones,part.joints.length,false,palette,0);
            }
            glBindBuffer(GL_ARRAY_BUFFER,buffers[slot++]);
            if(part.morph(values))glBufferSubData(GL_ARRAY_BUFFER,0,part.positions.capacity()*4,part.positions);
            glVertexAttribPointer(p,3,GL_FLOAT,false,12,0);
            glBindBuffer(GL_ARRAY_BUFFER,buffers[slot++]);
            glVertexAttribPointer(n,3,GL_FLOAT,false,Geometry.STRIDE,0);
            glVertexAttribPointer(u,2,GL_FLOAT,false,Geometry.STRIDE,12);
            glVertexAttribPointer(c,4,GL_UNSIGNED_BYTE,true,Geometry.STRIDE,20);
            glVertexAttribPointer(j,4,GL_UNSIGNED_BYTE,false,Geometry.STRIDE,24);
            glVertexAttribPointer(w,4,GL_FLOAT,false,Geometry.STRIDE,28);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[slot++]);
            glDrawElements(GL_TRIANGLES,part.count,GL_UNSIGNED_SHORT,0);
        }
        glDisableVertexAttribArray(p);glDisableVertexAttribArray(n);glDisableVertexAttribArray(u);
        glDisableVertexAttribArray(c);glDisableVertexAttribArray(j);glDisableVertexAttribArray(w);
        glBindBuffer(GL_ARRAY_BUFFER,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,0);
        glDepthMask(true);glDisable(GL_BLEND);glDisable(GL_DEPTH_TEST);glDisable(GL_CULL_FACE);
    }
    @Override public void close(){
        recycle();
        if(program!=0){
            glDeleteTextures(textures.length,textures,0);
            glDeleteBuffers(buffers.length,buffers,0);
            glDeleteProgram(program);program=0;
        }
    }
}
