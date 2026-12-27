package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Glb.*;
import org.json.JSONException;
import org.json.JSONObject;

/** Column-major glTF affine transforms. No Android dependency, no allocation during animation. */
final class M4 {
    static float[] identity(){return new float[]{1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};}
    static void mul(float[] out,float[] a,float[] b){mul(out,0,a,b);}
    static void mul(float[] out,int off,float[] a,float[] b){
        for(int k=0;k<16;k+=4){
            float x=b[k],y=b[k+1],z=b[k+2],w=b[k+3];
            for(int j=0;j<4;j++)out[off+k+j]=a[j]*x+a[j+4]*y+a[j+8]*z+a[j+12]*w;
        }
    }
    static float[] local(JSONObject obj)throws JSONException,Invalid{
        if(obj.has("matrix")){
            require(!obj.has("translation")&&!obj.has("rotation")&&!obj.has("scale"),"node");
            float[] m=vector(obj,"matrix",identity());
            require(m[3]==0&&m[7]==0&&m[11]==0&&m[15]==1,"node");return m;
        }
        float[] t=vector(obj,"translation",0,0,0),s=vector(obj,"scale",1,1,1),r=vector(obj,"rotation",0,0,0,1);
        float x=r[0],y=r[1],z=r[2],w=r[3];
        require(Math.abs(x*x+y*y+z*z+w*w-1)<.01,"node");
        return new float[]{
            (1-2*y*y-2*z*z)*s[0],2*(x*y+z*w)*s[0],2*(x*z-y*w)*s[0],0,
            2*(x*y-z*w)*s[1],(1-2*x*x-2*z*z)*s[1],2*(y*z+x*w)*s[1],0,
            2*(x*z+y*w)*s[2],2*(y*z-x*w)*s[2],(1-2*x*x-2*y*y)*s[2],0,
            t[0],t[1],t[2],1};
    }
    static float length(float x,float y,float z){return (float)Math.sqrt(x*x+y*y+z*z);}
    static void basis(float[] rest,float[] rot,float[] inv)throws Invalid{
        for(int i=0;i<3;i++){
            int k=4*i;float d=length(rest[k],rest[k+1],rest[k+2]);
            require(d>1e-7f&&d<=10000&&Math.abs(rest[12+i])<=10000,"node");
            for(int j=0;j<3;j++)inv[4*j+i]=rot[k+j]=rest[k+j]/d;
        }
    }
    // Rotate the three column vectors in world space while keeping their origin fixed.
    static void turn(float[] m,float x,float y,float z){
        float cx=(float)Math.cos(x),sx=(float)Math.sin(x),cy=(float)Math.cos(y),sy=(float)Math.sin(y);
        float cz=(float)Math.cos(z),sz=(float)Math.sin(z);
        for(int k=0;k<12;k+=4){
            float a=m[k],b=m[k+1],c=m[k+2];
            float d=b*cx-c*sx,e=b*sx+c*cx,f=a*cy+e*sy;
            m[k]=f*cz-d*sz;m[k+1]=f*sz+d*cz;m[k+2]=e*cy-a*sy;
        }
    }
    // Rodrigues' formula, used only for acute angles after the spring cone limit.
    static void align(float[] m,float x,float y,float z,float dot){
        float gain=1/(1+dot);
        for(int i=0;i<12;i+=4){
            float a=m[i],b=m[i+1],c=m[i+2];
            float u=y*c-z*b,v=z*a-x*c,w=x*b-y*a;
            m[i]+=u+gain*(y*w-z*v);m[i+1]+=v+gain*(z*u-x*w);m[i+2]+=w+gain*(x*v-y*u);
        }
    }
    private M4(){}
}
