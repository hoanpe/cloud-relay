// Inspect final DEX strings and native layout, not just declarations in the project.
import fs from 'node:fs';
import {unzipSync} from 'fflate';
import {createHash} from 'node:crypto';
import {spawnSync} from 'node:child_process';
import assert from 'node:assert/strict';
const [apk]=process.argv.slice(2);
if(!apk)throw Error('Supply the signed APK path. Put Android Build Tools on PATH.');
const pins=JSON.parse(fs.readFileSync(new URL('../tools/pins.json',import.meta.url)));
const sha=b=>createHash('sha256').update(b).digest('hex');
const blob=fs.readFileSync(apk);
const files=unzipSync(blob,{filter:f=>/\.dex$|\.so$|\.task$|\.vrm$|\.vstage$|^assets\/(notices|2d|3d)\//.test(f.name)});
const dex=Object.entries(files).filter(([name])=>name.endsWith('.dex'));
const has=str=>dex.some(([,data])=>Buffer.from(data.buffer,data.byteOffset,data.length).includes(str));
for(const term of ['Lcom/google/android/datatransport/','Lcom/google/mediapipe/tasks/core/logging/RemoteLoggingClient;',
                   'Lcom/google/mediapipe/tasks/core/logging/TasksStatsProtoLogger;','Landroid/media/projection/MediaProjection;']){
  assert.equal(has(term),false,'Forbidden dependency: '+term);
}
assert.ok(has('Lcom/google/mediapipe/tasks/core/logging/TasksStatsDummyLogger;'));
assert.equal(sha(files['assets/face_landmarker.task']),pins.sha256.landmarker);
const sourceHashes=JSON.parse(fs.readFileSync(new URL('../licenses/sources.json',import.meta.url),'utf8'));
for(const [name,entry] of Object.entries(sourceHashes)){
 if(/^(go[.-]|gradle-)/.test(name))continue;
 const bytes=files['assets/notices/'+name];assert.ok(bytes,name);
 assert.equal(sha(Buffer.from(Buffer.from(bytes).toString('utf8').replaceAll('\r\n','\n'))),entry.sha256LF,name);
}
for(const file of ['notices/LICENSE','notices/THIRD_PARTY_NOTICES.md','2d/LICENSE.txt','3d/LICENSE.txt','3d/CC0-1.0.txt',
 '3d/cosmic-bot.png','3d/cosmic-bot.vrm','3d/hair-male.vrm','3d/hair-female.vrm','2d/suong.vstage','2d/nang.vstage'])
 assert.ok(files['assets/'+file]?.length>0,file);
const abis=new Set();
for(const [name,bytes] of Object.entries(files))if(name.endsWith('.so')){
 const abi=name.split('/')[1];abis.add(abi);
 const b=Buffer.from(bytes.buffer,bytes.byteOffset,bytes.length);
 if(b[4]===2){
   const offset=Number(b.readBigUInt64LE(32)),count=b.readUInt16LE(56),size=b.readUInt16LE(54);
   let segments=0;
   for(let i=0;i<count;i++){
    const p=offset+i*size;if(b.readUInt32LE(p)!==1)continue;
    segments++;assert.ok(b.readBigUInt64LE(p+48)>=16384n,'ELF align '+name);
   }
   assert.ok(segments>0);
 }
}
assert.ok(abis.size>0,'Missing JNI libraries');
if(process.argv[3])assert.deepEqual([...abis].sort(),process.argv[3].split(',').sort(),'Unexpected ABI set');
for(const abi of abis)for(const lib of ['mediapipe_tasks_jni','jingle_peerconnection_so'])
 assert.ok(files['lib/'+abi+'/lib'+lib+'.so']);
const probe=(bin,args)=>{
 const r=spawnSync(bin,args,{windowsHide:true,encoding:'utf8'});
 if(r.error)throw r.error;
 assert.equal(r.status,0,r.stderr||bin);
 return r.stdout;
};
const badging=probe('aapt',['dump','badging',apk]);
assert.match(badging,/sdkVersion:'30'/);
assert.match(badging,/targetSdkVersion:'36'/);
assert.doesNotMatch(badging,/maxSdkVersion:|android\.permission\.(RECORD_AUDIO|WRITE_EXTERNAL_STORAGE|MANAGE_EXTERNAL_STORAGE|READ_MEDIA_IMAGES)/);
probe('zipalign',['-c','-P','16','4',apk]);
console.log('APK OK',sha(blob),blob.length,Array.from(abis).sort().join(','));
console.log(badging.split(/\r?\n/).filter(line=>/uses-permission:|^sdkVersion|^targetSdkVersion/.test(line)).join('\n'));
console.log('Sample packs:',Object.keys(files).filter(k=>/\.(vrm|vstage)$/.test(k)).join(', '));
