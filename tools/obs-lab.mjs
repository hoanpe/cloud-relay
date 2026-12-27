// Set up a separate OBS Portable installation exclusively for receiver testing.
// Does not edit the normal OBS configuration. Refuses a pre-existing non-lab directory.
import fs from 'node:fs';
import path from 'node:path';
import {randomUUID} from 'node:crypto';
const [root,mode='720',rate='30',accel='off',key='']=process.argv.slice(2);
if(key&&!/^[a-f\d]{6}$/i.test(key))throw Error('Chroma test expects RRGGBB without the # sign');
const rgba=rgb=>0xff000000+parseInt(rgb.slice(4)+rgb.slice(2,4)+rgb.slice(0,2),16);
if(!root||!['360','480','720','1080'].includes(mode)||!['15','24','30','60'].includes(rate)||!['off','on'].includes(accel))
  throw Error('node tools/obs-lab.mjs <fresh-extracted-OBS-zip-dir> [360|480|720|1080] [15|24|30|60] [off|on]');
const w=({360:640,480:854,720:1280,1080:1920})[mode],h=Number(mode);
const dest=path.resolve(root), cfg=path.join(dest,'config','obs-studio'),lab=path.join(dest,'may-lab');
if(!fs.existsSync(path.join(dest,'bin','64bit','obs64.exe')))throw Error('No portable OBS binary');
if(fs.existsSync(cfg)&&!fs.existsSync(path.join(lab,'lab-only')))throw Error('Use a fresh copy of OBS');
function write(name,content){fs.mkdirSync(path.dirname(name),{recursive:true});fs.writeFileSync(name,content);}
const toFile=(name,content)=>write(path.join(cfg,name),content);
const slash=name=>name.replaceAll('\\','/');
write(path.join(lab,'lab-only'),'Local Cloud Relay testing. No real camera or desktop input.\n');
write(path.join(dest,'portable_mode.txt'),'');
toFile('global.ini',`[General]
Pre31Migrated=true
LastVersion=553648131
EnableAutoUpdates=false
BrowserHWAccel=${accel==='on'}
ProcessPriority=Normal

[Video]
Renderer=Direct3D 11

[Audio]
DisableAudioDucking=false
`);
toFile('user.ini',`[General]
FirstRun=true
EnableAutoUpdates=false
BrowserHWAccel=${accel==='on'}

[Basic]
Profile=MayLab
ProfileDir=MayLab
SceneCollection=MayLab
SceneCollectionFile=MayLab

[BasicWindow]
ShowMissingFilesDialog=false
WarnBeforeStartingStream=true
PreviewEnabled=false
SysTrayEnabled=true
SysTrayWhenStarted=true

[OBSWebSocket]
ServerEnabled=false
`);
toFile('basic/profiles/MayLab/basic.ini',`[General]
Name=MayLab

[Video]
BaseCX=${w}
BaseCY=${h}
OutputCX=${w}
OutputCY=${h}
FPSType=0
FPSCommon=${rate}
ScaleType=bilinear
ColorFormat=NV12
ColorSpace=709
ColorRange=Partial

[Output]
Mode=Advanced
FilenameFormatting=may-%CCYY%MM%DD-%hh%mm%ss

[AdvOut]
RecType=Standard
RecFilePath=${slash(lab)}
RecFormat2=mkv
RecFormat=mkv
RecTracks=1
RecEncoder=obs_x264
Encoder=obs_x264
RecRescale=false
RecSplitFile=false

[SimpleOutput]
FilePath=${slash(lab)}
RecFormat2=mkv
RecQuality=Small
RecEncoder=x264_lowcpu
`);
toFile('basic/profiles/MayLab/recordEncoder.json',JSON.stringify({rate_control:'CRF',crf:17,preset:'ultrafast',profile:'high',keyint_sec:2}));
const sid=randomUUID(),bid=randomUUID(),scene='May only',source='May Browser';
const script=path.join(lab,'lab.lua');
const lua=fs.readFileSync(new URL('obs-lab.lua',import.meta.url),'utf8');
write(script,lua);
const basic={enabled:true,muted:true,mixers:0,volume:0,filters:[],flags:0,hotkeys:{}};
const backdrop='May test background',colorId=randomUUID();
const item=(name,uuid,id)=>({name,source_uuid:uuid,visible:true,id,align:5,pos:{x:0,y:0},
       scale:{x:1,y:1},bounds_type:0,rot:0,locked:true,scale_filter:'disable'});
const filter={...basic,name:'May chroma',id:'chroma_key_filter',versioned_id:'chroma_key_filter_v2',
  uuid:randomUUID(),settings:{key_color_type:'custom',key_color:key?rgba(key):0,similarity:350,smoothness:80,spill:100}};
toFile('basic/scenes/MayLab.json',JSON.stringify({
 name:'MayLab',current_scene:scene,current_program_scene:scene,
 scene_order:[{name:scene}],groups:[],transitions:[],current_transition:'Cut',transition_duration:200,
 sources:[
  ...key?[{...basic,name:backdrop,id:'color_source',versioned_id:'color_source_v3',uuid:colorId,
    settings:{width:w,height:h,color:rgba('322653')}}]:[],
  {...basic,name:source,id:'browser_source',uuid:bid,versioned_id:'browser_source',filters:key?[filter]:[],
   settings:{url:'http://127.0.0.1:58641/obs',is_local_file:false,width:w,height:h,fps:Number(rate),fps_custom:true,
     shutdown:false,restart_when_active:false,reroute_audio:false,css:'body {margin:0;overflow:hidden;background:transparent}'}},
  {...basic,name:scene,id:'scene',versioned_id:'scene',uuid:sid,muted:false,volume:1,
   settings:{id_counter:key?2:1,items:[...key?[item(backdrop,colorId,2)]:[],item(source,bid,1)]}}
 ],
 modules:{'scripts-tool':[{path:slash(script),settings:{}}]}
},null,2));
console.log('Created portable OBS lab',w,h,rate,key?'Chroma Key test #'+key:'Browser Source only');
