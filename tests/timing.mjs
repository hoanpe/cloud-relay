// Synthetic protocol test vectors only. No device performance evidence.
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
import {decode,audit} from '../tools/frame-audit.mjs';
import {summarize} from '../tools/measure.mjs';
const Marker=vm.runInNewContext(readFileSync('receiver/web/timing.js','utf8')+'\nMayStrip');
for(const [word,id] of [[0x80000001,0],[0x80000045,1],[0xbfffffc1,0xffffff]]){
 const px=Uint8Array.from({length:32},(_,i)=>(word&(1<<(31-i)))?245:8);
 const rgba=new Uint8Array(128);
 px.forEach((n,i)=>rgba[4*i+1]=n);
 assert.equal(decode(px),id);assert.equal(Marker.word(rgba,0),id);
 for(let i=0;i<32;i++){
  rgba[4*i+1]=255-px[i];
  assert.equal(Marker.word(rgba,0),-1);
  rgba[4*i+1]=px[i];
 }
}
const v=audit([0xffffff,0,0,2],[0,.033,.066,.1]);
assert.equal(v.duplicates,1);assert.equal(v.missingIds,1);assert.equal(v.resets,0);
const r=summarize([[1,500,40,53,8,1],[2,533,40,86,8,1],[3,580,42,63,6,2],[4,620,33,511,7,0]]);
assert.equal(r.sensorToBrowserFirstObservedMs.n,1);assert.equal(r.sensorToBrowserMs.n,2);
assert.equal(r.acquisitionToBrowserMs.n,1);assert.equal(r.renderToBrowserMs.n,4);
console.log('Frame marker parity, wrap, dropped/repeated IDs and timestamp source separation passed.');
