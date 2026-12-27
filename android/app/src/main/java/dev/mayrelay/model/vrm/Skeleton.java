package dev.mayrelay.model.vrm;

import dev.mayrelay.tracking.Pose;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Glb.*;
import static dev.mayrelay.tracking.Pose.clip;

final class Skeleton {
    static final class Node {
        final float[] bind,rest=M4.identity(),world=M4.identity(),axes=M4.identity(),inverse=M4.identity();
        final int[] children;
        int parent=-1;
        boolean visible,human;
        float rx,ry,rz;
        Spring spring;
        Node(JSONObject o,int count)throws JSONException,Invalid{
            bind=M4.local(o);
            var list=array(o,"children",count);
            children=new int[list.length()];
            for(int i=0;i<children.length;i++)children[i]=idx(list,i,count);
        }
    }
    static final class Skin {
        final int[] joints;
        final float[][] inverse,poses;
        Skin(Glb g,JSONObject obj,Node[] nodes)throws JSONException,Invalid{
            var ids=array(obj,"joints",256);
            int n=ids.length();require(n>0,"skin");
            joints=new int[n];inverse=new float[n][];poses=new float[n][];
            var a=obj.has("inverseBindMatrices")?g.attr(obj,"inverseBindMatrices",16,n):null;
            require(a==null||a.type==F32,"skin");
            HashSet<Integer> used=new HashSet<>();
            for(int i=0;i<n;i++){
                int id=joints[i]=idx(ids,i,nodes.length);
                require(used.add(id),"skin");
                inverse[i]=M4.identity();poses[i]=M4.identity();
                if(a!=null)for(int j=0;j<16;j++)inverse[i][j]=a.f(i,j);
            }
        }
        void update(Node[] nodes){
            for(int i=0;i<joints.length;i++)M4.mul(poses[i],nodes[joints[i]].world,inverse[i]);
        }
    }
    final Node[] nodes;
    final Skin[] skins;
    final int[] order;
    private final Map<String,Integer> bones=new HashMap<>();
    final int faceZ,head,neck,chest,spine,leftEye,rightEye,armL,armR;
    final float restArmL,restArmR,headY,headX,headZ,bodyHeight;
    final boolean expressionLook;
    int springs;
    private int used;
    private final float[] workA=M4.identity(),workB=M4.identity(),workC=M4.identity();
    private long last;
    Skeleton(Glb glb)throws Invalid,JSONException{
        var root=glb.root;
        JSONArray list=array(root,"nodes",1024);
        nodes=new Node[list.length()];order=new int[nodes.length];
        require(nodes.length>0,"node");
        for(int i=0;i<nodes.length;i++)nodes[i]=new Node(list.getJSONObject(i),nodes.length);
        for(int i=0;i<nodes.length;i++)for(int id:nodes[i].children){
            require(id!=i&&nodes[id].parent<0,"hierarchy");nodes[id].parent=i;
        }
        var scenes=array(root,"scenes",24);
        boolean[] visible=new boolean[nodes.length];
        if(scenes.length()>0){
            var sc=scenes.getJSONObject(opt(root,"scene",0,scenes.length()-1));
            var ids=array(sc,"nodes",nodes.length);
            for(int i=0;i<ids.length();i++){
                int id=idx(ids,i,nodes.length);
                require(nodes[id].parent<0&&!visible[id],"hierarchy");visible[id]=true;
            }
        }else Arrays.fill(visible,true);
        for(int i=0;i<nodes.length;i++)if(nodes[i].parent<0)visit(i,0,visible[i]);
        require(used==nodes.length,"hierarchy");
        var sk=array(root,"skins",64);
        skins=new Skin[sk.length()];
        int joints=0;
        for(int i=0;i<skins.length;i++){
            Skin s=skins[i]=new Skin(glb,sk.getJSONObject(i),nodes);
            joints+=s.joints.length;require(joints<=4096,"complex");
        }
        var human=glb.vrm.getJSONObject("humanoid");
        if(glb.legacy){
            var a=array(human,"humanBones",120);
            for(int i=0;i<a.length();i++){
                var b=a.getJSONObject(i);
                register(b.getString("bone"),b);
            }
        }else{
            var map=human.getJSONObject("humanBones");require(map.length()<=120,"complex");
            var it=map.keys();
            while(it.hasNext()){
                String key=it.next();register(key,map.getJSONObject(key));
            }
        }
        for(String[] chain:new String[][]{
           {"hips","spine","head"},
           {"spine","leftUpperArm","leftLowerArm","leftHand"},
           {"spine","rightUpperArm","rightLowerArm","rightHand"},
           {"hips","leftUpperLeg","leftLowerLeg","leftFoot"},
           {"hips","rightUpperLeg","rightLowerLeg","rightFoot"}}){
            int parent=-1;
            for(String label:chain){
                int id=bone(label);
                require(id>=0&&(parent<0||descends(id,parent)),"humanoid");
                parent=id;
            }
        }
        faceZ=glb.legacy?-1:1;
        head=bone("head");neck=bone("neck");spine=bone("spine");
        chest=bone("upperChest")>=0?bone("upperChest"):bone("chest");
        leftEye=bone("leftEye");rightEye=bone("rightEye");
        armL=bone("leftUpperArm");armR=bone("rightUpperArm");
        restArmL=armDrop(armL,bone("leftLowerArm"));restArmR=armDrop(armR,bone("rightLowerArm"));
        float[] h=nodes[head].rest;headY=h[13];headX=h[12];headZ=h[14];
        bodyHeight=headY-Math.min(nodes[bone("leftFoot")].rest[13],nodes[bone("rightFoot")].rest[13]);
        require(bodyHeight>=.01f&&bodyHeight<1000,"humanoid");
        var look=glb.vrm.optJSONObject(glb.legacy?"firstPerson":"lookAt");
        expressionLook=look!=null&&("expression".equalsIgnoreCase(look.optString("type"))||
                "blendshape".equalsIgnoreCase(look.optString("lookAtTypeName")));
        parseSprings(glb);
        update(new Pose(),0,false);
    }
    private void visit(int id,int depth,boolean active)throws Invalid{
        require(depth<96&&used<nodes.length,"hierarchy");
        Node n=nodes[id];n.visible=active;
        if(n.parent<0)System.arraycopy(n.bind,0,n.rest,0,16);
        else M4.mul(n.rest,nodes[n.parent].rest,n.bind);
        M4.basis(n.rest,n.axes,n.inverse);
        order[used++]=id;
        for(int c:n.children)visit(c,depth+1,active);
    }
    private boolean descends(int id,int ancestor){
        for(int p=nodes[id].parent;p>=0;p=nodes[p].parent)if(p==ancestor)return true;
        return false;
    }
    private int bone(String key){Integer id=bones.get(key);return id==null?-1:id;}
    private void register(String name,JSONObject o)throws Invalid,JSONException{
        int i=idx(o,"node",nodes.length);
        require(!nodes[i].human&&nodes[i].visible&&bones.put(name,i)==null,"humanoid");
        nodes[i].human=true;
    }
    private float armDrop(int upper,int lower){
        float[] a=nodes[upper].rest,b=nodes[lower].rest;
        float x=b[12]-a[12],y=b[13]-a[13];
        float angle=(float)Math.atan2(y,Math.abs(x));
        return -Math.signum(x)*clip(1.36f+angle,0,1.5f);
    }
    private void addSpring(int id,int tail,JSONObject o,boolean old)throws Invalid,JSONException{
        Node n=nodes[id];
        if(n.human||n.spring!=null||nodes[tail].parent!=id)return;
        float[] dir={0,-1,0};
        if(old){
            var d=o.optJSONObject("gravityDir");
            if(d!=null)dir=new float[]{number(d.optDouble("x",0),10),number(d.optDouble("y",-1),10),number(d.optDouble("z",0),10)};
        }else dir=vector(o,"gravityDir",dir);
        require(++springs<=320,"complex");
        n.spring=new Spring(nodes[tail].bind,number(o.optDouble(old?"stiffiness":"stiffness",1),500),
                number(o.optDouble("dragForce",.5),10),number(o.optDouble("gravityPower",0),500),dir);
    }
    private void oldChain(int id,JSONObject o)throws Invalid,JSONException{
        Node n=nodes[id];
        if(n.children.length==0||n.human||n.spring!=null)return;
        addSpring(id,n.children[0],o,true);
        for(int c:n.children)oldChain(c,o);
    }
    private void parseSprings(Glb g)throws Invalid,JSONException{
        var sb=g.legacy?g.vrm.optJSONObject("secondaryAnimation"):g.extensions.optJSONObject("VRMC_springBone");
        if(sb==null)return;
        var groups=array(sb,g.legacy?"boneGroups":"springs",320);
        for(int i=0;i<groups.length();i++){
            var group=groups.getJSONObject(i);
            if(g.legacy){
                var ids=array(group,"bones",320);
                for(int k=0;k<ids.length();k++)oldChain(idx(ids,k,nodes.length),group);
            }else{
                var joints=array(group,"joints",96);
                for(int k=0;k<joints.length();k++){
                    var o=joints.getJSONObject(k);
                    int id=idx(o,"node",nodes.length);
                    if(k+1<joints.length())addSpring(id,idx(joints.getJSONObject(k+1),"node",nodes.length),o,false);
                }
            }
        }
    }
    private void rotation(int id,float pitch,float yaw,float roll){
        if(id<0)return;Node n=nodes[id];
        n.rx=faceZ*pitch;n.ry=yaw;n.rz=-faceZ*roll;
    }
    void update(Pose p,long now,boolean effects){
        float dt=last==0?0:(now-last)*.001f;last=now;
        float breath=effects?(float)Math.sin(now*.0022)*.008f:0;
        rotation(spine,p.pitch*.08f+breath,p.yaw*.08f,p.roll*.09f);
        rotation(chest,p.pitch*.08f,p.yaw*.09f,p.roll*.09f);
        rotation(neck,p.pitch*.24f,p.yaw*.23f,p.roll*.22f);
        rotation(head,p.pitch*(neck<0?.84f:.60f),p.yaw*(neck<0?.83f:.60f),p.roll*(neck<0?.82f:.60f));
        nodes[armL].rz=restArmL;nodes[armR].rz=restArmR;
        if(!expressionLook){
            rotation(leftEye,p.gazeY*.14f,p.gazeX*.18f,0);
            rotation(rightEye,p.gazeY*.14f,p.gazeX*.18f,0);
        }
        for(int id:order){
            Node n=nodes[id];
            float[] local=n.bind;
            if(n.rx!=0||n.ry!=0||n.rz!=0){
                System.arraycopy(n.axes,0,workA,0,16);
                M4.turn(workA,n.rx,n.ry,n.rz);
                M4.mul(workB,n.inverse,workA);M4.mul(workC,n.bind,workB);
                local=workC;
            }
            if(n.parent<0)System.arraycopy(local,0,n.world,0,16);
            else M4.mul(n.world,nodes[n.parent].world,local);
            if(n.spring!=null)n.spring.update(n.world,dt,effects);
        }
        for(Skin skin:skins)skin.update(nodes);
    }
}
