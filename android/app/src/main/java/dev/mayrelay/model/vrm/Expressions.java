package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import static dev.mayrelay.model.vrm.Glb.*;
import static dev.mayrelay.tracking.Pose.weight;
import dev.mayrelay.tracking.Pose;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Preset names in both versions map to a small common set of morph weights. */
final class Expressions {
    static final int LEFT=0,RIGHT=1,BOTH=2,AA=3,HAPPY=4,SURPRISE=5,RELAXED=6,
            LOOK_L=7,LOOK_R=8,LOOK_UP=9,LOOK_DOWN=10,JOY=11,COUNT=12;
    static final class Binding {
        final int owner,index,channel;
        final float strength;
        Binding(int owner,int index,int channel,float strength){
            this.owner=owner;this.index=index;this.channel=channel;this.strength=strength;
        }
    }
    final ArrayList<Binding> bindings=new ArrayList<>();
    final boolean legacy;
    private final boolean[] present=new boolean[COUNT],binary=new boolean[COUNT];
    private final int[] eyelids=new int[COUNT],mouth=new int[COUNT],look=new int[COUNT];
    private final float[] values=new float[COUNT];
    private int budget=3072;

    Expressions(Glb g,JSONArray nodes,JSONArray meshes)throws Invalid,JSONException{
        legacy=g.legacy;
        if(legacy){
            var master=g.vrm.optJSONObject("blendShapeMaster");if(master==null)return;
            var groups=array(master,"blendShapeGroups",256);
            for(int i=0;i<groups.length();i++){
                JSONObject o=groups.getJSONObject(i);String key=o.optString("presetName","unknown");
                read("unknown".equalsIgnoreCase(key)?o.optString("name"):key,o,nodes,meshes);
            }
        }else{
            var expr=g.vrm.optJSONObject("expressions");if(expr==null)return;
            var preset=expr.optJSONObject("preset");if(preset==null)return;
            require(preset.length()<=64,"complex");
            var keys=preset.keys();
            while(keys.hasNext()){
                String key=keys.next();read(key,preset.getJSONObject(key),nodes,meshes);
            }
        }
    }
    private static int override(String s){return switch(s){case "block" -> 2;case "blend" -> 1;default -> 0;};}
    private void read(String key,JSONObject o,JSONArray nodes,JSONArray meshes)throws Invalid,JSONException{
        int ch=switch(key.toLowerCase(Locale.ROOT)){
            case "blinkleft","blink_l" -> LEFT;
            case "blinkright","blink_r" -> RIGHT;
            case "blink" -> BOTH;
            case "aa","a" -> AA;
            case "happy","fun","smile" -> HAPPY;
            case "joy" -> JOY;
            case "surprised","surprise" -> SURPRISE;
            case "relaxed" -> RELAXED;
            case "lookleft" -> LOOK_L;
            case "lookright" -> LOOK_R;
            case "lookup" -> LOOK_UP;
            case "lookdown" -> LOOK_DOWN;
            default -> -1;
        };
        JSONArray binds=array(o,legacy?"binds":"morphTargetBinds",256);
        budget-=binds.length();require(budget>=0,"complex");
        for(int i=0;i<binds.length();i++){
            JSONObject b=binds.getJSONObject(i);
            int owner=legacy?idx(b,"mesh",meshes.length()):idx(b,"node",nodes.length());
            int mesh=legacy?owner:idx(nodes.getJSONObject(owner),"mesh",meshes.length());
            var prim=meshes.getJSONObject(mesh).getJSONArray("primitives").getJSONObject(0);
            int index=idx(b,"index",array(prim,"targets",256).length());
            float strength=number(b.getDouble("weight"),legacy?100:1)/(legacy?100:1);
            require(strength>=0,"expression");
            if(ch>=0&&strength>0)bindings.add(new Binding(owner,index,ch,strength));
        }
        if(ch<0||binds.length()==0)return;
        present[ch]=true;binary[ch]=o.optBoolean("isBinary",false);
        eyelids[ch]=override(o.optString("overrideBlink"));mouth[ch]=override(o.optString("overrideMouth"));
        look[ch]=override(o.optString("overrideLookAt"));
    }
    private static float effect(int op,float value){
        return op==2&&value>0?1:op==1?value:0;
    }
    private float output(int ch,float v){return binary[ch]?v>.5f?1:0:weight(v);}
    float[] sample(Pose p,boolean useLook){
        // Pose sides refer to the preview. The rig's anatomical right is at screen left.
        values[LEFT]=p.blinkR;values[RIGHT]=p.blinkL;
        values[BOTH]=present[LEFT]&&present[RIGHT]?0:Math.max(p.blinkL,p.blinkR);
        values[AA]=p.jaw;
        values[HAPPY]=p.smile*(1-.42f*p.jaw);
        values[JOY]=present[HAPPY]?0:values[HAPPY];
        values[SURPRISE]=weight(p.brow)*(.35f+.65f*p.jaw);
        values[RELAXED]=weight(-p.brow);
        values[LOOK_L]=useLook?weight(p.gazeX):0;values[LOOK_R]=useLook?weight(-p.gazeX):0;
        values[LOOK_UP]=useLook?weight(-p.gazeY):0;values[LOOK_DOWN]=useLook?weight(p.gazeY):0;
        float b=0,m=0,l=0;
        for(int i=0;i<COUNT;i++){
            float v=values[i]=present[i]?output(i,values[i]):0;
            b+=effect(eyelids[i],v);m+=effect(mouth[i],v);l+=effect(look[i],v);
        }
        for(int i=0;i<COUNT;i++){
            float suppress=i<=BOTH?b:i==AA?m:i>=LOOK_L&&i<=LOOK_DOWN?l:0;
            if(suppress>0)values[i]*=binary[i]?0:1-weight(suppress);
        }
        return values;
    }
}
