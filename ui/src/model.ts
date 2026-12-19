import {reactive,computed,watch, nextTick} from 'vue'
import {recommend} from './study'
export interface Item {
 id:string; name:string;kind:string;time:number;updated:number;share:number;hidden:boolean;trash:boolean;rev:string;
 conflicts:Record<string,string[]>;tags:string[];groups:string[];sources:string[];sorted:boolean;favorite:boolean;note:string;
 storage:string;size:number;status:string;via:string;info:string;link:string;ext:string;alias:string;color:string;current:string;auto:boolean;due:string;handed:string
}
type Panel={kind:string,id?:string,ids?:string[],preset?:string,extra?:any}
function recentQueries():string[]{
 try{
  const list=JSON.parse(localStorage.getItem('queries')||'[]')
  return Array.isArray(list)?list.filter(word=>typeof word==='string').slice(0,8):[]
 }catch{return []}
}
const browser:any=window
export const mobile=!!browser.ShelfNative
const native=browser.chrome?.webview
const pending=new Map<number,{resolve:Function,reject:Function}>()
let seq=0
export function call(op:string,args:any={},objects?:any[]):Promise<any>{
 return new Promise((resolve,reject)=>{
    const msg={seq:++seq,op,args}
    pending.set(seq,{resolve,reject})
    try{
      if(mobile)browser.ShelfNative.send(JSON.stringify(msg))
      else if(native) {
        if(objects)native.postMessageWithAdditionalObjects(JSON.parse(JSON.stringify(msg)),objects)
        else native.postMessage(JSON.parse(JSON.stringify(msg)))
      }else throw Error('请从 TermKite 客户端打开')
    }catch(e){pending.delete(msg.seq);reject(e)}
 })
}
browser.shelfReply=(data:any)=>{
 const req=pending.get(data.seq)
 if(!req)return
 pending.delete(data.seq)
 if(data.error)req.reject(Error(data.error));else req.resolve(data.value)
}
native?.addEventListener('message',(e:any)=>browser.shelfReply(e.data))
export const state=reactive({
 ready:false,error:'',items:[] as Item[],groups:[] as Item[],auto:false,device:'',serial:-1,
 pulse:{lan:{}} as any, page:'inbox',group:'',filter:'all',order:'recent',q:'',hits:{} as Record<string,{by:string,text:string,page?:number}>,
 searching:false,selection:[] as string[],panels:[] as Panel[],toast:'',bad:false,
 confirm:null as any,limit:100,organizing:false,picking:false,grid:localStorage.getItem('layout')==='grid',
 history:recentQueries(),
})
export const top=computed(()=>state.panels[state.panels.length-1])
export const docs=computed(()=>new Map(state.items.map(i=>[i.id,i])))
export const shelves=computed(()=>new Map(state.groups.map(i=>[i.id,i])))
export const current=computed(()=>shelves.value.get(state.group))
export const main=computed(()=>state.items.filter(i=>!i.trash&&!i.hidden))
export const liveGroups=computed(()=>state.groups.filter(i=>!i.trash&&!i.hidden))
export const conflicts=(i:Item)=>!!i&&Object.keys(i.conflicts||{}).length>0
export const unfiled=(i:Item)=>!i.sorted&&!i.groups.some(id=>shelves.value.has(id)&&!shelves.value.get(id)?.trash)
export const inbox=computed(()=>main.value.filter(unfiled))
export const counts=computed(()=>{
 const m=new Map<string,number>()
 for(const item of main.value)for(const id of item.groups)m.set(id,(m.get(id)||0)+1)
 return m
})
export function members(id:string){return main.value.filter(d=>d.groups.includes(id))}
export function groupsOf(d:Item){return d.groups.map(id=>shelves.value.get(id)).filter(g=>g&&!g.trash)}
export function docLabels(k:string){return ({word:'Word',pdf:'PDF',sheet:'表格',slide:'演示',image:'图片',text:'文字',link:'链接',other:'其他'} as any)[k]||'文件'}
export function groupLabel(kind:string){return ({p:'资料包',b:'书架',v:'版本组'} as any)[kind]||'集合'}
export function size(n:number){
 if(!n)return '0 B'
 const i=Math.min(3,Math.floor(Math.log(n)/Math.log(1024)))
 return (n/Math.pow(1024,i)).toFixed(i===0||n/Math.pow(1024,i)>=100?0:1)+' '+['B','KB','MB','GB'][i]
}
export function date(t:number,full=false){
 if(!t)return '尚未连接'
 const d=new Date(t),today=new Date()
 const p=(n:number)=>String(n).padStart(2,'0')
 const time=p(d.getHours())+':'+p(d.getMinutes())
 return !full&&today.toDateString()===d.toDateString()?'今天 '+time:
   (full||today.getFullYear()!==d.getFullYear()?d.getFullYear()+'年':'')+(d.getMonth()+1)+'月'+d.getDate()+'日'+(full?' '+time:'')
}
export function storage(d:Item){return d.storage==='ref'?'本地引用':d.storage==='missing'?'缺少副本':d.kind==='link'?'仅存链接':'已离线'}
export const lan=computed(()=>state.pulse.lan||{})
export const connected=computed(()=>lan.value.paired&&['ok','working','connecting'].includes(lan.value.state))
export const lanText=computed(()=>{
 const l=lan.value
 return !l.paired?(l.code?'等待配对':l.state==='connecting'?'正在配对':'本机使用'):
   l.state==='working'?'正在同步':l.state==='waiting'?'等待对端':l.state==='error'?'离线可用':l.state==='offline'?'离线可用':
   l.state==='connecting'&&!l.last?'正在连接':'已连接'
})
export function show(p:Panel){state.panels.push(p)}
export function panel(kind:string,options:Partial<Panel>={}){show({kind,...options})}
export function close(){state.panels.pop()}
export function reset(){state.panels.splice(0);state.confirm=null}
export function detail(id:string){show({kind:'doc',id})}
export function select(id:string){
 const ix=state.selection.indexOf(id)
 if(ix<0)state.selection.push(id);else state.selection.splice(ix,1)
}
export function cancel(){state.selection=[];state.picking=false}
export function go(page:string,id=''){
 reset();cancel();state.page=page;state.group=id;state.limit=100;state.filter='all'
 if(page!=='search')state.q=''
 nextTick(()=>{document.querySelector('.scroll')?.scrollTo(0,0);if(page==='search')document.querySelector<HTMLInputElement>('.main-search')?.focus()})
}
export function back(){
 if(state.confirm)state.confirm=null
 else if(top.value)close()
 else if(state.selection.length||state.picking)cancel()
 else if(state.page==='group')go(current.value?.kind==='p'?'packs':'shelves')
 else if(state.page!=='inbox')go('inbox')
 else return false
 return true
}
browser.shelfBack=back
let toastTimer:number
export function toast(s:string,bad=false){
 state.toast=s;state.bad=bad;clearTimeout(toastTimer)
 toastTimer=window.setTimeout(()=>state.toast='',bad?6500:3600)
}
export function warn(x:any){toast(x?.message||String(x),true)}
export function ask(title:string,text:string,action:string,run:Function,danger=false){
 state.confirm={title,text,action,run,danger}
}
export async function confirm(){
 const c=state.confirm;state.confirm=null
 try{await c.run()}catch(x){warn(x)}
}
let next=0
let previousMessage=0
export async function reload(){
 const ticket=++next
 const data=await call('snapshot')
 if(ticket!==next)return
 Object.assign(state,data,{ready:true,error:''})
 state.selection=state.selection.filter(id=>docs.value.has(id))
}
let polling=false
export async function pulse(){
 if(polling||document.visibilityState==='hidden')return
 polling=true
 try{
  const p=await call('status')
  state.pulse=p
  if(p.serial!==state.serial||!state.ready)await reload()
  if(p.messageId>previousMessage){previousMessage=p.messageId;toast(p.notice,/失败|缺少|失效|无法|未收到/.test(p.notice))}
 }catch(e:any){state.error=e?.message||'无法访问本机资料库'}
 finally{polling=false}
}
export async function action(op:string,args:any={},success=''){
 try{
  const result=await call(op,args)
  if(success&&result!==false)toast(success)
  await pulse()
  return result
 }catch(e){warn(e);return false}
}
export async function patch(ids:string[],fields:Record<string,string>,message='',local:any={}){
 if(!ids.length)return false
 const ok=await action('patch',{ids,fields,...local},message)
 if(ok)await reload()
 return ok
}
export async function targetScope(ids:string[],on:boolean){
 if(await action('scope',{ids,share:on},on?'已加入同步范围':'已暂停这些资料的同步')){
    await reload();if(lan.value.paired)await action('sync')
    return true
 }
 return false
}
export function includeMissing(g:Item){
 const rest=members(g.id).filter(i=>i.share!==1)
 ask('补齐这个集合的同步范围？','将为另外 '+rest.length+' 份资料保存副本并加入同步，包含单独暂停的资料。合计 '+size(rest.reduce((n,i)=>n+i.size,0))+'。','确认同步',()=>targetScope(rest.map(i=>i.id),true))
}
export async function syncGroup(g:Item){
 const items=members(g.id),on=!g.auto
 ask(on?'同步整个'+groupLabel(g.kind)+'？':'暂停整个集合的同步？',
 on?'将收藏可用的本地引用，并同步当前 '+items.length+' 份资料和集合信息。'+(g.kind==='b'?'关联的资料包需单独选择。':g.kind==='p'?'包含关联书架的名称、简介和清单，其他文件仍由你选择。':'')+'以后加入的本机副本也会同步，单独暂停的资料除外。':
 '这会停止此集合和现有成员在本机的双向同步，即使它们也在别处使用。已保存的副本继续保留。',on?'加入同步':'暂停同步',
 ()=>targetScope([g.id,...items.map(i=>i.id)],on))
}
export function removeDocs(ids:string[],global=false){
 if(global)ask('移到回收站？','已开启同步的资料会在配对端一起移到回收站。两端都能恢复，来源原件不受影响。','移到回收站',async()=>{
    if(await patch(ids,{trash:'1'},'已移到回收站')){reset();cancel()}
 },true)
 else ask('仅在本机移除？','保留离线副本和同步记录，可在「设置 → 本机移除」找回。另一端的书架不变。','本机移除',async()=>{
    if(await patch(ids,{},'已从本机书架移除',{hidden:true})){reset();cancel()}
 })
}
export function tags(s:string){return [...new Set(s.split(/[，,、\s#]+/).map(t=>t.trim()).filter(Boolean))]}
export function remember(){
 const s=state.q.trim();if(!s)return
 state.history=[s,...state.history.filter(q=>q!==s)].slice(0,8);localStorage.setItem('queries',JSON.stringify(state.history))
}
let timer=0,ticket=0
watch(()=>[state.q,state.serial],()=>{
 const n=++ticket,q=state.q.trim();clearTimeout(timer)
 if(!q){state.hits={};state.searching=false;return}
 state.searching=true
 timer=window.setTimeout(async()=>{
    try{const found=await call('search',{q});if(n===ticket)state.hits=found}
    catch(e){warn(e)}finally{if(n===ticket)state.searching=false}
 },160)
})
watch(()=>[state.q,state.filter,state.order],()=>state.limit=100)
watch(()=>state.grid,grid=>localStorage.setItem('layout',grid?'grid':'list'))
export function suggestion(d:Item,body=''):Item|undefined {
 const hits=recommend(liveGroups.value,d,body)
 return hits.length===1?hits[0].book:undefined
}
export function versionStem(d:Item){
 return d.name.replace(/\.[a-z0-9]{1,8}$/i,'').replace(/(\s|[-_（(【\[])*(第?\d+版|v\d+(\.\d+)?|修订[版稿]?|修改[版稿]?|最后版|定稿|终稿|最终[版稿]?|提交[版稿]?|副本|copy|[（(]\d+[）)])([）)】\]]|\s)*$/i,'').trim().toLowerCase()
}
export const sameTitles=computed(()=>{
 const names=new Map<string,number>()
 for(const d of main.value){
   const key=d.name.normalize('NFKC').toLowerCase()
   names.set(key,(names.get(key)||0)+1)
 }
 return names
})
export function marked(raw:string,q:string,limit=350):string[]{
 if(!raw||!q.trim())return [raw]
 const words=[...new Set(q.trim().slice(0,140).split(/\s+/).filter(Boolean))].sort((a,b)=>b.length-a.length)
 if(!words.length)return [raw]
 const pattern=words.map(w=>w.replace(/[.*+?^$()|[\]\\]/g,'\\$&')).join('|')
 const re=new RegExp(pattern,'ig'),segments:string[]=[]
 let match:RegExpExecArray|null,at=0
 while(limit-->0&&(match=re.exec(raw))!==null){
    segments.push(raw.slice(at,match.index),match[0]);at=re.lastIndex
 }
 segments.push(raw.slice(at))
 return segments
}
export function related(d:Item){
 return main.value.filter(o=>o.id!==d.id).map(o=>({item:o,score:
     (versionStem(o)===versionStem(d)&&o.kind===d.kind?25:0)+
     (d.groups.some(g=>o.groups.includes(g))?10:0)+
     (d.tags.some(g=>o.tags.includes(g))?5:0)+
     (d.name.slice(0,3)===o.name.slice(0,3)?3:0)}))
    .filter(x=>x.score>0).sort((a,b)=>b.score-a.score).slice(0,8)
}
