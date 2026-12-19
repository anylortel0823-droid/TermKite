import {build} from 'vite'
import vue from '@vitejs/plugin-vue'
import fs from 'node:fs'
import path from 'node:path'
import {fileURLToPath} from 'node:url'
import {createHash} from 'node:crypto'
import {gzipSync} from 'node:zlib'
process.chdir(fileURLToPath(new URL('.',import.meta.url)))
const out='dist'
fs.mkdirSync(out,{recursive:true})
if(fs.lstatSync(out).isSymbolicLink())throw Error('dist cannot be a link')
function sha(b,fmt='hex'){return createHash('sha256').update(b).digest(fmt)}
const text=f=>fs.readFileSync(f,'utf8')
async function bundle(input,format){
 const {output}=await build({configFile:false,mode:'portable',base:'./',publicDir:false,plugins:[vue()],logLevel:'warn',
  build:{target:'safari17',cssTarget:'safari17',write:false,assetsInlineLimit:2500000,cssCodeSplit:false,
   rollupOptions:{input,output:{format,inlineDynamicImports:true}}}})
 const chunks=output.filter(x=>x.type==='chunk')
 if(chunks.length!==1)throw Error('Unexpected external scripts in '+input)
 const code=chunks[0].code.replaceAll('\r\n','\n').replace(/<\/script/gi,'<\\/script')
 const css=output.find(x=>x.fileName.endsWith('.css'))?.source
 const extra=output.filter(x=>x.type==='asset'&&!/\.(css|wasm)$/.test(x.fileName))
 if(extra.length)throw Error('Unexpected resources '+extra.map(x=>x.fileName))
 return {code,css}
}
let {code,css}=await bundle('src/main.ts','iife')
// These prints are shared by the animated header, cover crops, and night mode.
// Ship each WebP only once, even when referenced from both CSS and Vue.
const prints=[...new Set(css.match(/data:image\/webp;base64,[a-zA-Z0-9+/=]+/g))]
for(const [i,src] of prints.entries()){
 css=css.replaceAll('url('+src+')','var(--tk-print-'+i+')')
 code=code.replaceAll(JSON.stringify(src),'tkPrints['+i+']')
}
code='(()=>{const tkPrints='+JSON.stringify(prints)+';tkPrints.forEach((src,i)=>document.documentElement.style.setProperty("--tk-print-"+i,"url("+src+")"));'+code+'\n})();'
if(!css||css.length<100000||code.includes('http://localhost:')||css.includes('</style>'))throw Error('Unexpected page output')
const pdf='node_modules/pdfjs-dist/'
let notices=text('public/notices/overview.txt')
for(const f of fs.readdirSync('public/notices').filter(n=>n!=='overview.txt').sort()){
 notices+='\n\n--------------- '+f+' ---------------\n\n'+text('public/notices/'+f)
}
const files=new Map()
function put(k,b,expected=''){
 if(files.has(k)||!/^[\w.-]+(\/[\w.-]+)?$/.test(k))throw Error('Invalid resource '+k)
 const hash=sha(b)
 if(expected&&expected!==hash)throw Error('Unexpected hash for '+k)
 const data=gzipSync(b,{level:9}).toString('base64')
 files.set(k,'<script type="application/octet-stream" id="tk:'+k+'" data-sha="'+hash+'">'+data+'</script>')
}
for(const dir of ['cmaps','standard_fonts']){
 for(const name of fs.readdirSync(pdf+dir).sort()){
  const f=dir+'/'+name
  if(name.startsWith('LICENSE'))notices+='\n\n--------------- '+f+' ---------------\n\n'+text(pdf+f)
  else put(f,fs.readFileSync(pdf+f))
 }
}
for(const n of ['pdf.min.mjs','pdf.worker.min.mjs'])put(n,fs.readFileSync(pdf+'legacy/build/'+n))
for(const n of ['sample','campus'])put(n,fs.readFileSync('public/'+n+'.shelf.zip'))
put('notices',Buffer.from(notices))
fs.writeFileSync(path.join(out,'NOTICES.txt'),notices)
const policy="default-src 'none'; script-src 'sha256-"+sha(code,'base64')+"' blob: 'wasm-unsafe-eval'; worker-src blob:; style-src 'unsafe-inline'; font-src data: blob:; img-src data: blob:; connect-src blob:; object-src 'none'; base-uri 'none'; form-action 'none'; frame-src 'none'"
const icon=fs.readFileSync('src/brand/kite.svg').toString('base64')
function render(lite){
 const filename=lite?'TermKite-Lite.html':'TermKite.html'
 const html='<!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="'+policy+'">'+
 '<meta name="referrer" content="no-referrer"><link rel="icon" type="image/svg+xml" href="data:image/svg+xml;base64,'+icon+'"><meta name="termkite-edition" content="'+(lite?'lite':'full')+'">'+
 '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover"><title>TermKite 学期风筝'+(lite?' · 轻量版':'')+'</title><style>'+css+'</style></head>'+
 '<body><div id="app"><section style="margin:10vh auto;max-width:33em;padding:2em;color:#284e48;font:16px/1.8 system-ui"><h2>TermKite · 学期风筝</h2><p>正在打开本机书架…</p><p>若一直停在这里，当前工具可能只支持预览。请先解压到固定文件夹。</p><p>电脑用新版 Chrome 或 Safari 打开 HTML。iPhone 请用支持 JavaScript 的本地 HTML 工具导入，勿在聊天窗口直接预览。较慢的设备可试用轻量版。</p></section></div>'+
 [...files.values()].join('')+'<script>'+code+'</script></body></html>'
 fs.writeFileSync(path.join(out,filename),html)
 console.log(filename,Buffer.byteLength(html),'bytes',files.size,'assets SHA256',sha(html))
}
render(true)
const worker=await bundle('src/web/ocr.worker.ts','es')
// Classic blob: workers are usable in local-file viewers that block module
// workers. ORT computes a default URL even with wasmBinary set. Always use
// the supplied bytes. This base is inert and contains no installation path.
if(!worker.code.includes('import.meta.url'))throw Error('Check worker bundling after ORT upgrades')
put('ocr.worker.js',Buffer.from(worker.code.replaceAll('import.meta.url','"termkite-local:///ocr.worker.js"')))
put('wasm',fs.readFileSync('node_modules/onnxruntime-web/dist/ort-wasm-simd-threaded.wasm'))
put('det',fs.readFileSync('public/engine/det.onnx'),'d2a7720d45a54257208b1e13e36a8479894cb74155a5efe29462512d42f49da9')
put('rec',fs.readFileSync('public/engine/rec.onnx'),'48fc40f24f6d2a207a2b1091d3437eb3cc3eb6b676dc3ef9c37384005483683b')
render(false)
