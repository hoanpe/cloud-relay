// Rebuild the shippable, independent PNG + JSON rigs and their thumbnails.
import {Resvg} from '@resvg/resvg-js';
import {strToU8,zipSync} from 'fflate';
import fs from 'node:fs';
import {svg,palettes,defs,mirror} from './art/paint.mjs';
import {skin,eye,details,earrings} from './art/face.mjs';
import {backHair,crown,clips} from './art/hair.mjs';
import {outfit} from './art/outfit.mjs';

const target='assets/samples/2d';
fs.mkdirSync(target,{recursive:true});fs.mkdirSync('out',{recursive:true});
const raster=(c,body,bounds,scale=1)=>new Resvg(svg(defs(c)+body,bounds,scale),{font:{loadSystemFonts:false}}).render().asPng();
for(const c of palettes){
 let layers=[],files={},idle='';
 function add(id,group,rect,art,when='always'){
  if(when==='always'||when==='openL'||when==='openR'||when==='neutral')idle+=art;
  const filename=id+'.png';
  files[filename]=raster(c,art,rect);
  layers.push({file:filename,group,rect,when});
 }
 const face=details(c),e=eye(c);
 add('back','backHair',[16,32,992,1120],backHair(c));
 add('coat','body',[36,600,952,552],outfit(c));
 add('head','head',[211,100,602,645],skin(c));
 add('blush','face',[226,505,572,117],face.blush,'blush');
 add('nose','face',[480,521,210,60],face.nose);
 for(const side of ['L','R']){
  const draw=s=>side==='L'?s:mirror(s);
  const box=(x,y,w,h)=>[side==='L'?x:1024-x-w,y,w,h];
  const eyeRect=box(280,395,188,161);
  add('brow'+side,'brow',box(288,322,181,88),draw(e.brow));
  add('white'+side,'eye'+side,eyeRect,draw(e.white),'open'+side);
  add('iris'+side,'pupil'+side,eyeRect,draw(e.iris),'open'+side);
  add('lash'+side,'eye'+side,eyeRect,draw(e.lashes),'open'+side);
  add('closed'+side,'eye'+side,eyeRect,draw(e.closed),'blink'+side);
 }
 const lip=[440,576,144,104];
 add('mouth','mouth',lip,face.mouth,'neutral');
 add('grin','mouth',lip,face.smile,'smile');
 add('talk','mouth',lip,face.talk,'talk');
 add('fringe','hair',[130,4,764,835],crown(c));
 add('pins','hair',[155,193,715,230],clips(c));
 add('earrings','pendant',[211,540,602,150],earrings(c));
 const manifest={format:'mayrelay.sprite/1',name:c.name,author:'Cloud Relay contributors',license:'MIT',size:[1024,1152],pivot:[512,690],layers};
 const json=JSON.stringify(manifest,null,2)+'\n';
 const archive=zipSync({'model.json':strToU8(json),...files},{level:0,mtime:new Date(2020,0,1)});
 fs.writeFileSync(target+'/'+c.id+'.vstage',archive);
 fs.writeFileSync(target+'/'+c.id+'.png',raster(c,idle,[0,0,1024,1152],.375));
 fs.writeFileSync('out/'+c.id+'.png',raster(c,idle,[0,0,1024,1152],.625));
 if(c.id==='suong'){fs.mkdirSync('docs/formats',{recursive:true});fs.writeFileSync('docs/formats/example-model.json',json);}
 console.log(c.name,layers.length,'layers',archive.length,'bytes');
}
