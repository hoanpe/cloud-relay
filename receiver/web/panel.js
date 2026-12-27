'use strict';
const strings={
 vi:{quit:'Thoát',title:'Kết nối điện thoại',instructions:'Trên điện thoại, mở Kết nối PC và nhập địa chỉ cùng mã bên dưới.',ip:'Địa chỉ PC',pin:'Mã ghép nối một lần',verify:'Chỉ chấp nhận khi chuỗi xác minh trên điện thoại trùng khớp.',accept:'Khớp mã, kết nối',lan:'Chỉ qua LAN · Không nhận hình camera hoặc mic',obs:'Đưa vào OBS',paste:'Trong OBS, thêm nguồn Browser và dán đường dẫn này vào ô URL.',copy:'Sao chép',size:'Đặt kích thước theo video, ví dụ 1280 × 720, 30 FPS.',chroma:'Thêm bộ lọc Chroma Key và chọn màu nền trên điện thoại.',mic:'Dùng mic PC. Chỉnh Sync Offset trong Advanced Audio Properties.',preview:'Mở cửa sổ xem thử',stats:'Tín hiệu nhận',resolution:'Độ phân giải',bitrate:'Tốc độ nhận',rtt:'RTT mạng',drops:'Khung bỏ qua',details:'Chi tiết bộ giải mã',caveat:'RTT là thời gian mạng khứ hồi. Độ trễ từ camera tới OBS phải đo riêng.',open:'Ghép nối thiết bị',confirm:'Xác nhận điện thoại',paired:'Điện thoại đã ghép nối',wait:'Đang chờ điện thoại',verifyState:'Cần xác nhận',ready:'Đã ghép nối',live:'Đang nhận video',rejected:'Từ chối',disconnect:'Ngắt kết nối',awaitViewer:'Thêm nguồn Browser trong OBS hoặc mở cửa sổ xem thử để nhận video.',pairedHint:'Điện thoại đang gửi hình đến nguồn đã chọn. Xem phần Thống kê trên điện thoại để kiểm tra mã hóa.',negotiating:'Đang chờ video từ điện thoại…',noViewer:'Chưa mở nguồn video',monitor:'Cửa sổ xem thử',obsViewer:'Nguồn /obs',newPin:'Đổi mã',copyOK:'Đã chép',copyError:'Hãy chọn và sao chép URL.',slow:'Quá nhiều lần thử. Chờ',offline:'Bộ nhận đã dừng hoặc mất kết nối. Hãy mở lại Cloud Relay.',ask:'Dừng bộ nhận và ngắt video?',test:'Chế độ kiểm thử cục bộ',decoded:'Đã giải mã',lost:'Gói mất',efficient:'Giải mã tiết kiệm điện',yes:'Có',no:'Không',decoder:'Bộ giải mã'},
 en:{quit:'Quit',title:'Connect your phone',instructions:'On your phone open Connect PC and enter the address and code below.',ip:'PC address',pin:'One-time pairing code',verify:'Approve only if your phone shows this exact verification string.',accept:'Matches, connect',lan:'LAN only · No camera feed or microphone received',obs:'Set up OBS',paste:'In OBS, add a Browser source and paste this address into the URL field.',copy:'Copy',size:'Match the video dimensions, e.g. 1280 × 720 at 30 FPS.',chroma:'Add a Chroma Key filter and select your phone’s background color.',mic:'Use the PC mic. Adjust Sync Offset in Advanced Audio Properties.',preview:'Open preview window',stats:'Incoming video',resolution:'Resolution',bitrate:'Receive rate',rtt:'Network RTT',drops:'Dropped frames',details:'Decoder details',caveat:'RTT is a network round trip. Measure camera-to-OBS latency separately.',open:'Pair device',confirm:'Confirm phone',paired:'Paired phone',wait:'Waiting for phone',verifyState:'Approval needed',ready:'Paired',live:'Receiving video',rejected:'Reject',disconnect:'Disconnect',awaitViewer:'Add the OBS Browser source or open the preview to start receiving video.',pairedHint:'Your phone is streaming to the selected source. See Stats on the phone for encoding details.',negotiating:'Waiting for video from the phone…',noViewer:'No video source open',monitor:'Preview window',obsViewer:'/obs source',newPin:'New code',copyOK:'Copied',copyError:'Select and copy the URL manually.',slow:'Too many attempts. Wait',offline:'Receiver stopped or unreachable. Start Cloud Relay again.',ask:'Stop the receiver and disconnect video?',test:'Local test mode',decoded:'Decoded frames',lost:'Packets lost',efficient:'Power efficient decoder',yes:'Yes',no:'No',decoder:'Decoder'}
};
const $=id=>document.getElementById(id);
let lang=localStorage.getItem('may-lang')==='en'?'en':'vi', data, sequence=0;
const tr=k=>strings[lang][k];
const show=(id,val)=>$(id).textContent=val??'—';
const text=(v,unit='')=>Number.isFinite(v)?Number(v.toFixed(1)).toLocaleString(lang)+unit:'—';
function translate(){
 document.documentElement.lang=lang;
 document.querySelectorAll('[data-t]').forEach(el=>el.textContent=tr(el.dataset.t));
 $('refresh').title=tr('newPin');$('refresh').setAttribute('aria-label',tr('newPin'));
 show('lang',lang==='vi'?'EN':'VI'); if(data)draw(data);
}
function warn(value){$('warning').hidden=!value;show('warning',value);}
function draw(d){
 const open=d.state==='open',pending=d.state==='confirm',s=d.stats||{};
 const live=s.state==='connected'&&s.decoded>0&&s.fps>0;
 warn(d.delay>0?tr('slow')+' '+d.delay+' s':d.test?tr('test'):'');
 $('open').hidden=!open;$('pending').hidden=open;$('approval').hidden=!pending;$('approve').hidden=!pending;
 $('badge').classList.toggle('live',live);
 show('state',tr(open?'wait':pending?'verifyState':live?'live':'ready'));
 show('pairHeading',tr(d.state));show('device',d.device||'Android');show('peer',d.peer);
 show('ip',d.ip);show('pin',d.pin?d.pin.slice(0,3)+' '+d.pin.slice(3):'—');
 show('time',Math.floor(d.seconds/60)+':'+String(d.seconds%60).padStart(2,'0'));
 show('check',d.fingerprint.slice(0,10).toUpperCase().match(/.{2}/g).join(' '));
 show('end',tr(pending?'rejected':'disconnect'));
 show('activeMsg',pending?'':tr(!d.viewer?'awaitViewer':live?'pairedHint':'negotiating'));
 show('consumer',tr(!d.viewer?'noViewer':d.viewer==='monitor'?'monitor':'obsViewer'));
 $('preview').hidden=d.viewer==='obs';
 show('resolution',s.width?s.width+' × '+s.height:null);
 show('fps',text(s.fps));show('rtt',text(s.rttMs,' ms'));show('kbps',text(s.kbps,' kb/s'));
 show('dropped',text(s.dropped));show('codec',s.codec||'—');
 show('raw',[tr('decoder')+' '+(s.decoder||'—'),tr('efficient')+' '+(s.powerEfficient==null?'—':tr(s.powerEfficient?'yes':'no')),tr('decoded')+' '+text(s.decoded),tr('lost')+' '+text(s.lost)].join('  ·  '));
}
async function update(command='status'){
 const seq=++sequence;
 try{
   const result=await fetch('/local/control',{method:'POST',headers:{'Content-Type':'application/json','X-May-Local':'1'},body:JSON.stringify({command,id:data?.request})});
   if(result.status===409)return;
   if(!result.ok)throw Error();
   const msg=await result.json(); if(seq===sequence)draw(data=msg);
 } catch {if(seq===sequence){warn(tr('offline'));show('state','—');show('pin','—');$('approve').hidden=true;$('badge').classList.remove('live');}}
}
$('lang').onclick=()=>{lang=lang==='vi'?'en':'vi';localStorage.setItem('may-lang',lang);translate();};
$('copy').onclick=async()=>{try{
 await navigator.clipboard.writeText($('url').textContent);
 $('copy').lastElementChild.textContent=tr('copyOK');
 setTimeout(()=>{$('copy').lastElementChild.textContent=tr('copy');},1800);
}catch{warn(tr('copyError'));}};
$('refresh').onclick=()=>update('rotate');
$('approve').onclick=()=>update('approve');
$('end').onclick=()=>update('end');
$('quit').onclick=()=>{if(confirm(tr('ask')))update('quit');};
show('url',location.origin+'/obs');
translate();update();setInterval(()=>update(),1000);
