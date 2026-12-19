import {blank,check,digest,State,MiB,MAX_META,bytes} from './history'
import {ref} from 'vue'
export const memoryOnly=ref(false),bookReopened=ref(false)
export const namespace='TermKite.portable.v1'
type Additions=Map<string,Uint8Array>
function request<T>(r:IDBRequest<T>){
 return new Promise<T>((resolve,reject)=>{
  r.onsuccess=()=>resolve(r.result)
  r.onerror=()=>reject(r.error||Error('本机资料暂不可读'))
 })
}
function done(tx:IDBTransaction){
 return new Promise<void>((resolve,reject)=>{
  tx.oncomplete=()=>resolve()
  tx.onabort=()=>reject(tx.error||Error('本次写入已取消'))
 })
}
const explain=(e:any)=>{
 if(e?.name==='QuotaExceededError')return Error('本机可用空间不足，未写入本次改动。请留出空间或先备份')
 if(e?.name==='InvalidStateError'||e?.name==='UnknownError'||e?.name==='SecurityError')return Error('浏览器暂时不允许存储，请保留原文件，用同一工具重新打开')
 return e
}
export class Library {
 data:State=blank()
 private db?:IDBDatabase
 private memory:Additions=new Map()
 private tail:Promise<any>=Promise.resolve()
 private started?:Promise<void>
 private active=false
 private async start(){
  try{
   const req=indexedDB.open(namespace,1)
   req.onupgradeneeded=()=>{
    const db=req.result
    db.createObjectStore('state')
    db.createObjectStore('objects')
    const meta=req.transaction!.objectStore('state')
    meta.put(this.data,'value');meta.put(0,'version')
   }
   let timer:ReturnType<typeof setTimeout>
   let abandoned=false
   const opening=request(req).then(db=>{if(abandoned)db.close();return db})
   const timeout=new Promise<never>((_,fail)=>{timer=setTimeout(()=>{abandoned=true;fail(Error('无法打开本地存储'))},6500)})
   try{this.db=await Promise.race([opening,timeout])}finally{clearTimeout(timer!)}
   this.db.onversionchange=()=>{this.db?.close();this.started=undefined}
   this.db.onclose=()=>{this.started=undefined}
   const saved=await request(this.db.transaction('state').objectStore('state').get('value'))
   check(saved&&typeof saved.revision==='number'&&Array.isArray(saved.files)&&saved.records,'书架记录不可读。请先保留备份，再重新打开')
   const readBack=await request(this.db.transaction('state').objectStore('state').get('visit'))
   bookReopened.value=readBack===saved.device
   if(!bookReopened.value){
    const tx=this.db.transaction('state','readwrite'),closed=done(tx)
    tx.objectStore('state').put(saved.device,'visit')
    await closed
   }
   this.data=saved
  }catch(e){
   // Never silently replace an already opened or unreadable library.
   if(this.db||this.data.revision>0)throw explain(e)
   memoryOnly.value=true
  }
 }
 ready(){
  if(!this.started)this.started=this.start().catch(e=>{this.started=undefined;throw e})
  return this.started
 }
 async refresh(){
  await this.ready()
  if(this.active||memoryOnly.value)return
  const expected=this.data.revision
  const n=await request(this.db!.transaction('state').objectStore('state').get('version'))
  if(n!==expected&&!this.active){
    const current=await request(this.db!.transaction('state').objectStore('state').get('value'))
    if(!this.active&&this.data.revision===expected&&current)this.data=current
  }
 }
 private async write(s:State,files:Additions){
  if(memoryOnly.value){for(const [k,v] of files)this.memory.set(k,v);return}
  const tx=this.db!.transaction(['state','objects'],'readwrite'),meta=tx.objectStore('state')
  const closed=done(tx)
  // Queue writes during a live IDB request. Safari may auto-commit between awaits.
  let failed:Error|undefined
  const got=meta.get('version')
  got.onsuccess=()=>{
   if(got.result!==s.revision-1){failed=Error('另一个页面刚修改了书架，请核对后重试');tx.abort();return}
   try{
    for(const [id,b] of files)tx.objectStore('objects').put(b,id)
    meta.put(s,'value');meta.put(s.revision,'version')
   }catch(e){failed=e as Error;tx.abort()}
  }
  try{await closed}catch(e){throw failed||explain(e)}
 }
 update<T>(fn:(s:State,files:Additions)=>T|Promise<T>,userChange=true):Promise<T>{
  const run=async()=>{
   await this.ready();this.active=true
   try{
    const s=structuredClone(this.data),added:Additions=new Map()
    const answer=await fn(s,added)
    if(userChange){
     check(bytes(JSON.stringify(s.records)).length<=MAX_META-256*1024,'这台设备的资料记录较多，请先导出并在电脑端整理')
     s.changed=Date.now()
    }
    if(memoryOnly.value){
     const amount=[...this.memory.values(),...added.values()].reduce((n,v)=>n+v.length,0)
     check(amount<=128*MiB,'本次暂存最多 128 MB，请先导出已有资料')
    }
    s.revision++
    await this.write(s,added);this.data=s
    return answer
   }catch(e){throw explain(e)}finally{this.active=false}
  }
  const task=this.tail.then(run,run)
  this.tail=task.catch(()=>{})
  return task
 }
 async read(id:string,verify=true):Promise<Uint8Array>{
  await this.ready()
  const u=memoryOnly.value?this.memory.get(id)?.slice():await request(this.db!.transaction('objects').objectStore('objects').get(id))
  check(u instanceof Uint8Array,'这份资料只有记录，需从含原件的备份补齐')
  if(verify)check(digest(u)===id,'副本校验失败，请从完好的备份恢复')
  return u
 }
}
export const library=new Library()
