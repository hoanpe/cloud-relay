// Optional, local Chrome receiver probe. A real sender must already exist.
// Usage: node tests/observe.mjs [seconds]. The OBS source can pre-empt this monitor.
import {chromium} from 'playwright-core';
import fs from 'node:fs';
const secs=Number(process.argv[2]||60);
const browser=await chromium.launch({channel:process.env.BROWSER_CHANNEL||'chrome',headless:true,
  args:['--disable-background-timer-throttling','--disable-renderer-backgrounding']});
let samples=0;
try{
 const page=await browser.newPage({viewport:{width:1280,height:720}});
 page.on('pageerror',e=>console.error(e.message));
 page.on('console',m=>{if(m.type()==='error')console.error(m.text())});
 await page.goto('http://127.0.0.1:58641/monitor');
 const start=Date.now();
 fs.mkdirSync('out',{recursive:true});
 const output=fs.createWriteStream('out/monitor-'+start+'.ndjson');
 let state='';
 while(Date.now()-start<1000*secs) {
   if(fs.existsSync('out/stop-monitor'))break;
   const res=await page.evaluate(async()=>{
     const resp=await fetch('/local/control',{method:'POST',headers:{'Content-Type':'application/json','X-May-Local':'1'},body:'{}'});
     const {state,viewer,stats}=await resp.json();
     const v=document.querySelector('video');
     return {time:new Date().toISOString(),state,viewer,stats,
       width:v.videoWidth,height:v.videoHeight,quality:v.getVideoPlaybackQuality().totalVideoFrames};
   });
   output.write(JSON.stringify(res)+'\n');
   const stage=res.state+'/'+res.viewer+'/'+(res.stats?.state||'idle');
   if(stage!==state){console.log(res.time,stage);state=stage;}
   if(res.viewer==='obs')break;
   if(res.width>0&&res.quality>0){
     if(samples++%10===0)console.log(res.stats);
     if(samples===3||samples%30===0)await page.screenshot({path:'out/monitor-frame.png'});
   }
   await page.waitForTimeout(1000);
 }
 output.end();
} finally{await browser.close();}
console.log('Video samples',samples);
