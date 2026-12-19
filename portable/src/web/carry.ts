import {binary} from './embedded'
import {check,digest,MiB} from './history'

// A last-resort way to transfer a small backup when a file viewer denies
// downloads or the OS file picker. The exact same validated ZIP is used.
export const maxCopy=MiB
export async function encodeBackup(f:Blob){
 check(f.size>0&&f.size<=maxCopy,'只支持 1 MB 以内的备份')
 const v=new Uint8Array(await f.arrayBuffer()),blocks:string[]=[]
 for(let i=0;i<v.length;i+=12288)blocks.push(btoa(String.fromCharCode(...v.subarray(i,i+12288))))
 return 'TermKite-v1.'+digest(v)+'.'+blocks.join('')
}
export function decodeBackup(s:string){
 check(s.length<1500000,'备份文字过长，请直接导入 ZIP')
 const [prefix,hash,code,extra]=s.replace(/\s+/g,'').split('.')
 check(prefix==='TermKite-v1'&&/^[0-9a-f]{64}$/.test(hash)&&/^[A-Za-z0-9+/]+=*$/.test(code)&&extra===undefined,'请粘贴完整的 TermKite 备份文字')
 let v:Uint8Array
 try{v=binary(code)}catch{throw Error('备份文字格式有误，请重新复制')}
 check(v.length<=maxCopy&&digest(v)===hash,'备份文字校验失败，请重新完整复制')
 return new Blob([v as BlobPart],{type:'application/zip'})
}
