'use strict';
// The only displayed element is the decoded video. Optional lab sampling reads its numeric strip.
const video=document.querySelector('video');
const role=location.pathname==='/obs'?'obs':'monitor';
const id=crypto.randomUUID?.() || Array.from(crypto.getRandomValues(new Uint32Array(6))).join('-');
let pc=null, gen=-1, next={}, last=null, failures=0, started=0, disconnectedAt=0;
const pause=ms=>new Promise(r=>setTimeout(r,ms));
const headers={'Content-Type':'application/json','X-May-Local':'1'};
function stop() {
  if(pc){pc.close();pc=null;}
  video.srcObject=null; last=null;disconnectedAt=0;
  strip.stop();
}
async function connect(offer) {
  stop();
  const peer=pc=new RTCPeerConnection({iceServers:[],bundlePolicy:'max-bundle'});
  started=Date.now();
  peer.ontrack=({track,receiver})=>{
    if(peer!==pc || track.kind!=='video')return;
    // A LAN hint only. The browser is still free to buffer for AV sync or loss.
    try{if(receiver&&'jitterBufferTarget' in receiver)receiver.jitterBufferTarget=0;}catch{}
    video.srcObject=new MediaStream([track]);
    video.play().catch(()=>{});
  };
  await peer.setRemoteDescription({type:'offer',sdp:offer});
  await peer.setLocalDescription(await peer.createAnswer());
  if(peer.iceGatheringState!=='complete') {
    await Promise.race([new Promise(r=>peer.onicegatheringstatechange=()=>{
        if(peer.iceGatheringState==='complete')r();
    }),pause(2800)]);
  }
  return peer.localDescription.sdp;
}
async function metrics(){
  if(!pc)return;
  const reports=await pc.getStats();
  const summary={state:pc.connectionState};
  if(strip.records.length)summary.timing=strip.records.splice(0,120);
  for(const report of reports.values()) {
    if(report.type==='candidate-pair' && report.state==='succeeded' && report.nominated && Number.isFinite(report.currentRoundTripTime)){
      summary.rttMs=Math.round(report.currentRoundTripTime*1000);
    }
    if(report.type!=='inbound-rtp'||report.kind!=='video')continue;
    const s=report;
    summary.width=s.frameWidth; summary.height=s.frameHeight;
    summary.fps=s.framesPerSecond;
    summary.decoded=s.framesDecoded;summary.dropped=s.framesDropped;summary.lost=s.packetsLost;
    summary.codec=reports.get(s.codecId)?.mimeType?.split('/').pop();
    summary.decoder=s.decoderImplementation;
    summary.powerEfficient=s.powerEfficientDecoder;
    if(last && last.id===s.id && s.timestamp>last.timestamp) {
      const dt=s.timestamp-last.timestamp;
      summary.kbps=Math.max(0,Math.round(8*(s.bytesReceived-last.bytesReceived)/dt));
      const frames=s.framesDecoded-last.framesDecoded;
      summary.fps??=Math.round(1000*frames/dt);
      const delay=(s.totalProcessingDelay-last.totalProcessingDelay)*1000;
      if(frames>0&&Number.isFinite(delay)&&delay>=0)summary.processingMs=Math.round(delay/frames);
      const buffered=s.jitterBufferEmittedCount-last.jitterBufferEmittedCount;
      const wait=(s.jitterBufferDelay-last.jitterBufferDelay)*1000;
      if(buffered>0&&Number.isFinite(wait)&&wait>=0)summary.bufferMs=Math.round(wait/buffered);
    }
    last=s;
  }
  return summary;
}
async function tick(){
  let wait=800;
  try {
    if(pc && pc.connectionState==='disconnected')disconnectedAt ||= Date.now();
    else disconnectedAt=0;
    if(pc && (pc.connectionState==='failed'|| (disconnectedAt && Date.now()-disconnectedAt>6000)
         || (pc.connectionState!=='connected' && Date.now()-started>26000))) {
      stop(); next={command:'reset'};
    }
    const stats=await metrics();
    const signal=new AbortController();
    const timer=setTimeout(()=>signal.abort(),5000);
    let res;
    try {
      res=await fetch('/local/view',{method:'POST',headers,body:JSON.stringify({id,role,gen,...next,stats}),signal:signal.signal});
    } finally {clearTimeout(timer);}
    if(!res.ok){if(res.status===400){stop();next={command:'reset'};}throw Error('Receiver '+res.status);}
    const msg=await res.json();
    failures=0;next={};
    if(msg.gen!==gen || msg.state==='idle' || msg.state==='occupied')stop();
    gen=msg.gen??-1;
    if(msg.measure&&pc&&msg.state==='active')strip.start();
    if(msg.state==='answer'){
      next={sdp:await connect(msg.sdp)};wait=0;
    } else if(msg.state==='active'&&!pc){next={command:'reset'};wait=50;}
    else if(msg.state==='waiting')wait=250;
    else if(msg.state==='occupied')wait=2200;
  } catch(e) {
    failures++; if(failures>=3) {stop();next={command:'reset'};}
    wait=Math.min(5000,failures*600);
  }
  setTimeout(tick,wait);
}
window.addEventListener('pagehide',()=>{
  stop();
  fetch('/local/view',{method:'POST',headers,keepalive:true,body:JSON.stringify({id,role,command:'leave'})}).catch(()=>{});
});
const strip = new MayStrip(video);
tick();
