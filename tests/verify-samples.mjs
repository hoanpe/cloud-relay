// Interoperability check only. Loads rig structure without a render context.
// No GPU, canvas, network request or texture decode on the PC.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {Texture} from 'three';
import {GLTFLoader} from 'three/examples/jsm/loaders/GLTFLoader.js';
import {VRMLoaderPlugin} from '@pixiv/three-vrm';
import validator from 'gltf-validator';

const dir='assets/samples/3d';
const robots=JSON.parse(fs.readFileSync(dir+'/cosmic-bot.json','utf8'));
for(const entry of [...JSON.parse(fs.readFileSync(dir+'/sources.json','utf8')),robots]){
 const b=fs.readFileSync(dir+'/'+entry.id+'.vrm');
 assert.equal(createHash('sha256').update(b).digest('hex'),entry.sha256);
 const doc=JSON.parse(b.toString('utf8',20,20+b.readUInt32LE(12)));
 assert.equal(doc.extensions.VRM.meta.licenseName,'CC0');
 assert.equal(doc.extensions.VRM.meta.title,entry.title);
 assert.ok([...doc.images,...doc.buffers].every(v=>!v.uri));
 if(entry.thumbnailOffset!=null)assert.equal(b.readUInt32BE(entry.thumbnailOffset),0x89504e47);
 const audit=await validator.validateBytes(new Uint8Array(b),{maxIssues:1000});
 assert.equal(audit.issues.numErrors,0);
 const byCode={};
 for(const issue of audit.issues.messages)if(issue.severity===1)byCode[issue.code]=(byCode[issue.code]||0)+1;
 const loader=new GLTFLoader();
 loader.register(()=>({name:'LOCAL_RIG_TEST',loadTexture:async()=>new Texture()}));
 loader.register(parser=>new VRMLoaderPlugin(parser));
 const model=await loader.parseAsync(b.buffer.slice(b.byteOffset,b.byteOffset+b.length),'');
 const vrm=model.userData.vrm;
 assert.ok(vrm);
 const robot=entry.id==='cosmic-bot';
 for(const key of ['hips','spine','head','leftHand','rightFoot',...robot?[]:['leftEye','rightEye']])
  assert.ok(vrm.humanoid.getRawBoneNode(key),key);
 for(const key of ['blinkLeft','blinkRight','aa','happy'])assert.ok(vrm.expressionManager.getExpression(key),key);
 const springs=vrm.springBoneManager?.joints?.size||0;
 if(!robot)assert.ok(springs>0);
 console.log(entry.title,'OK',springs,'spring joints. glTF warnings',byCode);
}
