// Run in the foreground with a single USB test device and a paired OBS Browser Source.
// Does not launch the app, grant permissions, start a camera, or control any other package.
import {execFileSync} from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import {performance} from 'node:perf_hooks';
import {pause,sample,save} from './measure.mjs';
import {readTable,summarizeRun} from './run-stats.mjs';
const [duration,prefix,...flags]=process.argv.slice(2),seconds=Number(duration);
if(!prefix||!Number.isInteger(seconds)||seconds<5||seconds>3600||flags.some(x=>x!=='--stop-test'))
 throw Error('node tools/soak.mjs <seconds> <new output prefix> [--stop-test]');
const destination=suffix=>prefix+'-'+suffix;
const app='dev.mayrelay';
const adb=(...args)=>execFileSync('adb',args,{encoding:'utf8',windowsHide:true,timeout:3400,stdio:['ignore','pipe','pipe']}).trim();
const serial=adb('-d','get-serialno');
if(!serial||serial==='unknown')throw Error('Connect exactly one USB test phone');
const shell=(...args)=>adb('-s',serial,'shell',...args);
const pid=shell('pidof',app);
if(!/^\d+$/.test(pid))throw Error('Start the test APK');
const readPhone=()=>shell('run-as',app,'cat','cache/may-timing.csv');
const phoneCsv=readPhone(),header=phoneCsv.split(/\r?\n/)[0],first=readTable(phoneCsv).at(-1);
if(!header.startsWith('elapsed_ms,format,')||!first?.frames||first.encoded<0)throw Error('Enable the diagnostic strip and wait for a live sample');
const initial=await sample();
if(initial.state!=='paired'||initial.viewer!=='obs'||initial.stats?.state!=='connected'||!initial.stats.decoded)
 throw Error('OBS is not receiving a paired stream');
if(flags.includes('--stop-test'))console.log('The test app process will be stopped on exit, only if its PID still matches.');
fs.mkdirSync(path.dirname(prefix),{recursive:true});
const pcFile=destination('browser.csv'),phoneFile=destination('phone.csv');
fs.writeFileSync(pcFile,'elapsed_ms,width,height,fps,decoded,dropped,lost,kbps,processing_ms,buffer_ms,rtt_ms,state\n',{flag:'wx'});
fs.writeFileSync(phoneFile,header+'\n',{flag:'wx'});
const begin=performance.now(),elapsed=()=>Math.round(performance.now()-begin);
let nextPhone=0,nextPrint=0,lastPhone=first.elapsed_ms,phoneAt=0,latest=first;
let interrupted=false,reason='',lastValid=0,overload=0,prev=initial.stats.decoded,changing=0;
let gaps=0,resets=0,maxGap=0,polls=0,valid=0;
const numbers=[],sampled=new Set();
const number=v=>Number.isFinite(v)?v:'';
const firstFrame=initial.stats.decoded;
process.on('SIGINT',()=>{interrupted=true;});
const recordPhone=()=>{
 const lines=readPhone().split(/\r?\n/);
 if(lines[0]!==header)throw Error('unexpected header');
 const good=lines.slice(1).filter(line=>/^\d+,[A-Za-z0-9._-]+,/.test(line)&&line.split(',').length===header.split(',').length&&
   line.length<600&&+line.split(',',1)[0]>lastPhone);
 if(good.length){
  const raw=good.join('\n')+'\n';
  latest=readTable(header+'\n'+raw).at(-1);
  fs.appendFileSync(phoneFile,raw);
  phoneAt=elapsed();lastPhone=latest.elapsed_ms;
 }
};
try{
 for(;;){
  const before=elapsed();
  if(interrupted){reason='operator stop';break;}
  let state='unavailable',stats={};
  try{
    const r=await sample();
    stats=r.stats||{};
    state=r.state==='paired'&&r.viewer==='obs'&&stats.state==='connected'?'live':'disconnected';
  }catch{}
  polls++;
  const t=elapsed();
  if(state==='live'&&Number.isFinite(stats.decoded)){
    maxGap=Math.max(maxGap,t-lastValid);
    valid++;lastValid=t;
    if(stats.decoded<prev)resets++;
    if(stats.decoded!==prev)changing=t;
    prev=stats.decoded;
    overload=stats.processingMs>900||stats.bufferMs>900?overload+1:0;
  }else gaps++;
  const sampleLine=[t,...[stats.width,stats.height,stats.fps,stats.decoded,stats.dropped,stats.lost,
       stats.kbps,stats.processingMs,stats.bufferMs,stats.rttMs].map(number),state].join(',');
  fs.appendFileSync(pcFile,sampleLine+'\n');
  for(const item of stats.timing||[]){
    if(!Array.isArray(item)||item.length!==6||!item.every(Number.isFinite)||sampled.has(item[1]))continue;
    sampled.add(item[1]);numbers.push(item);
  }
  if(t>=nextPhone){
    try{recordPhone();}catch{}
    nextPhone=t+5200;
  }
  if(t>=nextPrint){
   console.log(JSON.stringify({elapsed:t,phoneFps:latest.fps,encoded:latest.enc_fps,tracking:latest.tracking,
    percent:latest.battery_pct,batteryTenthsC:latest.battery_tenths_c,thermal:latest.thermal,pssKiB:latest.pss_kib,
    browserFps:stats.fps,processingMs:stats.processingMs,dropped:stats.dropped,lost:stats.lost,gaps,resets}));
   nextPrint=t+30000;
  }
  if(latest.battery_pct>=0&&latest.battery_pct<=12)reason='low battery';
  else if(latest.thermal>=4||latest.battery_tenths_c>=445)reason='thermal safeguard';
  else if(t-phoneAt>24000)reason='lost phone measurements';
  else if(overload>=3)reason='receiver backlog';
  else if(t-lastValid>20000||t-changing>20000)reason='no incoming video';
  if(reason||t>=seconds*1000)break;
  await pause(Math.max(1,Math.min(seconds*1000-elapsed(),670-(elapsed()-before))));
 }
}finally{
 const measured=elapsed();
 if(flags.includes('--stop-test')){
  try{
   if(shell('pidof',app)===pid)shell('am','force-stop',app);
   else console.log('PID changed, skipped stopping the app.');
  }catch{console.warn('Could not stop the app. Check the test phone.');}
 }
 try{recordPhone();}catch{}
 const read=file=>readTable(fs.readFileSync(file,'utf8'));
 const report={requestedSeconds:seconds,elapsedMs:measured,stop:reason||'duration',polls,valid,gaps,resets,maxGap,
    decodedAtStart:firstFrame,decodedAtLastObservation:prev,...summarizeRun(read(phoneFile),read(pcFile))};
 if(numbers.length)report.timestamps=save(destination('timing'),numbers);
 fs.writeFileSync(destination('report.json'),JSON.stringify(report,null,2)+'\n');
 console.log(JSON.stringify({measured,stop:report.stop,polls,gaps,resets,maxGap,
  phoneSamples:report.phone?.samples,render:report.phone?.frames,encode:report.phone?.encoded,decode:report.browser?.decoded}));
 if(reason)process.exitCode=2;
}
