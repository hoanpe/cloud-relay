// Repair one missing JSON padding byte in the existing free Cosmic Bot GLB.
// Leave all geometry, image bytes, rig, face bindings and rights metadata unmodified.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import validator from 'gltf-validator';

const dir='assets/samples/3d/',file=process.argv[2];
if(!file)throw Error('Pass the downloaded original Cosmic Bot VRM as the first argument');
const source=fs.readFileSync(file),hash=b=>createHash('sha256').update(b).digest('hex');
assert.equal(hash(source),'1ad61e3cda6b58b2d0780e42c6310083fbba7ae40585231cbdd855c9f039179e');
const length=source.readUInt32LE(12),boundary=20+length;
const json=JSON.parse(source.toString('utf8',20,boundary));
assert.equal(json.extensions.VRM.meta.licenseName,'CC0');
assert.equal(length%4,3);
const packed=Buffer.concat([source.subarray(0,boundary),Buffer.from(' '),source.subarray(boundary)]);
packed.writeUInt32LE(packed.length,8);
packed.writeUInt32LE(length+1,12);
const report=await validator.validateBytes(new Uint8Array(packed),{maxIssues:1000});
assert.equal(report.issues.numErrors,0);
const entry={id:'cosmic-bot',title:'Cosmic Bot',collection:'100Avatars R3',number:237,
 source:'https://arweave.net/F5RSSZzaf0eOfZYNSbnBT91MT9n6ojTMq5uWSIMkcTU',
 registry:'https://github.com/ToxSam/open-source-avatars/blob/main/data/avatars/100avatars-r3.json',
 originalSha256:hash(source),sha256:hash(packed)};
fs.writeFileSync(dir+'cosmic-bot.vrm',packed);
fs.writeFileSync(dir+'cosmic-bot.json',JSON.stringify(entry,null,2)+'\n');
console.log(entry.title,entry.sha256,report.issues.numWarnings,'warnings');
