import {Archive,Reader} from './archive'
import {library} from './store'
import {State,MAX_FILE,MAX_META,MAX_ARCHIVE,MiB,check,decode,bytes,heads,describe,digest,mergeHistory,edit,clean,HASH,GROUP,isMap,safeURL,assertDraft,revise} from './history'
import type {Item} from '../model'

export const ext=(n:string)=>n.match(/\.([a-zA-Z0-9]{1,14})$/)?.[1].toLowerCase()||''
export function category(fmt:string){
 if(/^(png|jpe?g|webp|bmp|gif|heic|heif|tiff?|avif)$/.test(fmt))return 'image'
 if(fmt==='pdf')return 'pdf'
 if(/^(docx?|docm|odt|rtf)$/.test(fmt))return 'word'
 if(/^(xlsx?|xlsm|ods|csv|tsv)$/.test(fmt))return 'sheet'
 if(/^(pptx?|pptm|odp)$/.test(fmt))return 'slide'
 if(/^(txt|md|log|json|xml|html?|tex|srt|yaml|py|java|c|cpp|h|ts|js|css|r|rmd|qmd|rtex|bib|rst|org|markdown|vtt|lrc|sql|sas|do|jl|m|ino|ipynb|go|rs|swift|kt|kts|dart|cs|scala|lua|hs|hpp|cc|cxx|f90|asm|vhd|sv|v|jsx|tsx|vue|yml|toml|jsonl|geojson|gpx|kml|smi|fasta|fa|cif|mol|abc|ly|musicxml|textgrid|typ)$/.test(fmt))return 'text'
 return 'other'
}
export const mime=(suffix:string)=>({
 pdf:'application/pdf',png:'image/png',jpg:'image/jpeg',jpeg:'image/jpeg',bmp:'image/bmp',gif:'image/gif',webp:'image/webp',
 heic:'image/heic',heif:'image/heif',avif:'image/avif',txt:'text/plain',csv:'text/csv',md:'text/markdown',
 docx:'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
 xlsx:'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
 pptx:'application/vnd.openxmlformats-officedocument.presentationml.presentation',
 mp4:'video/mp4',mov:'video/quicktime',wav:'audio/wav',m4a:'audio/mp4',mp3:'audio/mpeg',zip:'application/zip',ics:'text/calendar',
 doc:'application/msword',xls:'application/vnd.ms-excel',ppt:'application/vnd.ms-powerpoint'
} as Record<string,string>)[suffix]||'application/octet-stream'
export const cleanName=(s:string)=>clean(s,200).replace(/[\/\\:*?"<>|\u202a-\u202e\u2066-\u2069]/g,'_').replace(/^\.+|[\s.]+$/g,'').replace(/^(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:$|\.)/i,'_$&')||'资料'
export function filename(d:Item){
 let title=cleanName(d.name),suffix=d.ext.toLowerCase()
 if(/^[a-z0-9]{1,14}$/.test(suffix)&&suffix!==ext(title))title+='.'+suffix
 if(/^(exe|msi|msp|com|dll|bat|cmd|ps1|psm1|psd1|pif|js|vbs|jse|lnk|url|scr|hta|cpl|reg|jar|wsf|wsh|chm|apk|application|appref-ms|gadget|mobileconfig|webloc|command|desktop|htm|html|xhtml|svg|svgz|mjs|cjs|vbe|ps1xml|sh|shtml)$/.test(ext(title)))title+='.bin'
 return title
}
const untyped=(filename:string,reported:string)=>{
 if(ext(filename))return filename
 const known=({ 'image/png':'png','image/jpeg':'jpg','image/heic':'heic','image/heif':'heif','application/pdf':'pdf','text/plain':'txt'} as Record<string,string>)[reported]
 return known?filename+'.'+known:filename
}
function admit(s:State,adds:Map<string,Uint8Array>,data:Uint8Array,name:string,source:string,link='',extra:Record<string,string>={}){
 check(data.length<=MAX_FILE,'单份文件请控制在 100 MB 内')
 const id=digest(data),suffix=ext(name),origin=clean(source,120)+' · '+clean(name,380)
 const changes:Record<string,string>={...extra,['src:'+digest(origin)]:origin}
 if(!s.records[id])Object.assign(changes,{name:clean(name,240)||'未命名资料',size:String(data.length),kind:link?'link':category(suffix),format:suffix,link})
 if(!s.files.includes(id))s.files.push(id)
 // Verified bytes can repair a previously missing or damaged local copy.
 adds.set(id,data)
 if(!s.index[id])s.index[id]={body:'',status:'wait',via:'',info:''}
 edit(s,id,changes)
 return id
}
export async function importFiles(files:File[],origin:string,report:(s:string)=>void){
 check(files.length&&files.length<=200,'一次请选 1 至 200 份资料')
 check(!files.some(f=>f.name.toLowerCase().endsWith('.shelf.zip')),'这是资料库备份，请在「传资料」里选择「从备份恢复」')
 check(files.every(f=>f.size<=MAX_FILE)&&files.reduce((n,f)=>n+f.size,0)<=MAX_ARCHIVE,'单份最多 100 MB，一次合计最多 256 MB。请分批导入')
 return library.update(async(s,adds)=>{
  const count=s.files.length
  for(const [i,file] of files.entries()){
   report('保存 '+(i+1)+' / '+files.length)
   const b=new Uint8Array(await file.arrayBuffer());check(b.length===file.size,'选取的文件不完整')
   admit(s,adds,b,untyped(file.name||'手机资料',file.type),origin)
  }
  return {count:s.files.length-count,duplicates:files.length-(s.files.length-count)}
 })
}
export async function textInput(a:any){
 const raw=String(a.text||'').trim()
 check(raw.length>0&&raw.length<=1000000,'请填写文字，长文档可用文件导入')
 const found=(raw.match(/https?:\/\/[^\s<>"'，。；！？、（）【】]+/ig)||[]).map(v=>v.replace(/[,;!?.)\]]+$/g,'')).find(v=>v.length<=2048&&safeURL(v))
 let title=clean(a.name,224)||clean((found?raw.slice(0,raw.indexOf(found)):raw.split('\n')[0]),52)||(found?new URL(found).hostname:'笔记')
 if(!title.toLowerCase().endsWith('.txt'))title+='.txt'
 return library.update((s,adds)=>admit(s,adds,bytes(raw),title,'网页版粘贴',found||''))
}
export async function restore(file:Blob,report:(s:string)=>void){
 check(file.size<=MAX_ARCHIVE+MAX_META,'备份太大。可以在电脑上导出需要的文件，解压后分批选取')
 report('校验目录与记录')
 const zip=new Reader(new Uint8Array(await file.arrayBuffer()),true)
 const data=zip.get('shelf-v1.json',MAX_META)
 check(decode(zip.get('manifest.sha256',64))===digest(data),'备份清单校验失败，未改动书架')
 let doc
 try{doc=JSON.parse(decode(data))}catch{throw Error('备份清单不是有效的文字记录，未改动书架')}
 check(isMap(doc)&&doc.version===1&&isMap(doc.records),'请使用 TermKite 或 Shelf 的完整备份')
 const fileIds:string[]=doc.files,hidden:string[]=doc.hidden||[],missing:string[]=doc.missing||[]
 for(const list of [fileIds,missing,hidden])check(Array.isArray(list)&&list.every(k=>typeof k==='string'&&(HASH.test(k)||GROUP.test(k))&&Object.hasOwn(doc.records,k))&&new Set(list).size===list.length,'资料记录无效或重复')
 const present=new Set(fileIds),absent=new Set(missing)
 check(fileIds.every(k=>HASH.test(k)&&!absent.has(k))&&missing.every(k=>HASH.test(k))&&zip.parts.size===fileIds.length+2,'备份目录不完整')
 for(const id of Object.keys(doc.records))check(GROUP.test(id)||HASH.test(id)&&(present.has(id)||absent.has(id)),'缺少必要记录')
 return library.update(async(s,adds)=>{
  const before=s.files.length,known=new Set(Object.keys(s.records))
  const additions=mergeHistory(s.records,doc.records)
  for(const k of hidden)if(!known.has(k))s.hidden.push(k)
  let total=0
  for(const [i,id] of fileIds.entries()){
   if(!(i%5)){report('校验副本 '+(i+1)+' / '+fileIds.length);await new Promise(r=>setTimeout(r,0))}
   const raw=zip.get('objects/'+id)
   total+=raw.length;check(total<=MAX_ARCHIVE,'解压后资料超过 256 MB，未改动书架')
   check(digest(raw)===id&&s.records[id].every(o=>!o.fields.size||o.fields.size.val===String(raw.length)),'副本校验不通过，未改动书架')
   const existing=s.files.includes(id)
   if(!existing)s.files.push(id)
   if(!existing||!s.index[id]||s.index[id].status==='error')s.index[id]={body:'',status:'wait',via:'',info:''}
   adds.set(id,raw)
  }
  const counts={added:s.files.length-before,changes:additions,missing:missing.filter(x=>!s.files.includes(x)).length}
  return counts
 })
}
export function selection(s:State,ids?:string[]){
 if(!ids)return Object.keys(s.records)
 const set=new Set(ids)
 for(const id of set){
  const item=describe(s,id)
  for(const parent of item.groups)if(s.records[parent]&&!s.hidden.includes(parent)&&heads(s.records[parent]).get('trash')!=='1')set.add(parent)
 }
 return [...set]
}
export async function backup(ids:string[]|undefined,report:(s:string)=>void,s=library.data,part?:Set<string>){
 const keys=selection(s,ids)
 const need=new Set(keys),files=s.files.filter(k=>need.has(k)&&(!part||part.has(k))),included=new Set(files)
 const missing=keys.filter(k=>HASH.test(k)&&!included.has(k))
 const records=Object.fromEntries(keys.map(k=>[k,s.records[k]]))
 const meta=bytes(JSON.stringify({version:1,records,files,missing,hidden:s.hidden.filter(k=>need.has(k))}))
 check(meta.length<=MAX_META,'修改记录过多，请按课程分批导出')
 const zip=new Archive()
 for(const [i,id] of files.entries()){
  report('检查副本 '+(i+1)+' / '+files.length)
  zip.add('objects/'+id,await library.read(id))
 }
 zip.add('shelf-v1.json',meta);zip.add('manifest.sha256',bytes(digest(meta)))
 return {blob:zip.build(),missing:missing.length,changed:s.changed,files:files.length}
}
export function outName(a:any){
 const s=library.data
 if(a.calendar){
  const job=describe(s,a.id)
  check(a.base===job.rev&&job.kind==='p'&&!job.trash&&!job.hidden&&job.due&&!job.conflicts.due,'请先核对任务与截止时间')
  return cleanName(job.name)+'.ics'
 }
 const d=describe(s,a.id)
 if(!a.task)return filename(d)
 const pack=describe(s,a.task)
 check(a.base===pack.rev&&a.itemRev===d.rev,'文件有更新，请重新核对')
 assertDraft(s,pack,d)
 const orig=filename(d),stem=String(a.stem||'').trim()
 if(!stem)return orig
 check(stem===cleanName(stem)&&stem.length<=66&&ext(orig),'请使用不含路径符号的简短名称')
 return stem+'.'+ext(orig)
}
export function calendar(a:any){
 outName(a)
 const job=describe(library.data,a.id)
 const stamp=(ms:number)=>new Date(ms).toISOString().replace(/[-:]/g,'').replace(/\.\d+Z$/,'Z')
 const escape=(v:string)=>v.replace(/\\/g,'\\\\').replace(/\r?\n/g,'\\n').replace(/([;,])/g,'\\$1')
 const rows=['BEGIN:VCALENDAR','VERSION:2.0','PRODID:-//TermKite//Study//ZH','BEGIN:VEVENT','UID:'+job.id+'@termkite.local','DTSTAMP:'+stamp(Date.now()),'DTSTART:'+stamp(+job.due),'SUMMARY:'+escape(job.name+' 截止'),'BEGIN:VALARM','TRIGGER:-PT1H','ACTION:DISPLAY','DESCRIPTION:'+escape(job.name+' 即将截止'),'END:VALARM','END:VEVENT','END:VCALENDAR']
 return rows.map(row=>{
  let s='',length=0
  for(const c of row){const n=bytes(c).length;if(n+length>75){s+='\r\n ';length=1}s+=c;length+=n}
  return s+'\r\n'
 }).join('')
}
function unique(title:string,used:Set<string>){
 const suffix=title.lastIndexOf('.')>0?title.slice(title.lastIndexOf('.')):''
 const stem=title.slice(0,title.length-suffix.length)
 let name=title,i=1
 while(used.has(name.normalize('NFKC').toLowerCase()))name=stem+' ('+(++i)+')'+suffix
 used.add(name.normalize('NFKC').toLowerCase());return name
}
export async function collection(ids:string[],group:string,submit=false){
 check(ids.length&&new Set(ids).size===ids.length,'请重新选择资料')
 const zip=new Archive(),s=library.data,g=group?describe(s,group):null
 const list=['\uFEFFTermKite · '+(g?.name||'资料清单'),g?.note||'']
 const used=new Set<string>(submit?[]:['资料清单.txt'])
 for(const id of ids){
  const d=describe(s,id)
  check(d.storage==='copy','有文件未离线保存，先从备份补齐')
  const title=unique(filename(d),used)
  zip.add(title,await library.read(id))
  list.push('',(g?.current===id?'【当前采用】':'')+title,d.tags.map(v=>'#'+v).join(' '),d.note,'来源 '+d.sources.join('、'),'SHA-256 '+d.id)
 }
 if(!submit)zip.add('资料清单.txt',bytes(list.join('\r\n')))
 return zip.build()
}
export async function bundle(a:any){
 const validate=(s:State)=>{
  const g=describe(s,a.task)
  check(g.kind==='p'&&g.rev===a.base&&!g.trash&&!g.hidden&&!Object.keys(g.conflicts).length,'请重新核对资料包')
  check(a.ids?.length>=2,'请至少选两份文件')
  for(const id of a.ids){
   const d=describe(s,id)
   check(!d.hidden&&!d.trash&&d.kind!=='link'&&d.groups.includes(g.id)&&a.revisions[id]===d.rev&&!Object.keys(d.conflicts).length,'文件有更新，请重新选择')
  }
 }
 validate(library.data)
 const title=String(a.stem||'').trim()
 check(title&&title===cleanName(title)&&title.length<=66,'请检查名称，避免特殊字符')
 const data=await collection(a.ids,a.task,true)
 check(data.size<=MAX_FILE,'合成的提交 ZIP 超过 100 MB，请减少所选资料')
 const body=new Uint8Array(await data.arrayBuffer())
 return library.update((s,adds)=>{
  validate(s)
  const id=admit(s,adds,body,title+'.zip','合成提交 ZIP','',{[a.task]:'1'})
  const draft=describe(s,id);check(!draft.hidden&&!draft.trash&&!Object.keys(draft.conflicts).length,'已有同内容文件，请先恢复或核对已有版本')
  revise(s,{ids:[a.task],fields:{current:id}})
  return id
 })
}
