package dev.mayrelay.model.vrm;

import static dev.mayrelay.model.SafeInput.*;
import org.json.JSONException;

final class VrmModel {
    final String name;
    final boolean legacy;
    final Materials materials;
    final Skeleton skeleton;
    final Expressions expressions;
    final Geometry geometry;
    VrmModel(Glb doc,int textureLimit,boolean small)throws Invalid,JSONException{
        name=doc.title;legacy=doc.legacy;
        skeleton=new Skeleton(doc);
        materials=new Materials(doc,textureLimit,small);
        expressions=new Expressions(doc,doc.root.getJSONArray("nodes"),doc.root.getJSONArray("meshes"));
        geometry=new Geometry(doc,skeleton,materials,expressions,small);
    }
}
