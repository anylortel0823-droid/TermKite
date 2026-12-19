// Validate the central directory and impose limits before inflating any entry.
// No uploaded paths ever become paths on the host.
import {Inflate} from 'fflate'
import {check,bytes,decode,MAX_FILE,MAX_ARCHIVE,MAX_META,HASH,MiB} from './history'
const table=Uint32Array.from({length:256},(_,k)=>{
 for(let i=0;i<8;i++)k=(k>>>1)^((k&1)?0xedb88320:0)
 return k>>>0
})
const crc=(data:Uint8Array)=>{
 let n=0xffffffff
 for(const byte of data)n=table[(n^byte)&255]^(n>>>8)
 return (~n)>>>0
}
export type Part={size:number,method:number,packed:number,crc:number,at:number}
const safeName=(name:string)=>name&&name.length<1024&&!/^[\\/]|[\\\x00-\x1f]|^[a-z]:/i.test(name)&&!name.split('/').some(v=>v==='..'||v==='.')
const invalid='无法读取压缩包。请选完整的 ZIP，勿分卷或加密'
export class Reader{
 parts=new Map<string,Part>()
 private total=0
 constructor(private data:Uint8Array,backup=false){
  check(data.length>=22&&data.length<=MAX_ARCHIVE+16*MiB,invalid)
  const view=new DataView(data.buffer,data.byteOffset,data.length)
  const u16=(p:number)=>view.getUint16(p,true),u32=(p:number)=>view.getUint32(p,true)
  let end=data.length-22
  while(end>=Math.max(0,data.length-65557)&&(u32(end)!==0x06054b50||end+22+u16(end+20)!==data.length))end--
  check(end>=0&&u32(end)===0x06054b50&&u16(end+4)===0&&u16(end+6)===0,invalid)
  const count=u16(end+10),offset=u32(end+16)
  check(count===u16(end+8)&&count<=20000&&offset+u32(end+12)===end,invalid)
  let p=offset
  const spans:number[][]=[]
  for(let i=0;i<count;i++){
   check(p+46<=end&&u32(p)===0x02014b50,invalid)
   const mode=u16(p+8),method=u16(p+10),hash=u32(p+16),packed=u32(p+20),size=u32(p+24)
   const names=u16(p+28),loc=u32(p+42),next=p+46+names+u16(p+30)+u16(p+32)
   check(!(mode&1)&&(method===0||method===8)&&loc+30<=offset&&next<=end,invalid)
   const name=decode(data.subarray(p+46,p+46+names))
   check(safeName(name)&&!this.parts.has(name),'压缩包内存在无效或重复路径')
   if(backup)check(name==='shelf-v1.json'||name==='manifest.sha256'||name.startsWith('objects/')&&HASH.test(name.slice(8)),'所选文件并非 TermKite 备份')
   check(u32(loc)===0x04034b50&&u16(loc+8)===method&&u16(loc+6)===mode&&u16(loc+26)===names,invalid)
   const at=loc+30+names+u16(loc+28)
   check(at+packed<=offset&&decode(data.subarray(loc+30,loc+30+names))===name,invalid)
   if(backup)check(size<=(name==='manifest.sha256'?64:name==='shelf-v1.json'?MAX_META:MAX_FILE),'备份中有单份文件超过网页版限制')
   this.total+=size;check(this.total<=MAX_ARCHIVE+MAX_META,'解压后资料过大，请改用分批选取文件')
   this.parts.set(name,{size,packed,method,crc:hash,at});spans.push([loc,at+packed]);p=next
  }
  check(p===end,invalid);spans.sort((a,b)=>a[0]-b[0])
  for(let i=1;i<spans.length;i++)check(spans[i-1][1]<=spans[i][0],invalid)
 }
 get(name:string,max=MAX_FILE){
  const part=this.parts.get(name);check(part,'文件不完整，缺少 '+name.slice(0,55))
  check(part.size<=max,'文件内容过大')
  const src=this.data.subarray(part.at,part.at+part.packed)
  let dst:Uint8Array
  if(part.method===0){check(src.length===part.size,invalid);dst=src.slice()}
  else{
   dst=new Uint8Array(part.size)
   let written=0
   const inflate=new Inflate(chunk=>{
    check(written+chunk.length<=part.size,'解压长度与目录不一致')
    dst.set(chunk,written);written+=chunk.length
   })
   // Small input chunks bound memory even if a hostile entry lies about size.
   for(let i=0;i<src.length;i+=4096)inflate.push(src.subarray(i,i+4096),i+4096>=src.length)
   check(written===part.size,invalid)
  }
  check(crc(dst)===part.crc,'压缩包中有损坏的内容，请重新导出')
  return dst
 }
}
function block(n:number){return new DataView(new ArrayBuffer(n))}
export class Archive{
 private content:BlobPart[]=[]
 private central:BlobPart[]=[]
 private offset=0
 private length=0
 private names=new Set<string>()
 add(name:string,data:Uint8Array){
  const nk=bytes(name)
  check(safeName(name)&&nk.length<65535&&!this.names.has(name),'请检查导出文件名')
  this.names.add(name)
  check(this.names.size<=20000&&this.offset+30+nk.length+data.length+this.length+46+nk.length+22<=MAX_ARCHIVE+MAX_META,'网页版一次最多导出 256 MB，请按课程分包')
  const h=block(30),z=block(46)
  h.setUint32(0,0x04034b50,true);h.setUint16(4,20,true);h.setUint16(6,2048,true)
  h.setUint16(12,33,true);h.setUint32(14,crc(data),true);h.setUint32(18,data.length,true)
  h.setUint32(22,data.length,true);h.setUint16(26,nk.length,true)
  z.setUint32(0,0x02014b50,true);z.setUint16(4,20,true)
  new Uint8Array(z.buffer).set(new Uint8Array(h.buffer,4,26),6)
  z.setUint32(42,this.offset,true)
  this.content.push(h.buffer,nk.buffer,new Blob([data as BlobPart]))
  this.central.push(z.buffer,nk.buffer)
  this.offset+=30+nk.length+data.length;this.length+=46+nk.length
 }
 build(){
  const e=block(22)
  e.setUint32(0,0x06054b50,true);e.setUint16(8,this.names.size,true);e.setUint16(10,this.names.size,true)
  e.setUint32(12,this.length,true);e.setUint32(16,this.offset,true)
  return new Blob([...this.content,...this.central,e.buffer],{type:'application/zip'})
 }
}
