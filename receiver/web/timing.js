'use strict';
// Optional lab readback. Only 96 luminance values from each received video
// frame are sampled. No DOM overlay, stored image, avatar loader or rendering.
class MayStrip {
  constructor(el){this.el=el;this.records=[];this.handle=null;this.ctx=null;this.receive=this.receive.bind(this);}
  start(){
    if(this.handle!==null||!this.el.requestVideoFrameCallback)return;
    if(!this.ctx){
      const c=document.createElement('canvas');c.width=32;c.height=3;
      this.ctx=c.getContext('2d',{willReadFrequently:true,alpha:false});
      if(!this.ctx)return;
      this.ctx.imageSmoothingEnabled=false;
    }
    this.handle=this.el.requestVideoFrameCallback(this.receive);
  }
  stop(){
    if(this.handle!==null)this.el.cancelVideoFrameCallback(this.handle);
    this.handle=null;this.records.length=0;
  }
  static word(data,row){
    let bits=0;
    for(let i=0;i<32;i++){
      const v=data[(row*32+i)*4+1];
      if(v>88&&v<165)return -1;
      bits=(bits<<1)|(v>=165?1:0);
    }
    if((bits>>>30)!==2||(bits&3)!==1)return -1;
    const id=(bits>>>6)&0xffffff;
    let check=0;
    for(let i=0;i<24;i+=4)check^=(id>>>i)&15;
    return check===((bits>>>2)&15)?id:-1;
  }
  receive(now,meta){
    this.handle=this.el.requestVideoFrameCallback(this.receive);
    const v=this.el,w=v.videoWidth,h=v.videoHeight;
    if(!w||!h||this.records.length>=120||!Number.isFinite(meta.expectedDisplayTime))return;
    // Limit the cost of optional readback on slow PCs. Count actual frames in a separate recording.
    if(this.lastRead!=null&&now-this.lastRead<(h>720?125:40))return;
    this.lastRead=now;
    try{
      this.ctx.drawImage(v,w*.05,h*.830,w*.90,h*.144,0,0,32,3);
      const data=this.ctx.getImageData(0,0,32,3).data;
      const start=MayStrip.word(data,0),id=MayStrip.word(data,1),flags=MayStrip.word(data,2);
      if(id<0||start<0||flags<0||(flags>>>19)!==22)return;
      const age=flags&511,rtt=(flags>>>9)&255,kind=(flags>>>17)&3;
      if(rtt===255)return;
      const expected=Math.round(performance.timeOrigin+meta.expectedDisplayTime);
      const elapsed=(((expected&0xffffff)-start+0x800000)&0xffffff)-0x800000;
      // ID, predicted compositor time, render-to-presentation, pose sample age, clock-poll RTT, timestamp kind
      this.records.push([id,expected,elapsed,age,rtt,kind]);
    }catch{ /* readback disabled by this browser */ }
  }
}
