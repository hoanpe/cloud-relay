package dev.mayrelay.tracking;

import static org.junit.Assert.*;
import java.nio.ByteBuffer;
import org.junit.Test;

public class MotionTest {
    @Test public void calibrationDropoutAndRecovery(){
        Motion motion=new Motion();Pose p=new Pose(),out=new Pose();
        p.yaw=.30f;p.jaw=.2f;motion.found(p,1000);
        assertTrue(motion.calibrate(1010));
        motion.sample(1020,out);assertEquals(0,out.yaw,.001);
        p.yaw=.70f;p.jaw=.8f;p.blinkL=.91f;p.gazeY=-.5f;motion.found(p,1100);
        for(int t=1100;t<1450;t+=16)motion.sample(t,out);
        assertTrue(out.yaw>.37f && out.yaw<=.40f);assertTrue(out.blinkL>.9f);
        assertTrue(out.jaw>.85f);assertTrue(out.gazeY<-.5f);
        assertFalse(motion.calibrate(1500));
        motion.sample(1550,out);assertTrue(out.yaw>0 && out.yaw<.37);
        for(int t=1560;t<3300;t+=33)motion.sample(t,out);
        assertEquals(0,out.yaw,.002);assertEquals(0,out.jaw,.002);
        motion.found(p,3300);motion.sample(3316,out);
        assertTrue(out.yaw>0 && out.yaw<.25f);
    }
    @Test public void signsAndChannels(){
        Pose p=new Pose();
        p.matrix(new float[]{.8660254f,0,-.5f,0,0,1,0,0,.5f,0,.8660254f,0,0,0,0,1});
        assertEquals(Math.PI/6,p.yaw,.001);
        p.blend("eyeBlinkRight",.8f);p.blend("mouthSmileRight",.6f);p.blend("mouthSmileLeft",.8f);
        assertEquals(.8f,p.blinkL,.001);assertEquals(0,p.blinkR,.001);assertEquals(.7f,p.smile,.001);
    }
    @Test public void invalidPoseCannotPoisonFilter(){
        Motion m=new Motion();Pose bad=new Pose(),out=new Pose();
        bad.yaw=Float.NaN;bad.jaw=Float.POSITIVE_INFINITY;
        m.found(bad,1000);m.sample(1010,out);
        assertEquals(0,out.yaw,.0001);assertEquals(0,out.jaw,.0001);
        m.expression="wink";m.sample(1400,out);assertTrue(out.blinkL>out.blinkR);
    }
    @Test public void yuvHandlesPaddingPixelStrideAndRotations(){
        Yuv yuv=new Yuv(4,2);
        ByteBuffer y=ByteBuffer.wrap(new byte[]{20,40,60,80,0,100,120,(byte)140,(byte)160});
        ByteBuffer u=ByteBuffer.wrap(new byte[]{(byte)128,0,(byte)128});
        ByteBuffer v=ByteBuffer.wrap(new byte[]{(byte)128,0,(byte)128});
        int[][] expected={{80,60,40,20,160,140,120,100},{20,100,40,120,60,140,80,160},
                {100,120,140,160,20,40,60,80},{160,80,140,60,120,40,100,20}};
        for(int r=0;r<4;r++){
            ByteBuffer b=yuv.convert(y,u,v,5,4,4,2,2,r*90);
            assertEquals(24,b.remaining());
            for(int value:expected[r])for(int k=0;k<3;k++)assertEquals((298*(value-16)+128)>>8,b.get()&255);
        }
        yuv.clear();
    }
}
