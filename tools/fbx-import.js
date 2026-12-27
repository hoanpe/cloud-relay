import {FBXLoader} from 'three/addons/loaders/FBXLoader.js'
import {TextureLoader,Texture,MeshStandardMaterial,DoubleSide} from 'three'
import {mergeVertices} from 'three/addons/utils/BufferGeometryUtils.js'
import {GLTFExporter} from 'three/addons/exporters/GLTFExporter.js'

// The WebView only serves local, numbered resources. Never resolve paths from FBX.
TextureLoader.prototype.load=()=>new Texture()
const normalized=s=>s.toLowerCase().replace(/[^a-z0-9]/g,'').replace(/^mixamorig\d*/,'')
const bytes=async i=>new Uint8Array(await (await fetch('/'+i)).arrayBuffer())
const pad=n=>(n+3)&~3
async function convert(){
    const names=await (await fetch('/names')).json()
    const scene=new FBXLoader().parse((await bytes(0)).buffer,'')
    scene.updateMatrixWorld()
    // FBXLoader may chain redundant identity joints once for each skinned mesh.
    const redundant=[]
    scene.traverse(b=>{
        if(b.isBone&&b.parent?.isBone&&b.name===b.parent.name&&b.matrix.equals(new b.matrix.constructor())) redundant.push(b)
    })
    for(const b of redundant){
        const parent=b.parent
        scene.traverse(m=>{
            if(m.skeleton)m.skeleton.bones=m.skeleton.bones.map(x=>x===b?parent:x)
        })
        if(b.children.length)parent.add(...b.children.slice());parent.remove(b)
    }
    let count=0
    scene.traverse(m=>{
        if(!m.isMesh)return
        const g=m.geometry
        count+=g.attributes.position.count
        if(count>600000||!m.isSkinnedMesh&&m.isInstancedMesh)throw Error()
        // Collect all triangles of each material without changing morph indices.
        if(g.groups.length&&!g.index){
            const groups=g.groups,indices=[]
            g.clearGroups()
            for(const material of new Set(groups.map(k=>k.materialIndex))){
                const start=indices.length
                for(const k of groups)if(k.materialIndex===material)
                    for(let j=k.start;j<k.start+k.count;j++)indices.push(j)
                g.addGroup(start,indices.length-start,material)
            }
            g.setIndex(indices)
        }
        if(m.isSkinnedMesh){
            const weights=g.attributes.skinWeight.array
            for(let i=0;i<weights.length;i++){
                if(!Number.isFinite(weights[i]))throw Error()
                weights[i]=Math.max(0,weights[i])
            }
            m.normalizeSkinWeights()
        }
        m.geometry=mergeVertices(g,1e-7)
        const plain=x=>new MeshStandardMaterial({name:x.name,side:DoubleSide})
        m.material=Array.isArray(m.material)?m.material.map(plain):plain(m.material)
    })
    const glb=await new GLTFExporter().parseAsync(scene,{trs:true,binary:true})
    const jsonSize=new DataView(glb).getUint32(12,true)
    const d=JSON.parse(new TextDecoder().decode(new Uint8Array(glb,20,jsonSize)))
    const bin=new Uint8Array(glb,28+jsonSize)
    const chunks=[bin]
    let size=pad(bin.length)
    const bones={},preset={}
    const aliases={hips:['hip','pelvis'],chest:['spine1'],upperChest:['spine2']}
    for(const side of ['left','right']){
        for(const [part,alt] of Object.entries({Shoulder:'clavicle',UpperArm:'arm',LowerArm:'forearm',Hand:'wrist',UpperLeg:'upleg',LowerLeg:'leg',Foot:'feet',Eye:'eye'})){
            const letter=side[0]
            aliases[side+part]=[part+letter,letter+part,side+alt,alt+letter,letter+alt]
        }
    }
    for(const side of ['left','right']){
        aliases[side+'LowerArm'].push(side+'elbow')
        if(d.nodes.some(n=>normalized(n.name||'')===side+'knee')){
            aliases[side+'UpperLeg'].push(side+'leg')
            aliases[side+'LowerLeg']=[side+'knee']
            aliases[side+'Foot'].push(side+'ankle')
        }
    }
    for(const key of ['spine','neck','head',...Object.keys(aliases)]){
        for(const alias of [key,...aliases[key]||[]]){
            const node=d.nodes.findIndex(n=>n.mesh==null&&normalized(n.name||'')===normalized(alias))
            if(node>=0){bones[key]={node};break}
        }
    }
    if(!bones.hips||!bones.head||!bones.spine)throw Error()
    const shapes={aa:['あ','vrc.v_aa','aa'],ih:['い','vrc.v_ih','ih'],ou:['う','vrc.v_ou','ou'],ee:['え','vrc.v_e','ee'],oh:['お','vrc.v_oh','oh'],blinkLeft:['まばたきleft','blink_l','eyeBlinkLeft','EyeClosedLeft'],blinkRight:['まばたきright','blink_r','eyeBlinkRight','EyeClosedRight'],happy:['mouth_happy','happy'],angry:['怒り','angry'],sad:['eye_sad','sad'],surprised:['びっくり','surprised']}
    Object.entries({aa:"mouth_a",ih:"mouth_i",ee:"mouth_e",ou:"mouth_u",oh:"mouth_o",blinkLeft:"eye_close_L",blinkRight:"eye_close_R",blink:"まばたき"}).forEach(([k,v])=>(shapes[k]??=[]).push(v))
    d.nodes.forEach((n,node)=>{
        delete n.extras
        const targets=d.meshes[n.mesh]?.extras?.targetNames
        if(!targets)return
        for(const [key,list] of Object.entries(shapes)){
            const index=targets.findIndex(x=>list.some(y=>x.toLowerCase()===y.toLowerCase()))
            if(index>=0)(preset[key]??={morphTargetBinds:[]}).morphTargetBinds.push({node,index,weight:1})
        }
    })
    d.extensionsUsed=['VRMC_vrm']
    d.extensions={VRMC_vrm:{specVersion:'1.0',meta:{name:names[0].slice(0,-4).slice(0,48),authors:['See original package'],licenseUrl:'https://vrm.dev/licenses/1.0/'},humanoid:{humanBones:bones},expressions:{preset}}}
    const seen=new Set()
    for(const m of d.meshes)for(const p of m.primitives){
        delete p.attributes.COLOR_0
        const a=d.accessors[p.attributes.TEXCOORD_0]
        if(!a||seen.has(a))continue
        seen.add(a)
        const v=d.bufferViews[a.bufferView],view=new DataView(glb,bin.byteOffset)
        for(let i=0;i<a.count;i++){
            const o=(v.byteOffset||0)+(a.byteOffset||0)+i*(v.byteStride||8)+4
            view.setFloat32(o,1-view.getFloat32(o,true),true)
        }
        delete a.min;delete a.max
    }
    d.images=[];d.textures=[]
    const loaded=new Map()
    for(const m of d.materials){
        const key=normalized(m.name||'')
        const variants=['basecolor','basecolor1','albedo','diffuse','color',''].map(s=>key+s)
        let id=-1
        for(const variant of variants){
            id=names.findIndex((n,i)=>i>0&&normalized(n.replace(/\.[^.]+$/,''))===variant)
            if(id>0)break
        }
        if(id<1){
            const base=({顔:"face",瞳ふち:"Eye",ハイライト:"Eye",金:"cloth",身体:"Body",赤面:"sekimen"})[m.name]
            const part=["cloth","body","hair","face","items"].find(x=>key.includes(x)||x==="face"&&key.endsWith("faca"))
            if(typeof base==="string"||part)id=names.findIndex((n,i)=>i>0&&normalized(n.replace(/\.[^.]+$/,"")).endsWith(normalized(base||part)))
        }
        if(id<1)continue
        if(!loaded.has(id)){
            const x=await bytes(id)
            if(size+x.length>64*1024*1024)throw Error()
            const bufferView=d.bufferViews.push({buffer:0,byteOffset:size,byteLength:x.length})-1
            const source=d.images.push({mimeType:/\.png$/i.test(names[id])?'image/png':'image/jpeg',bufferView})-1
            loaded.set(id,d.textures.push({source})-1)
            chunks.push(x);size+=pad(x.length)
        }
        m.pbrMetallicRoughness.baseColorTexture={index:loaded.get(id)}
        if(/blush|transparent|alpha|赤面|ハイライト/i.test(key))m.alphaMode='BLEND'
    }
    d.buffers=[{byteLength:size}]
    const j=new TextEncoder().encode(JSON.stringify(d)),len=pad(j.length)
    const out=new Uint8Array(28+len+size)
    new Uint32Array(out.buffer,0,5).set([0x46546c67,2,out.length,len,0x4e4f534a])
    out.fill(32,20,20+len);out.set(j,20)
    new Uint32Array(out.buffer,20+len,2).set([size,0x004e4942])
    let offset=28+len
    for(const x of chunks){out.set(x,offset);offset+=pad(x.length)}
    return out
}
let result,failed=false
window.readPart=offset=>{
    if(failed)return '!'
    if(!result)return '?'
    let s=''
    for(let i=offset;i<Math.min(offset+196608,result.length);i+=8192)
        s+=String.fromCharCode(...result.subarray(i,Math.min(i+8192,result.length)))
    return btoa(s)
}
convert().then(x=>result=x).catch(()=>failed=true)
