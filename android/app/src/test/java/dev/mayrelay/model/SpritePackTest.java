package dev.mayrelay.model;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import org.junit.Test;

public class SpritePackTest {
    private static SpritePack sample(String id,long limit)throws Exception{
        try(InputStream in=new FileInputStream("../../assets/samples/2d/"+id+".vstage")){
            return SpritePack.load(in,limit);
        }
    }
    @Test public void sampleRigs()throws Exception {
        for(String id:new String[]{"suong","nang"}){
            var model=sample(id,10000000);
            assertEquals(21,model.layers.length);assertEquals(1152,model.height);
            assertTrue(model.pixels<6000000);assertTrue(model.pixels>0);
        }
    }
    @Test public void budgets()throws Exception {
        assertThrows(SafeInput.Invalid.class,()->sample("nang",1000));
        assertThrows(SafeInput.Invalid.class,()->SafeInput.read(new ByteArrayInputStream(new byte[100]),90));
        assertThrows(SafeInput.Invalid.class,()->SpritePack.load(new ByteArrayInputStream(new byte[400]),9999));
    }
    @Test public void zipPaths()throws Exception {
        for(String name:new String[]{"../outside.png","/storage/other.png","data:script","file.js","code.dex","folder/thing.png"}){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(ZipOutputStream z=new ZipOutputStream(bytes)){
                z.putNextEntry(new ZipEntry(name));z.write(new byte[350]);z.closeEntry();
            }
            SafeInput.Invalid e=assertThrows(SafeInput.Invalid.class,()->
                    SpritePack.load(new ByteArrayInputStream(bytes.toByteArray()),9000000));
            assertEquals("path",e.code);
        }
    }
    @Test public void depthAndBounds(){
        byte[] json=("{\"x\":"+"[".repeat(50)+"1"+"]".repeat(50)+"}").getBytes(StandardCharsets.UTF_8);
        assertThrows(SafeInput.Invalid.class,()->SafeInput.json(json,0,json.length,2048));
        assertThrows(SafeInput.Invalid.class,()->SafeInput.png(new byte[16],2000,1024));
        assertThrows(SafeInput.Invalid.class,()->SafeInput.title("abc\u202Edef"));
    }
}
