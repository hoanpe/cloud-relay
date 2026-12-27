package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Glb.*;
import static dev.mayrelay.model.vrm.Expressions.COUNT;
import java.nio.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Batch triangle primitives by material and vertex streams. Each draw gets
 * at most 28 joints and 65,535 local vertices for baseline GLES 2 hardware. */
final class Geometry {
    static final int PALETTE=28,STRIDE=44;
    static ByteBuffer direct(int size){return ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder());}
    static final class Part {
        int node,skin,count,material;
        int[] joints;
        ByteBuffer attributes;
        ShortBuffer indices;
        FloatBuffer positions;
        float[] base;
        float[][] delta;
        float[] prior,scratch;
        boolean morph(float[] weights){
            if(delta==null)return false;
            boolean changed=false;
            for(int i=0;i<COUNT;i++)if(delta[i]!=null&&Math.abs(weights[i]-prior[i])>.002f){changed=true;break;}
            if(!changed)return false;
            System.arraycopy(base,0,scratch,0,base.length);
            for(int i=0;i<COUNT;i++)if(delta[i]!=null){
                float w=prior[i]=weights[i];if(w<.001f)continue;
                float[] change=delta[i];
                for(int j=0;j<scratch.length;j++)scratch[j]+=w*change[j];
            }
            positions.position(0);positions.put(scratch);positions.position(0);return true;
        }
    }
    final Part[] parts;
    final int triangles,vertices;
    final float top,bottom;
    Geometry(Glb g,Skeleton skeleton,Materials mats,Expressions expr,boolean small)throws JSONException,Invalid{
        Builder builder=new Builder(g,skeleton,mats,expr,small);
        builder.load();
        triangles=builder.tris;vertices=builder.verts;top=builder.top;bottom=builder.bottom;
        require(triangles>0&&vertices>0,"mesh");
        builder.output.sort(Comparator.comparingInt(p->mats.paints[p.material].mode));
        parts=builder.output.toArray(new Part[0]);
    }
    static final class Source {
        final int material;
        final Glb.Access p,n,uv,col,j,w;
        final ArrayList<int[]> indices=new ArrayList<>();
        final Glb.Access[] targets;
        final float[] defaults;
        final ArrayList<Expressions.Binding> bindings=new ArrayList<>();
        Source(Builder b,JSONObject prim,JSONObject attrs,int material,JSONArray weights)throws Invalid,JSONException{
            this.material=material;
            Glb g=b.g;
            p=g.attr(attrs,"POSITION",3,-1);
            require(p.type==F32&&p.count<=b.slots.length,"mesh");
            int count=p.count;
            n=attrs.has("NORMAL")?g.attr(attrs,"NORMAL",3,count):null;
            String uvKey=b.mats.paints[material].texCoord==0?"TEXCOORD_0":"TEXCOORD_1";
            uv=attrs.has(uvKey)?g.attr(attrs,uvKey,2,count):null;
            require(uv!=null||b.mats.paints[material].image<0,"uv");
            col=attrs.has("COLOR_0")?g.accessors[idx(attrs,"COLOR_0",g.accessors.length)]:null;
            require(col==null||((col.width==3||col.width==4)&&col.count==count),"color");
            j=b.skin>=0?g.attr(attrs,"JOINTS_0",4,count):null;
            w=b.skin>=0?g.attr(attrs,"WEIGHTS_0",4,count):null;
            require(j==null||((j.type==U8||j.type==U16)&&!j.normalized),"skin");
            JSONArray t=array(prim,"targets",256);
            targets=new Glb.Access[t.length()];defaults=new float[t.length()];
            require(weights.length()==0||weights.length()==targets.length,"expression");
            for(int i=0;i<targets.length;i++){
                var o=t.getJSONObject(i);
                if(o.has("POSITION")){
                    targets[i]=g.attr(o,"POSITION",3,count);
                    require(targets[i].type==F32,"expression");
                }
                if(weights.length()>0)defaults[i]=number(weights.getDouble(i),2);
            }
            for(var bind:b.expr.bindings)if(bind.owner==(g.legacy?b.mesh:b.node)){
                require(bind.index<targets.length,"expression");
                if(targets[bind.index]!=null)bindings.add(bind);
            }
        }
    }
    private static final class Builder {
        final Glb g;
        final Skeleton skeleton;
        final Materials mats;
        final Expressions expr;
        final boolean small;
        final ArrayList<Part> output=new ArrayList<>();
        final int[] slots,source=new int[65535],toLocal=new int[256],palette=new int[PALETTE+12];
        final short[] elements=new short[98304];
        final float[] tmp=new float[4];
        int node,mesh,skin,joints,used,count,primCount;
        int verts,tris,work,shapeVertices;
        float top=-Float.MAX_VALUE,bottom=Float.MAX_VALUE;
        Source src;
        Builder(Glb g,Skeleton skeleton,Materials mats,Expressions expr,boolean small){
            this.g=g;this.skeleton=skeleton;this.mats=mats;this.expr=expr;this.small=small;
            slots=new int[small?90000:200000];Arrays.fill(toLocal,-1);
        }
        void load()throws JSONException,Invalid{
            JSONArray nodes=g.root.getJSONArray("nodes"),meshes=array(g.root,"meshes",64);
            for(node=0;node<nodes.length();node++){
                JSONObject o=nodes.getJSONObject(node);
                if(!skeleton.nodes[node].visible||!o.has("mesh"))continue;
                skin=o.has("skin")?idx(o,"skin",skeleton.skins.length):-1;
                mesh=idx(o,"mesh",meshes.length());
                JSONObject model=meshes.getJSONObject(mesh);
                JSONArray prims=array(model,"primitives",768);
                JSONArray weights=array(o.has("weights")?o:model,"weights",256);
                Map<String,Source> groups=new LinkedHashMap<>();
                for(int i=0;i<prims.length();i++){
                    var prim=prims.getJSONObject(i);
                    require(++primCount<=1024,"complex");
                    require(opt(prim,"mode",4,6)==4&&!prim.has("extensions"),"primitive");
                    var attrs=prim.getJSONObject("attributes");
                    int material=opt(prim,"material",mats.paints.length-1,mats.paints.length-2);
                    String key=prim.has("targets")?"morph"+i:material+"_"+attrs.toString();
                    Source s=groups.get(key);
                    if(s==null){
                        s=new Source(this,prim,attrs,material,weights);groups.put(key,s);
                    }
                    var indices=prim.has("indices")?g.attr(prim,"indices",1,-1):null;
                    require(indices==null||(!indices.normalized&&(indices.type==U8||indices.type==U16||indices.type==U32)),"index");
                    int length=indices==null?s.p.count:indices.count;
                    require(length>0&&length%3==0,"triangle");
                    tris+=length/3;
                    require(tris<=(small?90000:200000),"complex");
                    int[] ids=new int[length];
                    for(int k=0;k<length;k++){
                        int id=indices==null?k:indices.index(k);
                        require(id>=0&&id<s.p.count,"index");ids[k]=id;
                    }
                    s.indices.add(ids);
                }
                for(Source group:groups.values()){
                    src=group;
                    for(int[] indices:group.indices)
                        for(int t=0;t<indices.length;t+=3)add(indices,t);
                    flush();
                }
            }
        }
        private void extend(int[] tri,int start)throws Invalid{
            if(skin<0)return;
            int max=skeleton.skins[skin].joints.length;
            for(int i=start;i<start+3;i++){
                int id=tri[i];if(slots[id]>0)continue;
                for(int k=0;k<4;k++){
                    float w=src.w.f(id,k);
                    require(w>=0&&w<=1.001,"weights");
                    if(w<=.000001f)continue;
                    int b=(int)src.j.f(id,k);
                    require(b>=0&&b<max,"joint");
                    if(toLocal[b]<0){toLocal[b]=joints;palette[joints++]=b;}
                }
            }
        }
        private void add(int[] tri,int t)throws Invalid{
            if(used+3>source.length||count+3>elements.length)flush();
            int old=joints;
            extend(tri,t);
            if(joints>PALETTE){
                while(joints>old)toLocal[palette[--joints]]=-1;
                flush();extend(tri,t);
            }
            for(int i=t;i<t+3;i++){
                int index=tri[i];
                if(slots[index]==0){source[used]=index;slots[index]=++used;}
                elements[count++]=(short)(slots[index]-1);
            }
        }
        private void flush()throws Invalid{
            if(count==0)return;
            verts+=used;
            require(output.size()<320&&verts<=(small?100000:235000),"complex");
            Part part=new Part();
            part.node=node;part.material=src.material;part.skin=skin;part.count=count;
            part.joints=Arrays.copyOf(palette,joints);
            part.attributes=direct(used*STRIDE);
            part.indices=direct(count*2).asShortBuffer();
            part.indices.put(elements,0,count).position(0);
            float[] pos=new float[used*3];
            for(int i=0;i<used;i++)putVertex(source[i],pos,3*i,part.attributes);
            part.attributes.flip();
            for(int i=0;i<src.defaults.length;i++)if(src.defaults[i]!=0&&src.targets[i]!=null)
                accumulate(src.targets[i],src.defaults[i],pos);
            for(var bind:src.bindings){
                if(part.delta==null)part.delta=new float[COUNT][];
                float[] channel=part.delta[bind.channel];
                if(channel==null){
                    shapeVertices+=used;
                    require(shapeVertices<=(small?300000:850000),"memory");
                    channel=part.delta[bind.channel]=new float[used*3];
                }
                accumulate(src.targets[bind.index],bind.strength,channel);
            }
            if(part.delta!=null){
                boolean any=false;
                for(int i=0;i<COUNT;i++)if(part.delta[i]!=null){
                    boolean change=false;
                    for(float x:part.delta[i])if(Math.abs(x)>.0000001f){change=true;break;}
                    if(!change)part.delta[i]=null;else any=true;
                }
                if(any){
                    part.base=pos;part.prior=new float[COUNT];part.scratch=new float[pos.length];
                }else part.delta=null;
            }
            part.positions=direct(used*12).asFloatBuffer();part.positions.put(pos);part.positions.position(0);
            output.add(part);
            for(int i=0;i<used;i++)slots[source[i]]=0;
            for(int i=0;i<joints;i++)toLocal[palette[i]]=-1;
            used=count=joints=0;
        }
        private void accumulate(Glb.Access a,float weight,float[] out)throws Invalid{
            work+=used;require(work<=2_500_000,"complex");
            for(int i=0;i<used;i++)for(int j=0;j<3;j++)out[3*i+j]+=a.f(source[i],j)*weight;
        }
        private void putVertex(int id,float[] pos,int at,ByteBuffer buffer)throws Invalid{
            float x=pos[at]=src.p.f(id,0),y=pos[at+1]=src.p.f(id,1),z=pos[at+2]=src.p.f(id,2);
            float[] m=skeleton.nodes[node].rest;
            float worldY=m[1]*x+m[5]*y+m[9]*z+m[13];
            top=Math.max(top,worldY);bottom=Math.min(bottom,worldY);
            if(src.n==null)buffer.putFloat(0).putFloat(0).putFloat(skeleton.faceZ);
            else for(int i=0;i<3;i++)buffer.putFloat(src.n.f(id,i));
            float u=src.uv==null?0:src.uv.f(id,0),v=src.uv==null?0:src.uv.f(id,1);
            var paint=mats.paints[src.material];u*=paint.scale[0];v*=paint.scale[1];
            buffer.putFloat(paint.offset[0]+u*paint.cos-v*paint.sin);
            buffer.putFloat(paint.offset[1]+u*paint.sin+v*paint.cos);
            if(src.col==null)buffer.putInt(-1);
            else for(int i=0;i<4;i++){
                float value=i<src.col.width?src.col.f(id,i):1;
                require(value>=0&&value<=1.001f,"color");
                buffer.put((byte)Math.round(255*(i==3?value:Materials.gamma(value))));
            }
            if(skin<0)buffer.putInt(0).putFloat(1).putFloat(0).putFloat(0).putFloat(0);
            else{
                float sum=0;
                for(int i=0;i<4;i++){
                    float w=src.w.f(id,i);
                    tmp[i]=w>.000001f?w:0;sum+=tmp[i];
                    int local=tmp[i]==0?0:toLocal[(int)src.j.f(id,i)];
                    require(local>=0&&local<joints,"joint");buffer.put((byte)local);
                }
                require(sum>.00001f,"weights");
                for(int i=0;i<4;i++)buffer.putFloat(tmp[i]/sum);
            }
        }
    }
}
