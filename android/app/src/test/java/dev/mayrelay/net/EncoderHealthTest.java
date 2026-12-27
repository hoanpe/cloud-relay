package dev.mayrelay.net;

import org.junit.Test;
import static org.junit.Assert.*;

public class EncoderHealthTest {
    @Test public void ignoreNetworkAndUnknownCounters(){
        var h=new EncoderHealth();
        assertFalse(h.stalled(0,true,-1));
        assertFalse(h.stalled(9000,true,-1));
        assertFalse(h.stalled(10000,false,42));
        assertFalse(h.stalled(20500,true,42));
        assertFalse(h.stalled(28500,true,43));
    }
    @Test public void detectNoFramesAndResume(){
        var h=new EncoderHealth();
        assertFalse(h.stalled(50,true,0));
        assertFalse(h.stalled(8549,true,0));
        assertTrue(h.stalled(8550,true,0));
        assertFalse(h.stalled(8700,true,12));
        assertFalse(h.stalled(9000,true,13));
        assertTrue(h.stalled(17600,true,13));
        assertFalse(h.stalled(21000,false,13));
    }
}
