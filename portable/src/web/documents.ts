import {moduleURL,embedded,lite,LocalPDFResources} from './embedded'
import {check,RecordIndex,MiB,decode} from './history'
import {Reader} from './archive'
import {mime} from './transfer'
import type {Item} from '../model'

const MAX_TEXT=300000
function parseXml(data:Uint8Array){
 const text=decode(data)
 check(!/<!DOCTYPE|<!ENTITY/i.test(text),'此文件含不支持的 XML 声明')
 const doc=new DOMParser().parseFromString(text,'application/xml')
 check(!doc.getElementsByTagName('parsererror').length,'无法读取文档结构')
 return doc
}
function extractOffice(data:Uint8Array,ext:string){
 const pkg=new Reader(data),pages:string[]=[]
 let cap=16*MiB
 function open(path:string){
  const content=pkg.get(path,Math.min(cap,8*MiB))
  cap-=content.length
  return parseXml(content)
 }
 const nodes=(el:Element|Document,tag:string)=>Array.from(el.getElementsByTagNameNS('*',tag))
 const collect=(el:Element|Document)=>nodes(el,'t').map(x=>x.textContent).join('')
 const ordered=(mask:RegExp)=>[...pkg.parts.keys()].filter(k=>mask.test(k)).sort((a,b)=>a.localeCompare(b,'en',{numeric:true}))
 if(/^xls/.test(ext)){
  const table=pkg.parts.has('xl/sharedStrings.xml')?nodes(open('xl/sharedStrings.xml'),'si').map(collect):[]
  for(const p of ordered(/^xl\/worksheets\/sheet\d+\.xml$/).slice(0,40)){
   let total=0
   const rows:string[]=[]
   for(const row of nodes(open(p),'row')){
    let line=''
    for(const cell of nodes(row,'c')){
     const t=cell.getAttribute('t'),v=nodes(cell,'v')[0]?.textContent||''
     const value=t==='s'?table[Number(v)]||'':t==='inlineStr'?collect(cell):v
     line+=value.slice(0,MAX_TEXT-total)+' ';total+=value.length+1
     if(total>=MAX_TEXT)break
    }
    rows.push(line.trim())
    if(total>=MAX_TEXT)break
   }
   pages.push(rows.join('\n'))
  }
 }else if(/^od/.test(ext)){
  const doc=open('content.xml')
  pages.push(nodes(doc,'p').map(n=>n.textContent||'').join('\n'))
 }else{
  const parts=ext.startsWith('ppt')?ordered(/^ppt\/slides\/slide\d+\.xml$/):['word/document.xml',...ordered(/^word\/(header|footer)\d+\.xml$/)]
  for(const p of parts.slice(0,120))pages.push(nodes(open(p),'p').map(collect).join('\n'))
 }
 return pages.join('\n').slice(0,MAX_TEXT)
}
function plain(data:Uint8Array,fmt:string){
 const s=data.subarray(0,2*MiB)
 let text=''
 if(s[0]===255&&s[1]===254)text=new TextDecoder('utf-16le').decode(s)
 else if(s[0]===254&&s[1]===255)text=new TextDecoder('utf-16be').decode(s)
 else try{text=decode(s)}catch{text=new TextDecoder('gb18030').decode(s)}
 if(fmt==='ipynb'){
  const cells=JSON.parse(text).cells
  return cells.map((c:any)=>Array.isArray(c.source)?c.source.join(''):String(c.source||'')).join('\n')
 }
 return text.replaceAll('\0','')
}
function canvas(w:number,h:number){
 const c=document.createElement('canvas')
 c.width=Math.max(1,Math.round(w));c.height=Math.max(1,Math.round(h))
 return c
}

