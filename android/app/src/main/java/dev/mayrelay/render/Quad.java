package dev.mayrelay.render;

import android.graphics.Bitmap;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import static android.opengl.GLES20.*;

/** Premultiplied Android bitmaps, top-left coordinates. A single static quad for all layers. */
public final class Quad {
    private static final String VS =
        "attribute vec2 p;uniform vec4 bounds;uniform vec4 pose;uniform vec2 scene;varying vec2 uv;" +
        "void main(){uv=p;vec2 q=bounds.xy+bounds.zw*p-pose.xy;" +
        "q=mat2(pose.z,pose.w,-pose.w,pose.z)*q+pose.xy;" +
        "gl_Position=vec4(q/scene*vec2(2.,-2.)+vec2(-1.,1.),0.,1.);}";
    private static final String FS =
        "precision mediump float;varying vec2 uv;uniform sampler2D tex;uniform float alpha;" +
        "void main(){gl_FragColor=texture2D(tex,uv)*alpha;}";
    private final int program = program(VS,FS);
    private final int position=glGetAttribLocation(program,"p");
    private final int scene=glGetUniformLocation(program,"scene");
    private final int bounds=glGetUniformLocation(program,"bounds");
    private final int pose=glGetUniformLocation(program,"pose");
    private final int alpha=glGetUniformLocation(program,"alpha");
    private final FloatBuffer vertices=floats(new float[]{0,0,0,1,1,0,1,1});

    public static FloatBuffer floats(float[] values) {
        FloatBuffer b=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(values).position(0);
        return b;
    }

    public static int program(String vs,String fs) {
        int p=glCreateProgram();
        int vertex=shader(GL_VERTEX_SHADER,vs), fragment=shader(GL_FRAGMENT_SHADER,fs);
        glAttachShader(p,vertex);
        glAttachShader(p,fragment);
        glLinkProgram(p);
        glDeleteShader(vertex); glDeleteShader(fragment);
        int[] ok=new int[1];
        glGetProgramiv(p,GL_LINK_STATUS,ok,0);
        if(ok[0]==0) throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }

    private static int shader(int type,String src) {
        int s=glCreateShader(type);
        glShaderSource(s,src);glCompileShader(s);
        int[] ok=new int[1];
        glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0) throw new IllegalStateException(glGetShaderInfoLog(s));
        return s;
    }

    public static int texture(Bitmap bitmap) {
        int[] ids=new int[1];
        glGenTextures(1,ids,0);
        glBindTexture(GL_TEXTURE_2D,ids[0]);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0);
        int error=glGetError();
        if(error!=GL_NO_ERROR) {
            glDeleteTextures(1,ids,0);
            throw new IllegalArgumentException("Texture GL "+error);
        }
        return ids[0];
    }

    public static void free(int texture) { glDeleteTextures(1,new int[]{texture},0); }

    public void begin(float width,float height) {
        glDisable(GL_DEPTH_TEST);glDisable(GL_CULL_FACE);glDisable(GL_SCISSOR_TEST);
        glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        glActiveTexture(GL_TEXTURE0);
        glUseProgram(program);
        glBindBuffer(GL_ARRAY_BUFFER,0);
        glVertexAttribPointer(position,2,GL_FLOAT,false,0,vertices);
        glEnableVertexAttribArray(position);
        glUniform2f(scene,width,height);
        pivot(0,0,0);
    }
    public void pivot(float x,float y,float angle) {
        glUniform4f(pose,x,y,(float)Math.cos(angle),(float)Math.sin(angle));
    }
    public void draw(int texture,float x,float y,float w,float h,float opacity) {
        if(opacity<=0 || texture==0) return;
        glBindTexture(GL_TEXTURE_2D,texture);
        glUniform4f(bounds,x,y,w,h);
        glUniform1f(alpha,opacity);
        glDrawArrays(GL_TRIANGLE_STRIP,0,4);
    }
    public void end(){glDisableVertexAttribArray(position);glDisable(GL_BLEND);}
    public void close(){glDeleteProgram(program);}
}
