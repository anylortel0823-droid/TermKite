const {spawnSync}=require('node:child_process'),path=require('node:path')
const fs=require('node:fs'),assert=require('node:assert/strict')
const {createHash}=require('node:crypto'),{gunzipSync}=require('node:zlib')
process.chdir(path.join(__dirname,'..'))
for(const file of ['TermKite.html','TermKite-Lite.html']){
 const doc=fs.readFileSync(path.join(process.env.TERMKITE_DIST||'dist',file),'utf8')
 const hash=data=>createHash('sha256').update(data)
 const js=doc.slice(doc.lastIndexOf('<script>')+8,doc.lastIndexOf('</script>'))
 assert(doc.includes("'sha256-"+hash(js).digest('base64')+"'"))
 assert(!/<script[^>]*\ssrc=|<(?:img|link|iframe)[^>]+\b(?:src|href)="https?:/i.test(doc))
 assert(doc.includes("connect-src blob:;")&&!doc.includes('serviceWorker.register('))
 let count=0
 for(const a of doc.matchAll(/id="tk:([^"]+)" data-sha="(\w+)">([^<]+)<\/script>/g)){
  const raw=gunzipSync(Buffer.from(a[3],'base64'))
  assert.equal(hash(raw).digest('hex'),a[2],a[1])
  count++
 }
 assert.equal(count,file.includes('Lite')?187:191)
 console.log('PASS',file,'CSP + embedded assets',count)
}
function run(exe,args){
 const r=spawnSync(exe,args,{stdio:'inherit',timeout:210000})
 if(r.error)throw r.error
 if(r.status!==0)throw Error(args.join(' ')+' failed ('+r.status+')')
}
const engines=process.argv.slice(2)
for(const engine of engines.length?engines:['chromium','webkit']){
 assert(['chromium','webkit'].includes(engine))
 for(const which of ['media','assignment','carry','workflow','persist','layout'])run(process.execPath,['test/'+which+'.cjs',engine])
}