export async function raster(data:Uint8Array,fmt:string,limit:number){
 const url=URL.createObjectURL(new Blob([data as BlobPart],{type:mime(fmt)})),im=new Image()
 try{
  await new Promise((resolve,reject)=>{im.onload=resolve;im.onerror=()=>reject(Error('请另存后用「文件」查看原图'));im.src=url})
  check(im.naturalWidth*im.naturalHeight<=64000000,'图片很大，请先另存后查看')
  const scale=Math.min(1,limit/Math.max(im.naturalWidth,im.naturalHeight))
  const c=canvas(im.naturalWidth*scale,im.naturalHeight*scale),ctx=c.getContext('2d')!
  ctx.fillStyle='white';ctx.fillRect(0,0,c.width,c.height);ctx.drawImage(im,0,0,c.width,c.height);return c
 }finally{URL.revokeObjectURL(url)}
}
let ocrWorker:Worker|undefined,retire:number
const release=()=>{ocrWorker?.terminate();ocrWorker=undefined}
async function ocr(c:HTMLCanvasElement){
 if(lite)throw Error('轻量版不含图片识别')
 const pixels=c.getContext('2d')!.getImageData(0,0,c.width,c.height).data
 const image={w:c.width,h:c.height,pixels}
 c.width=c.height=0
 clearTimeout(retire)
 const base=ocrWorker?null:{det:embedded('det'),rec:embedded('rec'),wasm:embedded('wasm')}
 ocrWorker??=new Worker(moduleURL('ocr.worker.js'))
 const worker=ocrWorker
 try{
  return await new Promise<string>((resolve,reject)=>{
   const timer=setTimeout(()=>{release();reject(Error('图片识别耗时过长'))},90000)
   worker.onmessage=e=>{clearTimeout(timer);if(e.data.error)reject(Error(e.data.error));else resolve(e.data.text)}
   worker.onerror=e=>{clearTimeout(timer);reject(Error(e.message||'识别模块暂不可用'))}
   worker.postMessage({image,base},[pixels.buffer,...(base?[base.wasm.buffer,base.det.buffer,base.rec.buffer]:[])])
  })
 }catch(e){release();throw e}
 finally{retire=window.setTimeout(release,26000)}
}
let pdfModule:any
async function withPdf<T>(data:Uint8Array,fn:(pdf:any)=>Promise<T>):Promise<T>{
 if(!pdfModule){
  const pdf=await import(/* @vite-ignore */moduleURL('pdf.min.mjs'))
  // A file: origin cannot reliably launch submodules from a second worker.
  // Load PDF.js's built-in single-thread fallback in this same document.
  await import(/* @vite-ignore */moduleURL('pdf.worker.min.mjs'))
  pdfModule=pdf
 }
 const task=pdfModule.getDocument({data,stopAtErrors:false,useSystemFonts:true,isEvalSupported:false,enableXfa:false,
   enableHWA:false,useWasm:false,enableScripting:false,isImageDecoderSupported:false,maxImageSize:16777216,
   disableWorkerRendering:true,useWorkerFetch:false,cMapPacked:true,BinaryDataFactory:LocalPDFResources})
 try{return await fn(await task.promise)}finally{await task.destroy().catch(()=>{})}
}
async function pageCanvas(page:any,bound:number){
 const unit=page.getViewport({scale:1}),viewport=page.getViewport({scale:bound/Math.max(unit.width,unit.height)})
 const c=canvas(viewport.width,viewport.height)
 await page.render({canvas:c,canvasContext:c.getContext('2d'),viewport,annotationMode:0}).promise
 return c
}
export async function render(data:Uint8Array,doc:Item,page=0,bound=1080){
 const output=(c:HTMLCanvasElement,pages:number)=>{
   const src=c.toDataURL('image/jpeg',bound>500?.91:.74)
   c.width=c.height=0;return {src,pages}
 }
 if(doc.kind==='pdf')return withPdf(data,async pdf=>output(await pageCanvas(await pdf.getPage(Math.min(pdf.numPages,Math.max(1,page+1))),bound),pdf.numPages))
 check(doc.kind==='image','不支持该预览')
 return output(await raster(data,doc.ext,bound),1)
}
export async function extract(d:Item,data:Uint8Array):Promise<RecordIndex>{
 let body='',via='正文',info=''
 const fmt=d.ext.toLowerCase()
 try{
  if(d.kind==='pdf'){
   via='PDF 正文'
   body=await withPdf(data,async pdf=>{
    const pages:string[]=[];let count=0,scans=0
    for(let i=1;i<=Math.min(pdf.numPages,80)&&count<MAX_TEXT;i++){
     const page=await pdf.getPage(i)
     const text=await page.getTextContent()
     let line=text.items.map((v:any)=>(v.str||'')+(v.hasEOL?'\n':'')).join('').trim()
     if(!line&&!lite&&scans<2){
      scans++;via='PDF 正文与识别'
      try{line=await ocr(await pageCanvas(page,1250))}catch{info='部分页面未能识别，仍可查看原件'}
     }else if(!line)info=lite?'轻量版仅提取文字层，仍可翻阅原件':'仅识别前两张扫描页，仍可翻阅原件'
     count+=line.length;pages.push(line);page.cleanup()
    }
    if(pages.length<pdf.numPages)info='已提取前 '+pages.length+' 页，可继续翻阅原件'
    return pages.join('\f')
   })
  }else if(d.kind==='image'){
   if(lite)return {body:'',via:'',status:'lite',info:'轻量版保留原图，可搜文件名、标签和备注。完整版可识别图片文字。'}
   via='图片文字';body=await ocr(await raster(data,fmt,1880))
  }else if(/^(docx|docm|pptx|pptm|xlsx|xlsm|odt|ods|odp)$/.test(fmt)){
   body=extractOffice(data,fmt)
  }else if(d.kind==='text'||d.kind==='link'||/^(csv|tsv)$/.test(fmt)){
   body=plain(data,fmt)
  }else return {body:'',status:'name',info:'已保存原件。可搜文件名、标签和备注。',via:''}
  body=body.trim()
  if(lite&&info.startsWith('轻量版'))return {body:body.slice(0,MAX_TEXT),status:'lite',info,via}
  if(!body)return {body:'',status:'empty',info:info||'未读出可检索文字，原件仍保留',via}
  if(body.length>MAX_TEXT)info='已为前 30 万字建立索引'
  return {body:body.slice(0,MAX_TEXT),status:'ready',via,info}
 }catch(e){
  console.warn('本机提取失败',d.kind,(e as Error).message)
  return {body:'',status:'error',info:d.kind==='image'?'图中文字暂未识别，原图已保留。':'正文暂不可读，请导出查看原件。',via:''}
 }
}
