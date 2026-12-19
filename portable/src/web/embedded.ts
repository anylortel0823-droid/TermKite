import {gunzipSync} from 'fflate'
import {check,digest} from './history'

// Look up ONLY the assets compiled into this document. No resource paths from
// a user's files are passed to the host. Decode large models only on demand.
export const lite=typeof document!=='undefined'&&document.querySelector('meta[name="termkite-edition"]')?.getAttribute('content')==='lite'
export function binary(code:string){
 const raw=atob(code),bytes=new Uint8Array(raw.length)
 for(let i=0;i<raw.length;i++)bytes[i]=raw.charCodeAt(i)
 return bytes
}
export function embedded(name:string){
 const el=document.getElementById('tk:'+name)
 check(el&&el.tagName==='SCRIPT'&&el.getAttribute('type')==='application/octet-stream','内置资源不全，请重新解压原始压缩包')
 const bytes=gunzipSync(binary(el.textContent!))
 check(digest(bytes)===el.dataset.sha,'内置资源校验失败，请重新解压原始压缩包')
 return bytes
}
const modules=new Map<string,string>()
export function moduleURL(name:string){
 if(!modules.has(name))modules.set(name,URL.createObjectURL(new Blob([embedded(name) as BlobPart],{type:'text/javascript'})))
 return modules.get(name)!
}
export class LocalPDFResources{
 async fetch({kind,filename}:{kind:string,filename:string}){
  const prefix=kind==='cMapUrl'?'cmaps':kind==='standardFontDataUrl'?'standard_fonts':''
  check(prefix&&/^[\w.-]+$/.test(filename),'未知 PDF 资源')
  return embedded(prefix+'/'+filename)
 }
}
