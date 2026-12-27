package dev.mayrelay.model.vrm;

import java.io.*;
import dev.mayrelay.tracking.Pose;

/** CPU-only interoperability check. No renderer or display code. */
public final class InspectVrm {
    public static void main(String[] args){
        int failures=0;
        for(String path:args){
            File f=new File(path);
            try(InputStream in=new FileInputStream(f)){
                VrmModel v=new VrmModel(new Glb(in,64*1024*1024),1024,false);
                Geometry g=v.geometry;
                Skeleton s=v.skeleton;
                Pose p=new Pose();p.jaw=.8f;p.blinkL=1;p.smile=.25f;p.roll=.25f;p.yaw=.4f;
                int changed=0;
                for(int i=0;i<45;i++){
                    s.update(p,i*33L,true);
                    float[] w=v.expressions.sample(p,s.expressionLook);
                    for(var part:g.parts)if(part.morph(w))changed++;
                }
                System.out.printf("%s VRM %s · %d tris · %d vertices · %d batches · %d with morph changes · %d springs · %d px · head %.3f · height %.3f · top %.3f%n",
                    f.getName(),v.legacy?"0.x":"1.0",g.triangles,g.vertices,g.parts.length,changed,s.springs,
                    v.materials.decodedPixels,s.headY,s.bodyHeight,g.top);
            }catch(Exception e){
                failures++;System.err.println(f.getName());e.printStackTrace();
            }
        }
        if(failures>0)System.exit(1);
    }
}
