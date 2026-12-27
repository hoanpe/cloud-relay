// Source artwork for the two original sample rigs. Coordinates are in a
// 1024 x 1152 design space. All paths and palettes can be edited here.
export const palettes=[
 {id:'suong',name:'Sương',warm:false,ink:'#262240',line:'#39294c',hair:['#403963','#6c639c','#433666','#9984d6','#c2bafa'],
  eye:['#342558','#6055b1','#46d5cf','#bdfff1'],fabric:['#363154','#242342','#161933'],trim:'#a18be5',shine:'#c8fff4',gem:'#40cfc7',metal:'#ffda96'},
 {id:'nang',name:'Nắng',warm:true,ink:'#532d45',line:'#662c40',hair:['#a64953','#ff885e','#d55245','#ffad6b','#ffdf97'],
  eye:['#5f1e3e','#ad314f','#fa8546','#fff2a3'],fabric:['#fffceb','#ffdeaf','#f09868'],trim:'#fe7250',shine:'#fff4ae',gem:'#13988e',metal:'#ffc652'}
];
export const svg=(body,box=[0,0,1024,1152],scale=1)=>`<svg xmlns="http://www.w3.org/2000/svg" width="${Math.round(box[2]*scale)}" height="${Math.round(box[3]*scale)}" viewBox="${box.join(' ')}"><g stroke-linejoin="round" stroke-linecap="round">${body}</g></svg>`;
export const g=(x,body,style='')=>`<g transform="${x}" ${style}>${body}</g>`;
export const mirror=body=>g('translate(1024 0) scale(-1 1)',body);
export const both=body=>body+mirror(body);
export const path=(d,fill,stroke='none',w=3,opacity=1)=>`<path fill="${fill}" stroke="${stroke}" stroke-width="${w}" opacity="${opacity}" d="${d}"/>`;
export const line=(d,s,w=3,a=1)=>path(d,'none',s,w,a);
export const oval=(x,y,rx,ry,fill,stroke='none',w=3,opacity=1)=>`<ellipse cx="${x}" cy="${y}" rx="${rx}" ry="${ry}" fill="${fill}" stroke="${stroke}" stroke-width="${w}" opacity="${opacity}"/>`;
export const dot=(x,y,r,...opts)=>oval(x,y,r,r,...opts);
export const spark=(x,y,r,fill,s='none',sw=1)=>g(`translate(${x} ${y}) scale(${r/40})`,path('M0-48Q4-8 38 0Q6 5 0 48Q-4 8-38 0Q-5-5 0-48Z',fill,s,sw));
export const sun=(x,y,r,c,ink)=>g(`translate(${x} ${y}) scale(${r/40})`,Array.from({length:8},(_,i)=>g('rotate('+i*45+')',path('M-6-21L0-39L6-21L0-17Z',c,ink,2))).join('')+dot(0,0,19,c,ink)+dot(-6,-6,5,'#fff6d4'));
export const moon=(x,y,r,color,outline)=>g(`translate(${x} ${y}) scale(${r/40}) rotate(-22)`,path('M-3-40A40 40 0 1 0 37 15Q9 32-8 8Q-25-14-3-40Z',color,outline,3)+spark(16,-13,14,'#fff7d3',outline,3));
const lin=(id,stops,a='0%',b='100%')=>`<linearGradient id="${id}" x1="0" y1="0" x2="${a}" y2="${b}">${stops.map((s,i)=>'<stop offset="'+(i*100/(stops.length-1))+'%" stop-color="'+s+'"/>').join('')}</linearGradient>`;
export const defs=c=>`<defs>${lin('hair',[c.hair[0],c.hair[1],c.hair[2],c.hair[3]])}
 ${lin('fringe',[c.hair[0],c.hair[1],c.hair[1],c.hair[2]])}
 ${lin('shine',[c.hair[3],c.hair[4],c.hair[3]],'100%','0%')}
 ${lin('iris',c.eye)}
 ${lin('fabric',c.fabric)}
 ${lin('trim',[c.trim,c.gem])}
 ${lin('gem',[c.shine,c.gem,c.ink])}
 ${lin('gold',['#fff9d5',c.metal,'#e89461'])}
 ${lin('lip',['#913346','#e0666b'])}
 ${lin('skin',['#ffb1a0','#ffe5d4','#fff1e5','#ffdbcd'])}
 ${lin('neck',['#cf6f72','#f6aa97','#ffdfc8'])}
 <radialGradient id="cheek"><stop offset="0" stop-color="#ff8191" stop-opacity=".64"/><stop offset="1" stop-color="#ff8e8d" stop-opacity="0"/></radialGradient>
 <radialGradient id="glow"><stop offset="0" stop-color="#fff4ae"/><stop offset="1" stop-color="#ffa878" stop-opacity="0"/></radialGradient>
</defs>`;
export const F=id=>'url(#'+id+')';
