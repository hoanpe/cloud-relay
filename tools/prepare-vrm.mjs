// Normalize two pinned CC0 files from VRoid Project. No model authoring.
// Pass the two downloaded .vrm files in order, female then male.
import {createHash} from 'node:crypto';
import fs from 'node:fs';
import assert from 'node:assert/strict';
import validator from 'gltf-validator';
const sha=b=>createHash('sha256').update(b).digest('hex');
const originals=[
 ['female','d9ef39f04e54b3684d31a8db47efe4c2537b80f1bc15dedce3ae3d1d2acebda2'],
 ['male','4af2194f90ba846f3b13c00b50b14262419062d2171d17de922bcce2f89979c7']
];
const folder='assets/samples/3d';
fs.mkdirSync(folder,{recursive:true});
const manifest=[];
for (const [i,[id,hash]] of originals.entries()){
 const input=fs.readFileSync(process.argv[2+i]);
 assert.equal(sha(input),hash,'Unexpected source. Verify licensing and contents before changing any pin.');
 const len=input.readUInt32LE(12),data=JSON.parse(input.toString('utf8',20,20+len));
 const bin=Buffer.from(input.subarray(28+len)),{meta}=data.extensions.VRM;
 assert.equal(meta.licenseName,'CC0');
 assert.equal(meta.allowedUserName,'Everyone');
 // The legacy exporter uses Head as the optional root while listing the entire
 // skeleton, including the root and the hips, as joints. Match the other skins.
 assert.equal(data.nodes[2].name,'Root');
 const reachable=new Set(),visit=i=>{reachable.add(i);data.nodes[i].children?.forEach(visit);};
 visit(2);assert.ok(data.skins.every(s=>s.joints.every(j=>reachable.has(j))));
 data.skins[0].skeleton=2;
 // A zero-weight lane has no influence. Clear the stale joint IDs in those lanes.
 const offset=a=>data.bufferViews[a.bufferView].byteOffset+(a.byteOffset??0);
 let cleaned=0;
 for(const mesh of data.meshes){
  const {JOINTS_0,WEIGHTS_0}=mesh.primitives[0].attributes;
  const j=data.accessors[JOINTS_0],w=data.accessors[WEIGHTS_0];
  assert.equal(j.componentType,5123);assert.equal(w.componentType,5126);
  assert.ok(!data.bufferViews[j.bufferView].byteStride&&!data.bufferViews[w.bufferView].byteStride);
  assert.equal(j.count,w.count);
  for(let k=0;k<j.count*4;k++)if(bin.readFloatLE(offset(w)+4*k)===0&&bin.readUInt16LE(offset(j)+2*k)!==0){
   bin.writeUInt16LE(0,offset(j)+2*k);cleaned++;
  }
 }
 const json=Buffer.from(JSON.stringify(data)),size=(json.length+3)&~3;
 const output=Buffer.alloc(28+size+bin.length,32);
 input.copy(output,0,0,20);output.writeUInt32LE(output.length,8);output.writeUInt32LE(size,12);
 json.copy(output,20);input.copy(output,20+size,20+len,28+len);bin.copy(output,28+size);
 const report=await validator.validateBytes(new Uint8Array(output),{maxIssues:500});
 if(report.issues.numErrors)console.error(report.issues.messages.filter(i=>i.severity===0).slice(0,5));
 assert.equal(report.issues.numErrors,0);
 const im=data.images[data.textures[meta.texture].source],view=data.bufferViews[im.bufferView];
 const name='hair-'+id;
 fs.writeFileSync(folder+'/'+name+'.vrm',output);
 manifest.push({id:name,title:meta.title,source:'https://shapeweld.com/free-vrm-models/vroid-hair-sample-'+id,
   originalSha256:hash,sha256:sha(output),thumbnailOffset:28+size+view.byteOffset,thumbnailSize:view.byteLength});
 console.log(name,meta.title,sha(output),output.length,cleaned,'inactive lanes',report.issues.numWarnings,'warnings');
}
fs.writeFileSync(folder+'/sources.json',JSON.stringify(manifest,null,2)+'\n');
