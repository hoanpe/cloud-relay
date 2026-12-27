package dev.mayrelay.model.vrm;

import static dev.mayrelay.tracking.Pose.clip;
import static dev.mayrelay.model.vrm.M4.length;

/** A damped tail in model space. Each step preserves segment length and bounds
 * angular deflection. Collider, centre-space and node-constraint solvers are out of scope. */
final class Spring {
    private final float dx,dy,dz,stiffness,drag,gx,gy,gz;
    private float x,y,z,vx,vy,vz;
    private boolean initialized;
    Spring(float[] child,float stiffness,float drag,float gravity,float[] dir){
        dx=child[12];dy=child[13];dz=child[14];
        this.stiffness=clip(stiffness,.1f,25);this.drag=clip(drag,.01f,1);
        float k=clip(gravity,0,3)/Math.max(.001f,length(dir[0],dir[1],dir[2]));
        gx=dir[0]*k;gy=dir[1]*k;gz=dir[2]*k;
    }
    void update(float[] m,float dt,boolean active){
        float ax=m[0]*dx+m[4]*dy+m[8]*dz,ay=m[1]*dx+m[5]*dy+m[9]*dz,az=m[2]*dx+m[6]*dy+m[10]*dz;
        float len=length(ax,ay,az);
        if(!active||dt<=0||dt>.15f||len<.0002f||!initialized){
            x=m[12]+ax;y=m[13]+ay;z=m[14]+az;vx=vy=vz=0;
            initialized=active;return;
        }
        // Use small substeps when rendering at 15 or 24 Hz.
        int steps=(int)Math.ceil(dt*80);
        float h=dt/steps,freq=11+stiffness*3,k=freq*freq;
        float damping=(float)Math.exp(-(3+drag*32+freq*.25)*h);
        float bx=0,by=0,bz=0;
        for(int i=0;i<steps;i++){
            vx=(vx+((m[12]+ax-x)*k+gx)*h)*damping;
            vy=(vy+((m[13]+ay-y)*k+gy)*h)*damping;
            vz=(vz+((m[14]+az-z)*k+gz)*h)*damping;
            bx=x+h*vx-m[12];by=y+h*vy-m[13];bz=z+h*vz-m[14];
            float r=Math.min(1,len*.54f/Math.max(.000001f,length(bx-ax,by-ay,bz-az)));
            bx=ax+r*(bx-ax);by=ay+r*(by-ay);bz=az+r*(bz-az);
            float scale=len/Math.max(.000001f,length(bx,by,bz));
            bx*=scale;by*=scale;bz*=scale;
            float nx=m[12]+bx,ny=m[13]+by,nz=m[14]+bz;
            vx=clip((nx-x)/h,-1.3f,1.3f);vy=clip((ny-y)/h,-1.3f,1.3f);vz=clip((nz-z)/h,-1.3f,1.3f);
            x=nx;y=ny;z=nz;
        }
        float s=1/(len*len);
        M4.align(m,(ay*bz-az*by)*s,(az*bx-ax*bz)*s,(ax*by-ay*bx)*s,(ax*bx+ay*by+az*bz)*s);
    }
}
