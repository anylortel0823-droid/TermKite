import {embedded,lite} from './embedded'
import {decodeBackup} from './carry'
import {memoryOnly} from './store'
import {ref,computed} from 'vue'
import {decode,all,check,describe,create,revise,digest,clean,MiB,State,safeURL} from './history'
import {library} from './store'
import {selection,collection,backup,restore,importFiles,textInput,outName,calendar,bundle,cleanName,filename,mime,ext} from './transfer'
import {extract,render} from './documents'
import {normalize,matchesShelf} from '../study'
import type {Item} from '../model'

export const working=ref(''),activity=ref(''),offlineState=ref(lite?'轻量版 · 不含图片识别':'完整版 · 内置图片识别')
export const deviceStorage=ref('')
export const backupDate=ref(0),needsBackup=ref(false)
export const progress=computed(()=>working.value||activity.value)
let checkedLite=false
let messageId=0,notice='',indexing=false
function announce(message:string){notice=message;messageId++}
const report=(v:string)=>{working.value=v}
const wait=(ms:number)=>new Promise(r=>setTimeout(r,ms))
export async function estimate(){
 if(memoryOnly.value){deviceStorage.value='页面关闭后临时资料会清空';return}
 try{
   const m=await navigator.storage?.estimate?.()
   deviceStorage.value=m?.usage?('当前存储空间已用约 '+(m.usage/MiB).toFixed(1)+' MB'):'由浏览器管理本地空间'
 }catch{deviceStorage.value='由浏览器管理本地空间'}
}
export async function requestSpace(){
 if(!navigator.storage?.persist)return false
 return navigator.storage.persist().catch(()=>false)
}
export function selectFiles(photos=false,single=false):Promise<File[]>{
 return new Promise(resolve=>{
  const input=document.createElement('input')
  input.type='file';input.multiple=!single
  if(photos)input.accept='image/*'
  input.style.cssText='position:fixed;left:-100px;top:0;width:1px;height:1px;opacity:0'
  let closed=false
  const finish=()=>{
   if(closed)return
   closed=true
   const list=Array.from(input.files||[])
   input.remove();window.removeEventListener('focus',fallback)
   resolve(list)
  }
  const fallback=()=>setTimeout(()=>{if(!input.files?.length)finish()},1200)
  input.addEventListener('change',finish,{once:true})
  input.addEventListener('cancel',finish,{once:true})
  if(!('oncancel' in input))window.addEventListener('focus',fallback)
  document.body.appendChild(input);input.click()
 })
}
async function busy<T>(label:string,run:()=>Promise<T>){
 check(!working.value,'上一项操作还在进行，请稍等')
 report(label)
 try{return await run()}finally{report('')}
}
function processNext(){
 if(indexing||document.hidden)return
 indexing=true
 window.setTimeout(async()=>{
  let pending=true
  try{
   while(!document.hidden){
    const s=library.data,id=s.files.find(i=>s.index[i]?.status==='wait'&&!s.hidden.includes(i))
    if(!id)break
    const d=describe(s,id);activity.value='读取 · '+d.name
    let result
    try{result=await extract(d,await library.read(id))}
    catch{result={body:'',via:'',status:'error',info:'暂时无法读取，请先检查资料完整性'}}
    await library.update(state=>{if(state.index[id]?.status==='wait')state.index[id]=result},false)
    await wait(35)
   }
  }catch{pending=false;announce('读取进度保存失败，请检查浏览器可用空间')}
  finally{activity.value='';indexing=false;if(pending&&library.data.files.some(id=>library.data.index[id]?.status==='wait'&&!library.data.hidden.includes(id)))processNext()}
 },40)
}
export function search(s:State,q:string){
 const rows=all(s),map=new Map(rows.map(x=>[x.id,x]))
 const found:Record<string,{by:string,text:string,page?:number}>={}
 const word=normalize(q);if(!word)return found
 for(const item of rows){
  if(item.hidden||item.trash||item.id.length!==64)continue
  const groupIDs=new Set(item.groups)
  for(const g of groupIDs)for(const p of map.get(g)?.groups||[])groupIDs.add(p)
  const groups=[...groupIDs].map(id=>map.get(id)).filter((g):g is Item=>!!g&&!g.trash&&!g.hidden)
  const course=groups.find(g=>matchesShelf(g,word))
  const idx=s.index[item.id]
  const choices=[
   ['文件名',item.name],['标签',item.tags.join(' ')],['备注',item.note],
   ['来源',item.sources.join(' ')],['书架或资料包',groups.map(g=>g.name+' '+g.alias).join(' ')],
   ['课程号',course?course.name+' · '+q:''],['链接',item.link],[idx?.via||'正文',idx?.body||'']
  ]
  for(const [by,text] of choices){
   if(!text)continue
   const norm=normalize(text),i=norm.indexOf(word)
   const compact=by==='图片文字'||by.startsWith('PDF')
   if(i<0&&(!compact||!norm.replace(/\s/g,'').includes(word.replace(/\s/g,''))))continue
   let pos=i
   if(pos<0){
    let compactIndex=norm.replace(/\s/g,'').indexOf(word.replace(/\s/g,''))
    pos=0;while(compactIndex>0&&pos<norm.length)if(!/\s/.test(norm[pos++]))compactIndex--
   }
   const start=Math.max(0,pos-32),hit=(start?'…':'')+text.slice(start,pos+word.length+58).replace(/\s+/g,' ')
   found[item.id]={by,text:hit,page:by.startsWith('PDF')?text.slice(0,pos).split('\f').length:0};break
  }
 }
 return found
}
type Output={files:File[],message:string,share?:boolean,guard?:()=>Promise<void>,text?:string}
import {shallowRef} from 'vue'
export const output=shallowRef<Output>()
export const shareAvailable=computed(()=>{
 const d=output.value
 try{return !!navigator.share&&!!d&&(d.text||(!navigator.canShare||navigator.canShare({files:d.files})))}catch{return false}
})
function present(files:File[],message:string,share=false,extra:Partial<Output>={}){
 output.value={files,message,share,...extra};return true
}
function saveBlob(blob:Blob,name:string,message:string){
 return present([new File([blob],name,{type:blob.type||mime(ext(name))})],message)
}
function stamp(){const d=new Date();return new Date(d.valueOf()-d.getTimezoneOffset()*60000).toISOString().slice(0,19).replace(/\D/g,'')}
async function verify(){
 const s=library.data
 const issues:string[]=[]
 for(const [i,key] of s.files.entries()){
  report('核对 '+(i+1)+' / '+s.files.length)
  try{const v=await library.read(key);check(v.length===describe(s,key).size,'副本长度不同')}
  catch{issues.push(describe(s,key).name)}
 }
 return {count:s.files.length,issues}
}
async function portable(a:any){
 const subset=!!a.ids
 const s=library.data,need=new Set(selection(s,a.ids))
 const parts:Set<string>[]=[new Set()]
 let amount=0
 for(const id of s.files){
  if(!need.has(id))continue
  const n=describe(s,id).size
  if(amount+n>224*MiB||parts.at(-1)!.size>=14000){parts.push(new Set());amount=0}
  parts.at(-1)!.add(id);amount+=n
 }
 const date=stamp(),outputs:File[]=[]
 let count=0
 for(const [i,part] of parts.entries()){
  const out=await backup(a.ids,report,s,part)
  const order=parts.length===1?'':'-'+String(i+1).padStart(2,'0')+'-of-'+parts.length
  const name='TermKite-'+(subset?'handoff-':'')+date+order+'.shelf.zip'
  outputs.push(new File([out.blob],name,{type:'application/zip'}));count+=out.files
 }
 const missing=[...need].filter(k=>k.length===64).length-count
 if(!subset)await library.update(st=>{st.backed=s.changed},false)
 const label=subset?'所选资料与关联记录':'书架备份'
 return present(outputs,label+' · '+count+' 份副本'+(missing?'，另有 '+missing+' 份只有记录':'')+(parts.length>1?'。共 '+parts.length+' 包，请逐个保存，在另一端依次恢复，缺少的副本会随下一包补齐。':'。请存到「文件」，在另一端从备份恢复。'))
}
async function ingest(files:File[],origin:string){
 if(!files.length)return false
 const r=await busy('正在收资料',()=>importFiles(files,origin,report))
 announce('已收下 '+r.count+' 份'+(r.duplicates?'，合并 '+r.duplicates+' 份重复资料':''))
 processNext();return true
}
async function recover(file:Blob){
 const r=await busy('核对资料',()=>restore(file,report))
 announce(r.added||r.changes?'新增 '+r.added+' 份副本 · 合并 '+r.changes+' 条修改'+(r.missing?' · '+r.missing+' 份没有原件':''):'已是相同版本，无重复新增')
 processNext()
 return r
}
export async function execute(op:string,a:any={},objects?:File[]):Promise<any>{
 // Invoke pickers immediately within the trusted tap. WebKit drops user
 // activation after certain async operations (e.g. a database request).
 if(op==='pick'||op==='photo')return ingest(await selectFiles(op==='photo'),op==='photo'?'相册':'文件选取')
 if(op==='drop')return ingest(objects||[],'拖放')
 if(op==='restoreText')return recover(decodeBackup(a.text))
 if(op==='restore'){
  const [file]=await selectFiles(false,true)
  return file?recover(file):false
 }
 if(op==='link'){
  const url=describe(library.data,a.id).link
  check(safeURL(url),'不支持此网址')
  window.open(url,'_blank','noopener,noreferrer')
  return true
 }
 if(op==='paste'){
  try{return await navigator.clipboard.readText()}catch{throw Error('请长按输入框并选择「粘贴」')}
 }
 if(op==='clipboard'){
  try{await navigator.clipboard.writeText(a.text);return true}catch{throw Error('请长按文字复制，或使用系统分享')}
 }
 if(op==='appearance')return true
 await library.ready()
 if(op==='status'){
  await library.refresh()
  // If this reader shares storage between local HTML files, pick up scans
  // first collected in the light edition once the models are available.
  if(!lite&&!checkedLite){
   if(Object.values(library.data.index).some(i=>i.status==='lite')){
    await library.update(st=>{
     for(const i of Object.values(st.index))if(i.status==='lite')i.status='wait'
    },false)
   }
   checkedLite=true
  }
  const s=library.data
  needsBackup.value=s.changed>s.backed;backupDate.value=s.backed
  if(!indexing&&s.files.some(k=>s.index[k]?.status==='wait'&&!s.hidden.includes(k)))processNext()
  return {serial:s.revision,lan:{paired:false,state:'idle'},work:working.value,index:activity.value,messageId,notice}
 }
 const s=library.data
 if(op==='snapshot'){
  const list=all(s)
  return {serial:s.revision,mobile:true,auto:false,device:s.device.slice(0,6),items:list.filter(i=>i.id.length===64),groups:list.filter(i=>i.id.length!==64)}
 }
 if(op==='sample'){
  return recover(new Blob([embedded(a.campus?'campus':'sample') as BlobPart]))
 }
 if(op==='text'){const id=await textInput(a);processNext();return id}
 if(op==='group')return library.update(st=>create(st,a))
 if(op==='patch'){await library.update(st=>revise(st,a));processNext();return true}
 if(op==='search')return search(s,a.q)
 if(op==='submissionZip'){const id=await busy('正在合成提交包',()=>bundle(a));processNext();return id}
 if(op==='backup'||op==='handoff')return busy('整理副本与记录',()=>portable(a))
 if(op==='verify')return busy('正在检查',verify)
 if(op==='export')return busy('打包中',async()=>saveBlob(await collection(a.ids,a.group),cleanName(a.name||'资料包')+'.zip','文件与清单，可解压查看。请留意清单中的备注与来源。'))
 if(op==='outName')return outName(a)
 if(op==='detail'){
  const d=describe(s,a.id)
  return {body:s.index[a.id]?.body||'',edits:s.records[a.id].length,available:d.storage==='copy',path:'',sourceAvailable:false}
 }
 if(op==='preview'){
  const d=describe(s,a.id)
  try{return await render(await library.read(a.id,false),d,a.page,a.bound)}
  catch{throw Error('暂时无法预览，请另存后用「文件」打开')}
 }
 if(op==='retry'){
  await library.update(st=>{check(st.files.includes(a.id),'请先恢复文件副本');st.index[a.id]={status:'wait',via:'',body:'',info:''}},false)
  processNext();return true
 }
 if(op==='open'||op==='share'||op==='save'||op==='shareText'){
  if(a.calendar)return saveBlob(new Blob([calendar(a)],{type:'text/calendar'}),outName(a),'用日历打开或另存到「文件」。')
  if(op==='shareText'){
   const text=new TextDecoder().decode(await library.read(a.id))
   return present([],'仅分享文字与链接',true,{text})
  }
  const ids:string[]=a.ids||[a.id]
  check(ids.length&&ids.reduce((sum,id)=>sum+describe(s,id).size,0)<=256*MiB,'合计超过 256 MB，请分批分享')
  const files:File[]=[]
  for(const id of ids){
   const name=a.task?outName(a):filename(describe(s,id))
   const b=await library.read(id)
   files.push(new File([b as BlobPart],name,{type:mime(ext(name))}))
  }
  if(a.task)outName(a)
  return present(files,a.task?'仅发出这份稿件，交稿后再手动标记。':'导出的是副本，书架中的原件保持不变。',op==='share',
   a.task?{guard:async()=>{await library.refresh();outName(a)}}:{})
 }
 throw Error('当前网页版不支持此操作')
}
