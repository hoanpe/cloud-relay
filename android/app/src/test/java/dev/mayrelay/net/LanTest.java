package dev.mayrelay.net;

import static org.junit.Assert.*;
import org.junit.Test;

public class LanTest {
    @Test public void numericPrivateOnly(){
        for(String ip:new String[]{"192.168.0.1","10.1.2.3","172.16.0.8","172.31.255.254"})assertTrue(Lan.allowed(ip));
        for(String ip:new String[]{"","localhost","127.0.0.1","10.001.2.3","10.0.1","100.64.0.1","::1",
                "192.0.2.1","172.32.0.1","192.168.30.598","10.0.0.1:5000","10.0.0.1/secret","10.0.0.1\n"})
            assertFalse(ip,Lan.allowed(ip));
    }
    @Test public void videoAndPCOnly(){
        String ip="192.168.1.10";
        String s="m=video 9 UDP/TLS/RTP/SAVPF 102\r\na=candidate:184 1 UDP 987 "+ip+" 59112 typ host\r\n";
        assertTrue(Lan.validAnswer(s,ip));
        assertFalse(Lan.validAnswer(s+"m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n",ip));
        assertFalse(Lan.validAnswer(s.replace(ip,"192.168.1.2"),ip));
        assertFalse(Lan.validAnswer(s.replace("host","relay"),ip));
        assertEquals("AB CD EF 01 23",Lan.check("abcdef0123456789"));
    }
}
