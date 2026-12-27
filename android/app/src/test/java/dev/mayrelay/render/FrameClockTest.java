package dev.mayrelay.render;

import org.junit.Test;
import static org.junit.Assert.*;

public class FrameClockTest {
    @Test public void chooseLowestRttAndExpire(){
        FrameClock c=new FrameClock();
        assertEquals(255,c.errorWindow(1000));
        c.sample(1000,1700000000010L,1020);
        assertEquals(20,c.errorWindow(1050));
        c.sample(2001,1700000001006L,2011);
        assertEquals(10,c.errorWindow(2015));
        assertEquals((1700000002000L&0xffffff),c.localTime(3000));
        c.sample(3000,1700000002000L,3033);
        assertEquals(10,c.errorWindow(3025));
        assertEquals(255,c.errorWindow(28000));
        c.clear();assertEquals(255,c.errorWindow(28000));
    }
    @Test public void normalizeInvalidAges(){
        int f=FrameClock.flags(4100,4000,14,1);
        assertEquals(22,f>>>19);assertEquals(1,(f>>>17)&3);
        assertEquals(14,(f>>>9)&255);assertEquals(100,f&511);
        assertEquals(511,FrameClock.flags(12000,5000,4,1)&511);
        assertEquals(0,(FrameClock.flags(8,0,4,1)>>>17)&3);
    }
    @Test public void markerParityAndWrap(){
        assertEquals(0x80000001,FrameClock.encode(0));
        assertEquals(0x80000045,FrameClock.encode(1));
        assertEquals(0x80000001,FrameClock.encode(1<<24));
        assertEquals(0xbfffffc1,FrameClock.encode(-1));
    }
}
