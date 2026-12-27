import {build} from 'esbuild'
import {readFile} from 'node:fs/promises'

// Relay drives morphs from tracking. Skip authored animation clips, whose bindings
// may refer to missing objects. Keep the original skin and every morph target.
await build({
    entryPoints:['tools/fbx-import.js'],bundle:true,minify:true,target:'chrome86',outfile:process.argv[2],
    plugins:[{name:'static-fbx',setup(builder){
        builder.onLoad({filter:/FBXLoader\.js$/},async({path})=>{
            const source=await readFile(path,'utf8')
            const call='new AnimationParser( this.trimAnimationClips ).parse()'
            if(!source.includes(call))throw Error('Review FBXLoader animation import after upgrading Three.js')
            return {contents:source.replace(call,'[]'),loader:'js'}
        })
    }}]
})
