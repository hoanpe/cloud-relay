import {summary} from './measure.mjs';
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

export const readTable=text=>{
 const [header,...lines]=text.trim().split(/\r?\n/);
 const columns=header.split(',');
 return lines.map(s=>s.split(',')).filter(r=>r.length===columns.length)
   .map(r=>Object.fromEntries(columns.map((key,i)=>[key,r[i]===''?null:isFinite(+r[i])?+r[i]:r[i]])));
};
export function stats(values){
 const s=summary(values.filter(v=>Number.isFinite(v)&&v>=0));
 if(s)delete s.fractionBelow150;
 return s;
}
export function analyze(rows,metrics,counters){
 if(!rows.length)return null;
 const first=rows[0],end=rows.at(-1);
 const result={samples:rows.length,spanSeconds:(end.elapsed_ms-first.elapsed_ms)/1000};
 for(const k of metrics)result[k]=stats(rows.map(r=>r[k]));
 for(const key of counters){
   let diff=0,resets=0,elapsed=0;
   for(let i=1;i<rows.length;i++){
     const a=rows[i-1],b=rows[i];
     if(!Number.isFinite(a[key])||a[key]<0||!Number.isFinite(b[key])||b[key]<0)continue;
     if(b[key]<a[key]){resets++;continue;}
     elapsed+=b.elapsed_ms-a.elapsed_ms;
     diff+=b[key]-a[key];
   }
   result[key]={diff,resets,spanSeconds:elapsed/1000,perSecond:elapsed?+(1000*diff/elapsed).toFixed(3):null};
 }
 return result;
}
export function summarizeRun(phone,browser){
 const tally=(a,k)=>a.reduce((o,r)=>{o[r[k]]=(o[r[k]]||0)+1;return o;},{});
 const pa=analyze(phone,['fps','enc_fps','enc_w','enc_h','gpu_ms','draw_ms','track_hz','process_ms','input_age_ms','convert_ms',
 'camera_fps_cap','battery_tenths_c','battery_pct','thermal','pss_kib','kbps','rtt_ms','loss'],['frames','encoded']);
 if(pa){
  for(const col of ['format','tracking','codec','encoder'])pa[col]=tally(phone,col);
  for(const col of ['battery_tenths_c','battery_pct','pss_kib'])pa[col+'Range']=[phone[0][col],phone.at(-1)[col]];
 }
 const ba=analyze(browser,['fps','width','height','kbps','processing_ms','buffer_ms','rtt_ms'],['decoded','dropped','lost']);
 return {phone:pa,browser:ba};
}
if(process.argv[1]&&path.resolve(process.argv[1])===fileURLToPath(import.meta.url)){
 const stem=process.argv[2];
 const read=ext=>fs.existsSync(stem+ext)?readTable(fs.readFileSync(stem+ext,'utf8')):[];
 const out=summarizeRun(read('-phone.csv'),read('-browser.csv'));
 if(!out.phone&&!out.browser)throw Error('Missing tables for '+stem);
 fs.writeFileSync(stem+'-report.json',JSON.stringify(out,null,2)+'\n');
 console.log(JSON.stringify(out));
}
