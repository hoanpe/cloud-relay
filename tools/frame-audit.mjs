// Count visible phoneside frame IDs, not declared file FPS. Only for full-frame,
// uncropped "Frame test" recordings. ffmpeg/ffprobe must be on PATH.
import {spawnSync} from 'node:child_process';
import {writeFileSync} from 'node:fs';
import {pathToFileURL} from 'node:url';
export function decode(row) {
  if(row.length!==32)return null;
  let word=0;
  for(const x of row) {
    if (x>94&&x<162)return null;
    word=(word<<1)|(x>=162?1:0);
  }
  if((word>>>30)!==2 || (word&3)!==1)return null;
  const id=(word>>>6)&0xffffff;
  let check=0;
  for(let i=0;i<24;i+=4)check^=(id>>>i)&15;
  return check===((word>>>2)&15)?id:null;
}
const round=x=>Math.round(1000*x)/1000;
export function audit(ids,times) {
  let missing=0,duplicates=0,invalid=0,resets=0,prev,first,last,advances=0;
  const histogram={};
  for(let i=0;i<ids.length;i++){
    const id=ids[i];
    if(id==null){invalid++;continue;}
    first??=id;
    if(prev!==undefined){
      const step=(id-prev+0x1000000)%0x1000000;
      if(step===0) duplicates++;
      else if(step>9000) resets++;
      else {advances++;missing+=step-1;}
      const bin=step<=5?String(step):'>5';
      histogram[bin]=(histogram[bin]||0)+1;
    }
    last=prev=id;
  }
  let dt=times.at(-1)-times[0];
  const valid=ids.length-invalid;
  return {decodedVideoFrames:ids.length,validIds:valid,unreadable:invalid,
    firstId:first??null,lastId:last??null,duplicates,missingIds:missing,resets,
    distinctPresentations:valid-duplicates,stepHistogram:histogram,
    sampleSeconds:round(dt),meanChangeHz:dt>0?round(advances/dt):null,
    recordingSampleHz:dt>0?round((ids.length-1)/dt):null};
}
function run(cmd,args){
 const p=spawnSync(cmd,args,{maxBuffer:128*1024*1024,windowsHide:true});
 if(p.error)throw p.error;
 if(p.status!==0)throw Error(p.stderr.toString().slice(-600));
 return p.stdout;
}
export function analyze(file){
 const data=run('ffmpeg',['-loglevel','error','-i',file,'-map','0:v:0',
   '-vf','crop=iw*0.9:ih*0.03:iw*0.05:ih*0.887,scale=32:1:flags=area,format=gray',
   '-fps_mode','passthrough','-f','rawvideo','pipe:1']);
 const pts=run('ffprobe',['-v','error','-select_streams','v:0','-show_entries','frame=best_effort_timestamp_time',
  '-of','csv=p=0',file]).toString().trim().split(/\r?\n/).filter(s=>s.trim()).map(s=>Number.parseFloat(s));
 if(pts.length*32!==data.length || !pts.every(Number.isFinite))throw Error('PTS / marker row mismatch');
 const ids=pts.map((_,i)=>decode(data.subarray(i*32,i*32+32)));
 return {summary:audit(ids,pts),csv:'recorded_pts_s,android_frame_id\n'+ids.map((id,i)=>pts[i]+','+(id??'')).join('\n')+'\n'};
}
if(process.argv[1] && pathToFileURL(process.argv[1]).href===import.meta.url){
 const file=process.argv[2];
 if(!file)throw Error('node tools/frame-audit.mjs <full-frame-clip> [csv path]');
 const {summary,csv}=analyze(file);
 console.log(JSON.stringify(summary,null,2));
 if(process.argv[3])writeFileSync(process.argv[3],csv);
 if(!summary.validIds||summary.unreadable>summary.decodedVideoFrames*0.01||summary.resets)process.exitCode=2;
}
