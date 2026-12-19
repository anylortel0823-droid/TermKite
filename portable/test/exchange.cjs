// Exercise the actual browser archive code in memory. No window or network calls.
const esbuild=require('esbuild'),assert=require('node:assert/strict'),path=require('node:path'),fs=require('node:fs')
const output=esbuild.buildSync({stdin:{contents:"export * from './src/web/transfer';export * from './src/web/store';export * from './src/web/history';export * from './src/web/archive'",resolveDir:process.cwd()},bundle:true,define:{'import.meta.env.MODE':'"portable"'},platform:'node',target:'node22',write:false,format:'cjs'})
const api={}
new Function('module','window','require',output.outputFiles[0].text)(api,{isSecureContext:false},require)
const {restore,backup,library,create,textInput,revise,describe,digest,Reader,Archive}=api.exports
const f=async file=>new Blob([fs.readFileSync(file)])
async function run(){
 for(const name of ['campus','sample']){
  const zip=await f('public/'+name+'.shelf.zip'),expected=name==='campus'?16:15
  const got=await restore(zip,()=>{})
  assert.equal(got.added,expected)
  assert.equal((await restore(zip,()=>{})).changes,0)
  console.log('OK import + replay',name,got)
 }
 const id=await textInput({name:'苹果端笔记',text:'鸟鸣录音请补充采样日期。'})
 const b=await library.update(s=>create(s,{kind:'b',name:'鸟类生态学',alias:'ECOL-501',color:'botany'}))
 const g=await library.update(s=>create(s,{kind:'p',courses:[b],name:'鸣声调查',note:'【完成清单】\n- [ ] 实地采样',color:'atlas'}))
 await library.update(s=>revise(s,{ids:[id],fields:{[b]:'1',[g]:'1',note:'样点一','tag:调查':'1'}}))
 const subset=await backup([id],()=>{})
 const snapshot=structuredClone(library.data)
 assert.equal(subset.files,1)
 const original=await backup(undefined,()=>{})
 assert.equal(original.files,32)
 if(process.env.ROUNDTRIP)fs.writeFileSync(process.env.ROUNDTRIP,new Uint8Array(await original.blob.arrayBuffer()))
 await library.update(s=>revise(s,{ids:[id],fields:{note:'乙组改动'}}))
 const bcopy=await backup([id],()=>{})
 library.data=snapshot
 await library.update(s=>revise(s,{ids:[id],fields:{note:'甲组改动'}}))
 await restore(bcopy.blob,()=>{})
 assert.deepEqual(describe(library.data,id).conflicts.note.sort(),['乙组改动','甲组改动'].sort())
 assert.equal((await restore(original.blob,()=>{})).changes,0)
 const withBoth=library.data
 const half=withBoth.files.slice(0,13)
 const a1=await backup(undefined,()=>{},withBoth,new Set(half))
 const a2=await backup(undefined,()=>{},withBoth,new Set(withBoth.files.slice(13)))
 library.data=api.exports.blank()
 assert.equal((await restore(a2.blob,()=>{})).missing,13)
 assert.equal((await restore(a1.blob,()=>{})).missing,0)
 assert.equal(library.data.files.length,32)
 assert.deepEqual(describe(library.data,id).conflicts.note.sort(),['乙组改动','甲组改动'].sort())
 console.log('OK split backup in reverse order, conflicts retained')
 const before=library.data.revision,raw=new Uint8Array(await subset.blob.arrayBuffer())
 raw[78]^=128
 await assert.rejects(()=>restore(new Blob([raw]),()=>{}))
 assert.equal(before,library.data.revision)
 const bad=new Archive()
 assert.throws(()=>bad.add('../bad.txt',new Uint8Array([1])))
 assert.throws(()=>new Reader(new Uint8Array([1])))
 const hash=digest('abc');assert.equal(hash,'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad')
 console.log('OK selective handoff, concurrent edits, replay, corrupted archive rejection, SHA-256')
}
run().catch(e=>{console.error(e);process.exitCode=1})
