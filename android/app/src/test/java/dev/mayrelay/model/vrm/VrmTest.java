package dev.mayrelay.model.vrm;

import static org.junit.Assert.*;
import static dev.mayrelay.model.SafeInput.*;
import dev.mayrelay.tracking.Pose;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class VrmTest {
    private static final String FOLDER="../../assets/samples/3d/";
    private VrmModel sample(String id,boolean small)throws Exception{
        try(var input=new FileInputStream(FOLDER+"hair-"+id+".vrm")){
            return new VrmModel(new Glb(input,32*MIB),1024,small);
        }
    }
    @Test public void cc0RobotFitsLowRamProfile()throws Exception{
        try(var f=new FileInputStream(FOLDER+"cosmic-bot.vrm")){
            var v=new VrmModel(new Glb(f,8*MIB),1024,true);
            assertTrue(v.legacy);assertEquals("Cosmic Bot",v.name);
            assertEquals(7172,v.geometry.triangles);
            assertEquals(4760,v.geometry.vertices);assertEquals(3,v.geometry.parts.length);
            Pose p=new Pose();p.blinkL=p.jaw=.9f;
            float[] w=v.expressions.sample(p,false);
            int dirty=0;
            for(var part:v.geometry.parts)if(part.morph(w))dirty++;
            assertEquals(2,dirty);
        }
    }
    @Test public void skinningAndMapping()throws Exception{
        for(String id:new String[]{"female","male"}){
            VrmModel v=sample(id,false);
            assertTrue(v.legacy);
            assertEquals("female".equals(id)?27068:24858,v.geometry.triangles);
            assertTrue(v.skeleton.springs>0);
            assertTrue(v.geometry.parts.length<25);
            Pose pose=new Pose();
            pose.blinkL=1;pose.gazeX=.5f;pose.jaw=.7f;
            float[] weights=v.expressions.sample(pose,false);
            assertEquals(1,weights[Expressions.RIGHT],0);
            assertEquals(0,weights[Expressions.LEFT],0);
            assertEquals(0,weights[Expressions.BOTH],0);
            int changed=0;
            for(var part:v.geometry.parts){
                assertTrue(part.joints.length<=28&&part.joints.length>0);
                int size=part.positions.capacity()/3;
                assertEquals(size*Geometry.STRIDE,part.attributes.capacity());
                for(int i=0;i<part.count;i++)assertTrue((part.indices.get(i)&65535)<size);
                if(part.morph(weights))changed++;
                assertFalse(part.morph(weights));
            }
            assertTrue(changed>=3);
            Skeleton s=v.skeleton;
            for(int t=0;t<300;t++){
                pose.yaw=.75f*(float)Math.cos(t*.12);pose.roll=.5f*(float)Math.sin(t*.12);
                s.update(pose,17L*t,true);
            }
            for(Skeleton.Node n:s.nodes)for(float x:n.world)assertTrue(Float.isFinite(x));
            pose.clear();s.update(pose,6000,false);
            for(Skeleton.Node n:s.nodes)if(n.spring!=null){
                float[] m=n.world;
                assertEquals(1,M4.length(m[0],m[1],m[2]),.001f);
            }
        }
    }
    @Test public void smallMemory()throws Exception{
        VrmModel v=sample("male",true);
        assertTrue(v.materials.decodedPixels<=3_000_000);
        assertTrue(v.geometry.vertices<=100000);
    }
    // Modify the pinned public sample in memory, leaving its on-disk file intact.
    private interface Change {void accept(JSONObject src)throws Exception;}
    private void invalid(byte[] src,Change change,String code)throws Exception{
        int n=ByteBuffer.wrap(src).order(ByteOrder.LITTLE_ENDIAN).getInt(12);
        JSONObject obj=new JSONObject(new String(src,20,n,StandardCharsets.UTF_8));change.accept(obj);
        byte[] json=obj.toString().getBytes(StandardCharsets.UTF_8);
        int length=(json.length+3)&~3,total=src.length-n+length;
        byte[] head=new byte[20+length];Arrays.fill(head,(byte)32);
        System.arraycopy(src,0,head,0,20);System.arraycopy(json,0,head,20,json.length);
        ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).putInt(8,total).putInt(12,length);
        try(var input=new SequenceInputStream(new ByteArrayInputStream(head),new ByteArrayInputStream(src,20+n,src.length-20-n))){
            Invalid error=assertThrows(Invalid.class,()->new VrmModel(new Glb(input,32*MIB),1024,false));
            assertEquals(code,error.code);
        }
    }
    @Test public void rejectCorruption()throws Exception{
        byte[] src=Files.readAllBytes(Path.of(FOLDER+"hair-female.vrm"));
        invalid(src,o->o.getJSONArray("buffers").getJSONObject(0).put("uri","unused.bin"),"external");
        invalid(src,o->o.getJSONArray("images").getJSONObject(0).put("uri","local.png"),"external");
        invalid(src,o->o.getJSONArray("nodes").getJSONObject(2).getJSONArray("children").put(2),"hierarchy");
        invalid(src,o->o.getJSONArray("accessors").getJSONObject(0).put("count",2147483647),"index");
        invalid(src,o->o.getJSONArray("bufferViews").getJSONObject(0).put("byteOffset",9999999999L),"index");
        invalid(src,o->o.getJSONObject("extensions").remove("VRM"),"vrm");
        invalid(src,o->o.put("extensionsRequired",new JSONArray().put("UNSUPPORTED")),"extension");
        invalid(src,o->o.getJSONArray("skins").getJSONObject(0).getJSONArray("joints").put(0,123456),"index");
        invalid(src,o->o.getJSONArray("meshes").getJSONObject(0).getJSONArray("primitives").getJSONObject(0)
                .put("indices",22_000),"index");
        invalid(src,o->o.getJSONArray("materials").getJSONObject(0).put("alphaMode","invalid"),"material");
        Invalid e=assertThrows(Invalid.class,()->new Glb(new ByteArrayInputStream(src),3*MIB));
        assertEquals("size",e.code);
        e=assertThrows(Invalid.class,()->new Glb(new ByteArrayInputStream(src,0,1000),32*MIB));
        assertEquals("truncated",e.code);
    }
    @Test public void optionalOfficialFixtures()throws Exception{
        String dir=System.getenv("MAY_VRM_SPEC_SAMPLES");org.junit.Assume.assumeTrue(dir!=null);
        String[] ids={"Seed-san","VRM1_Constraint_Twist_Sample","VRMC_materials_mtoon_UV_Animation_Test",
                "VRMC_vrm_expressions_isBinary_Overridden","VRMC_vrm_expressions_isBinary_Overrides"};
        for(String id:ids)try(var in=new FileInputStream(dir+"/"+id+"/vrm/"+id+".vrm")){
            Glb g=new Glb(in,64*MIB);
            VrmModel v=new VrmModel(g,1024,false);
            assertFalse(v.legacy);assertTrue(v.geometry.triangles>0);
            if(id.equals(ids[0])){
                assertTrue(Arrays.stream(g.accessors).anyMatch(a->a.sparseCount>0));
                Pose p=new Pose();p.jaw=1;
                float[] values=v.expressions.sample(p,false);
                assertTrue(Arrays.stream(v.geometry.parts).anyMatch(part->part.morph(values)));
            }
        }
    }
}
