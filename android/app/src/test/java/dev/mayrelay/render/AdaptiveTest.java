package dev.mayrelay.render;

import static org.junit.Assert.*;
import org.junit.Test;

public class AdaptiveTest {
    static Adaptive.Load good(){
        var m=new Adaptive.Load();m.delivered=30;m.thermal=0;return m;
    }
    @Test public void hysteresisAndRecovery(){
        Adaptive controller=new Adaptive(3);var m=good();m.live=true;m.loss=.12;
        for(int i=0;i<9;i++)assertFalse(controller.tick(m,controller.current(),true));
        assertTrue(controller.tick(m,controller.current(),true));
        assertEquals(480,controller.current().height);
        m.loss=.01;m.rtt=26;
        for(int i=0;i<48;i++)assertFalse(controller.tick(m,controller.current(),true));
        assertTrue(controller.tick(m,controller.current(),true));
        assertEquals(720,controller.current().height);
        for(int i=0;i<90;i++)assertFalse(controller.tick(m,controller.current(),true));
    }
    @Test public void manualNeverChanges(){
        Adaptive c=new Adaptive(4);var m=good();m.thermal=4;m.lowMemory=true;
        for(int i=0;i<60;i++)assertFalse(c.tick(m,c.current(),false));
        assertEquals("memory",c.warning());assertEquals(4,c.index());
    }
    @Test public void limitsAndUnknowns(){
        var c=new Adaptive(4);var m=good();m.gpuMs=-1;
        for(int i=0;i<180;i++)assertFalse(c.tick(m,c.current(),true));
        m.gpuMs=40;
        for(int i=0;i<6;i++)c.tick(m,c.current(),true);
        assertEquals("gpu",c.warning());assertEquals(3,c.index());
        m.thermal=5;
        for(int i=0;i<90;i++)c.tick(m,c.current(),true);
        assertEquals(0,c.index());
        assertEquals(15,c.current().fps);
    }
    @Test public void receiverBackpressure(){
        var c=new Adaptive(5);var m=good();m.live=true;m.delivered=60;m.encoded=60;
        for(int i=0;i<18;i++)assertFalse(c.tick(m,c.current(),true));
        m.receiveFps=35;
        for(int i=0;i<5;i++)c.tick(m,c.current(),true);
        assertEquals(4,c.index());assertEquals("receiver",c.warning());
        m.receiveFps=30;m.receiveMs=322;
        for(int i=0;i<14;i++)c.tick(m,c.current(),true);
        assertEquals(3,c.index());
        c.reset(5);
        for(int i=0;i<30;i++)assertFalse(c.tick(m,c.current(),false));
        assertEquals(5,c.index());assertEquals("receiver",c.warning());
        m.live=false;
        for(int i=0;i<6;i++)assertFalse(c.tick(m,c.current(),true));
        assertEquals("",c.warning());
    }
    @Test public void dimensionsAndClamps(){
        Quality q=new Quality(480,120,5);
        assertEquals(854,q.width);assertEquals(60,q.fps);assertEquals(200,q.kbps);
        assertThrows(IllegalArgumentException.class,()->new Quality(812,10,2400));
    }
}
