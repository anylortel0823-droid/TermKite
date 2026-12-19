// Interoperable with core/src/cn/shelf/History.java. Every field keeps the
// heads the editor actually saw. Arrival time never decides which note wins.
import {sha256} from '@noble/hashes/sha2.js'
import type {Item} from '../model'
export const enc=new TextEncoder()
export const bytes=(s:string)=>enc.encode(s)
export const decode=(b:Uint8Array)=>new TextDecoder('utf-8',{fatal:true}).decode(b)
export const hex=(a:Uint8Array)=>Array.from(a,x=>x.toString(16).padStart(2,'0')).join('')
export const digest=(v:Uint8Array|string)=>hex(sha256(typeof v==='string'?bytes(v):v))
export const uid=()=>hex(crypto.getRandomValues(new Uint8Array(16)))
export const HASH=/^[0-9a-f]{64}$/,GROUP=/^[bpv][0-9a-f]{32}$/,UID=/^[0-9a-f]{32}$/
export const MiB=1024*1024,MAX_FILE=100*MiB,MAX_ARCHIVE=256*MiB,MAX_META=16*MiB
export function check(condition:any,message='记录格式不受支持'):asserts condition{
 if(!condition)throw Error(message)
}
export type Change={val:string,seen:string[]}
export type Op={id:string,author:string,target:string,time:number,fields:Record<string,Change>}
export type History=Record<string,Op[]>
export type RecordIndex={body:string,status:string,via:string,info:string}
export type State={revision:number,device:string,records:History,hidden:string[],files:string[],index:Record<string,RecordIndex>,backed:number,changed:number}
export const blank=():State=>({revision:0,device:uid(),records:{},files:[],hidden:[],index:{},backed:0,changed:0})
export const isMap=(a:any)=>a!==null&&typeof a==='object'&&!Array.isArray(a)
export const validTime=(v:string)=>/^[0-9]{12,13}$/.test(v)&&Number(v)>=915148800000&&Number(v)<7289654400000
export function safeURL(v:string){
 try{const url=new URL(v);return /^https?:\/\//i.test(v)&&!/[\\\s\u0000-\u001f]/.test(v)&&!!url.hostname&&!url.username&&!url.password&&!v.split('/')[2].includes('@')}catch{return false}
}
export function validate(o:Op,id:string){
 check(isMap(o)&&o.target===id&&typeof o.author==='string'&&UID.test(o.author)&&typeof o.id==='string'&&UID.test(o.id),'无效的修改来源')
 check(Number.isSafeInteger(o.time)&&o.time>0&&o.time<32503680000000&&isMap(o.fields),'修改日期或字段不正确')
 const keys=Object.keys(o.fields)
 check(keys.length>0&&keys.length<=1024&&bytes(JSON.stringify(o)).length<524288,'单次修改内容过多')
 for(const k of keys){
  check(/^(name|note|format|size|favorite|sorted|trash|current|due|handed|kind|alias|color|link|[bpv][a-f0-9]{32}|src:[a-f0-9]{64}|tag:.{1,64})$/u.test(k),'无法读取此版本的字段')
  const c=o.fields[k]
  check(isMap(c)&&typeof c.val==='string'&&c.val.length<=(k==='note'?32768:2048),'字段过长')
  check(Array.isArray(c.seen)&&c.seen.length<=1024&&c.seen.every(v=>typeof v==='string'&&UID.test(v)&&v!==o.id),'历史关系不正确')
  const v=c.val
  if(k==='size')check(/^\d{1,12}$/.test(v)&&Number(v)<=16*1024*MiB,'文件大小不正确')
  if(k==='link'&&v)check(safeURL(v),'链接格式不受支持')
  if(k==='current'&&v)check(!HASH.test(id)&&HASH.test(v),'选稿信息不完整')
  if(k==='due'||k==='handed'){
   check(id.startsWith('p')&&(!v||(k==='due'?validTime(v):HASH.test(v.slice(0,64))&&v[64]==='@'&&validTime(v.slice(65)))),'作业时间或记录无效')
  }
  if(k==='format'&&v)check(!/[/\\\u0000-\u001f]/.test(v),'文件格式不正确')
 }
}
function sameOperation(a:Op,b:Op){
 if(a.time!==b.time||a.target!==b.target||a.author!==b.author||Object.keys(a.fields).length!==Object.keys(b.fields).length)return false
 return Object.entries(a.fields).every(([k,c])=>c.val===b.fields[k]?.val&&c.seen.join()===b.fields[k].seen.join())
}
export function mergeHistory(into:History,input:History){
 const ids=new Map<string,Op>()
 for(const ops of Object.values(into))for(const o of ops)ids.set(o.id,o)
 let additions=0
 for(const [key,ops] of Object.entries(input)){
  check((HASH.test(key)||GROUP.test(key))&&Array.isArray(ops)&&ops.length,'无效的资料记录')
  const array=into[key]??(into[key]=[])
  for(const o of ops){
   validate(o,key)
   const old=ids.get(o.id)
   if(old){check(sameOperation(old,o),'发现内容不一致的同一条修改，未合并');continue}
   ids.set(o.id,o);array.push(o);additions++
  }
  // A selective hand-off may reference a collection not included in this
  // archive, but may never suppress another record's edits.
  for(const o of ops)for(const [k,field] of Object.entries(o.fields)){
   for(const s of field.seen){const prior=ids.get(s);if(prior)check(prior.target===key&&prior.fields[k],'无效的修改关系')}
  }
  const view=heads(array)
  check(view.get('name'),'资料名称缺失')
  if(HASH.test(key))check(view.get('size')&&view.get('kind'),'文件记录不完整')
 }
 return additions
}
export function heads(ops:Op[]){
 const obsolete=new Map<string,Set<string>>(),active=new Map<string,Map<string,string>>()
 let first=Number.MAX_SAFE_INTEGER,last=0
 for(const o of ops){
  first=Math.min(first,o.time);last=Math.max(last,o.time)
  for(const [k,c] of Object.entries(o.fields)){
   if(!active.has(k)){active.set(k,new Map);obsolete.set(k,new Set)}
   for(const prev of c.seen){active.get(k)!.delete(prev);obsolete.get(k)!.add(prev)}
   if(!obsolete.get(k)!.has(o.id))active.get(k)!.set(o.id,c.val)
  }
 }
 const values:Record<string,string>=Object.create(null),conflicts:Record<string,string[]>={}
 for(const [k,choices] of active){
  const list=[...new Set([...choices.keys()].sort().map(x=>choices.get(x)!))]
  if(list.length>1)conflicts[k]=list
  values[k]=k==='trash'&&list.includes('0')?'0':(GROUP.test(k)||k.startsWith('tag:'))&&list.includes('1')?'1':list[0]||''
 }
 return {first,last,active,conflicts,values,get:(k:string)=>values[k]||'',revision:()=>digest(ops.map(o=>o.id).sort().join(''))}
}
export function edit(s:State,id:string,fields:Record<string,string>){
 check(HASH.test(id)||GROUP.test(id),'找不到资料')
 const ops=s.records[id]??(s.records[id]=[]),old=heads(ops)
 const o:Op={id:uid(),author:s.device,target:id,time:Date.now(),fields:{}}
 for(const [k,val] of Object.entries(fields)){
  if(val==null||old.get(k)===val&&!old.conflicts[k])continue
  o.fields[k]={val,seen:[...(old.active.get(k)?.keys()||[])].sort()}
 }
 if(!Object.keys(o.fields).length)return false
 validate(o,id);ops.push(o);return true
}
export function describe(s:State,id:string,files?:Set<string>,hidden?:Set<string>):Item{
 const ops=s.records[id];check(!!ops,'该资料不可用')
 const {first,last,values,get,revision,conflicts}=heads(ops)
 const file=HASH.test(id),keys=Object.keys(values).sort()
 const present=files?files.has(id):s.files.includes(id)
 const index=s.index[id]
 return {
  id,rev:revision(),kind:file?get('kind'):id[0],name:get('name'),note:get('note'),color:get('color'),alias:get('alias'),
  groups:keys.filter(k=>GROUP.test(k)&&get(k)==='1'),tags:keys.filter(k=>k.startsWith('tag:')&&get(k)==='1').map(k=>k.slice(4)),
  sources:keys.filter(k=>k.startsWith('src:')&&get(k)).map(get),time:first,updated:last,
  current:get('current'),due:get('due'),handed:get('handed'),size:Number(get('size')),link:get('link'),ext:get('format'),
  hidden:hidden?hidden.has(id):s.hidden.includes(id),favorite:get('favorite')==='1',sorted:get('sorted')==='1',
  share:0,auto:false,trash:get('trash')==='1',storage:present?'copy':'missing',conflicts,
  status:index?.status||'name',via:index?.via||'',info:!present?'只恢复了记录，未找到文件副本':index?.info||''
 }
}
export const all=(s:State)=>{
 const files=new Set(s.files),hidden=new Set(s.hidden)
 return Object.keys(s.records).map(id=>describe(s,id,files,hidden))
}
export function assertDraft(s:State,pack:Item,d?:Item){
 check(pack?.kind==='p'&&!pack.trash&&!pack.hidden&&!Object.keys(pack.conflicts).length,'请先核对当前资料包')
 check(d&&d.id===pack.current&&d.groups.includes(pack.id)&&!d.trash&&!d.hidden&&!Object.keys(d.conflicts).length,'提交稿已变化，请重新核对')
 check(d.kind!=='link'&&s.files.includes(d.id),'请先保存提交稿原件')
}
export function revise(s:State,a:any){
 check(Array.isArray(a.ids)&&a.ids.length>0,'请先选择资料')
 for(const id of a.ids){
  const item=describe(s,id),fields:Record<string,string>={...a.fields}
  if(a.base)check(a.base===item.rev,'这条记录已有更新，保留了你的输入。请先复制后重新核对')
  for(const [key,val] of Object.entries(fields)){
   if(key==='name'){fields[key]=clean(val,240);check(fields[key],'名称不能为空')}
   if(key==='handed'){
    check(a.base&&item.kind==='p','请先核对作业')
    if(val==='confirm'){
      assertDraft(s,item,describe(s,item.current))
      fields[key]=item.current+'@'+Date.now()
    }else if(val)check(item.conflicts.handed?.includes(val),'请核对已有记录')
   }
   if(key==='current'&&val)check(!HASH.test(id)&&describe(s,val).groups.includes(id),'请先把文件加入这个集合')
   if(GROUP.test(key)){
    if(val==='1'){
     check(HASH.test(id)||item.kind==='p'&&key[0]==='b','资料包只能关联书架')
     const g=describe(s,key);check(!g.trash&&!g.hidden,'书架已移除')
    }else if(val==='0'&&s.records[key]&&heads(s.records[key]).get('current')===id)edit(s,key,{current:''})
   }
  }
  edit(s,id,fields)
  if(a.hidden===true&&!s.hidden.includes(id))s.hidden.push(id)
  if(a.hidden===false)s.hidden=s.hidden.filter(v=>v!==id)
 }
}
export const clean=(v:string='',n=240)=>v.replace(/[\x00-\x1f\u007f]/g,' ').trim().slice(0,n)
export function create(s:State,a:any){
 const {kind,alias,note,color,due}=a,name=clean(a.name,100),books:string[]=[...new Set<string>(a.courses||[])]
 check(/^[bpv]$/.test(kind)&&name,'请填写名称')
 const fields:Record<string,string>={name,color:clean(color,20),alias:clean(alias,320),note:(note||'').slice(0,5000)}
 for(const b of books){
  check(kind==='p'&&GROUP.test(b)&&b.startsWith('b'),'请选择课程书架')
  const g=describe(s,b);check(!g.hidden&&!g.trash,'书架已被移除');fields[b]='1'
 }
 for(const g of all(s))if(!g.trash&&g.kind===kind&&g.name===name){
  if(kind==='p'&&books.length&&g.groups.length&&!books.some(v=>g.groups.includes(v)))continue
  throw Error('已有同名集合，请加上学期或班级区分')
 }
 if(kind==='p'&&due)fields.due=due
 const id=kind+uid();edit(s,id,fields);return id
}
