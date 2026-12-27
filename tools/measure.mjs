// Collect only numeric video statistics. No SDP, secret, IP, camera image or device ID in output.
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
export const summary=values=>{
 const v=values.filter(Number.isFinite).sort((a,b)=>a-b);
 if(!v.length)return null;
 const q=p=>v[Math.max(0,Math.ceil(v.length*p)-1)],avg=v.reduce((x,y)=>x+y,0)/v.length;
 return {n:v.length,min:v[0],p05:q(.05),p50:q(.5),p95:q(.95),max:v.at(-1),mean:+avg.toFixed(2),
  fractionBelow150:+(v.filter(n=>n<150).length/v.length).toFixed(4)};
};
export function summarize(points){
 const delay=[],face=[],arrival=[],rtt=[],uncertainty=[],isolated=[],bounds=[];
 let invalid=0,repeated=0,lastKey=null;
 for(const [id,display,diff,age,clock,kind] of points){
  if(!Number.isInteger(id)||!Number.isFinite(display)||!Number.isFinite(diff)||diff<0||diff>5000||clock>=255){invalid++;continue;}
  delay.push(diff);rtt.push(clock);
  // Midpoint uncertainty plus 2 ms for timestamp rounding. Timer jitter and clock drift are not bounded here.
  let e=Math.ceil(clock/2)+2;
  uncertainty.push(e);
  if(kind===0||age>=511)continue;
  if(kind===1){
   face.push(diff+age);bounds.push(diff+age+e);
   const key=display-diff-age;
   if(lastKey!==null&&Math.abs(key-lastKey)<=2)repeated++;
   else isolated.push(diff+age);
   lastKey=key;
  }else if(kind===2)arrival.push(diff+age);
 }
 return {points:points.length,invalid,renderToBrowserMs:summary(delay),sensorToBrowserMs:summary(face),
   sensorToBrowserFirstObservedMs:summary(isolated),samePoseSampleAgain:repeated,
   acquisitionToBrowserMs:summary(arrival),httpClockPollMs:summary(rtt),clockHalfWidthMs:summary(uncertainty),
   sensorPlusClockHalfWidthMs:summary(bounds)};
}
export async function sample(){
 const res=await fetch('http://127.0.0.1:58641/local/control',{method:'POST',headers:{
 'X-May-Local':'1','Content-Type':'application/json'},body:'{"command":"status"}',signal:AbortSignal.timeout(1900)});
 if(!res.ok)throw Error('Receiver status '+res.status);
 const {state,stats,viewer}=await res.json();
 return {state,viewer,stats};
}
export function save(file,points){
 const all=summarize(points);
 fs.writeFileSync(file+'.csv','frame_id,relative_browser_ms,render_to_browser_ms,source_age_ms,clock_rtt_ms,source_class\n'+
    points.map(([id,time,...rest])=>[id,time-points[0][1],...rest].join(',')).join('\n')+'\n');
 fs.writeFileSync(file+'.json',JSON.stringify(all,null,2)+'\n');
 return all;
}
export const pause=ms=>new Promise(resolve=>setTimeout(resolve,ms));
if(process.argv[1]&&path.resolve(process.argv[1])===fileURLToPath(import.meta.url)){
 const seconds=Number(process.argv[2]||35),file=process.argv[3]||'out/timing';
 if(!Number.isFinite(seconds)||seconds<=0||seconds>180)throw Error('Expected 1 to 180 seconds');
 fs.mkdirSync(path.dirname(file),{recursive:true});
 const begin=Date.now(),seen=new Set(),points=[];
 while(Date.now()-begin<seconds*1000){
  const {stats}=await sample();
  for(const row of stats?.timing||[]){
   if(row.length!==6||seen.has(row[1]))continue;
   seen.add(row[1]);points.push(row);
  }
  await pause(260);
 }
 const result=save(file,points);
 console.log(JSON.stringify(result,null,2));
 if(!points.length)process.exitCode=2;
}
