// CPU-only WebAssembly worker. Port of the project's local RapidOCR pipeline.
// Never keep a decoded photo or a model session in the main Vue thread.
import * as ort from 'onnxruntime-web/wasm'
type Raster={w:number,h:number,pixels:Uint8ClampedArray}
type Region={x:number,y:number,r:number,b:number}
let detector:ort.InferenceSession,reader:ort.InferenceSession,alphabet:string[]
const grid=(x:number)=>Math.max(32,Math.round(x/32)*32)
async function load(base:{wasm:Uint8Array,det:Uint8Array,rec:Uint8Array}){
 if(reader&&detector&&alphabet)return
 ort.env.wasm.numThreads=1;ort.env.wasm.proxy=false
 // Avoid both network fetches and relative imports from a blob: URL.
 ort.env.wasm.wasmBinary=base.wasm
 ort.env.wasm.wasmPaths={wasm:'blob:termkite/embedded'}
 const opts:ort.InferenceSession.SessionOptions={executionProviders:['wasm'],enableCpuMemArena:false,enableMemPattern:false}
 const rec=base.rec
 // The pinned rec.onnx has a final protobuf metadata string "character".
 // Decode its length from the model, keeping the alphabet and weights together.
 const magic=new TextEncoder().encode('\n\tcharacter\u0012')
 let i=rec.length-1
 while(i>0&&!(rec[i]===10&&magic.every((v,k)=>rec[i+k]===v)))i--
 if(!i)throw Error('字典缺失')
 i+=magic.length
 let n=0,shift=0
 for(;shift<=28;shift+=7){const v=rec[i++];n+=(v&127)*2**shift;if((v&128)===0)break}
 if(i+n>rec.length||n<6000)throw Error('字典异常')
 alphabet=new TextDecoder().decode(rec.subarray(i,i+n)).split('\n')
 detector=await ort.InferenceSession.create(base.det,opts)
 reader=await ort.InferenceSession.create(rec,opts)
}
function tensor(image:Raster,w:number,h:number,crop?:number[]){
 const plane=w*h,values=new Float32Array(plane*3),p=image.pixels
 const [l,t,r,b,real]=crop||[0,0,image.w,image.h,w]
 for(let y=0;y<h;y++){
  const fy=Math.min(image.h-1,Math.max(0,t+(y+.5)*(b-t)/h-.5)),iy=Math.floor(fy),dy=fy-iy
  const line=iy+1<image.h?image.w*4:0
  for(let x=0;x<real;x++){
   const fx=Math.min(image.w-1,Math.max(0,l+(x+.5)*(r-l)/real-.5)),ix=Math.floor(fx),dx=fx-ix
   const a=4*(iy*image.w+ix),next=ix+1<image.w?4:0
   for(let c=0;c<3;c++){
    const j=a+2-c
    const v=(p[j]*(1-dx)+p[j+next]*dx)*(1-dy)+(p[j+line]*(1-dx)+p[j+line+next]*dx)*dy
    values[y*w+x+c*plane]=crop?v/127.5-1:(v/255-(c===0?.485:c===1?.456:.406))/(c===0?.229:c===1?.224:.225)
   }
  }
 }
 return new ort.Tensor('float32',values,[1,3,h,w])
}
async function infer(session:ort.InferenceSession,input:ort.Tensor){
 try{
  const outputs=await session.run({[session.inputNames[0]]:input})
  return outputs[session.outputNames[0]]
 }finally{input.dispose()}
}
async function boxes(p:Raster,w:number,h:number){
 const a=await infer(detector,tensor(p,w,h)),N=w*h,score=a.data as Float32Array
 const mask=new Uint8Array(N),queue=new Int32Array(N),regions:Region[]=[]
 for(let i=0;i<N;i++)if(score[i]>.31)mask[i]=1
 a.dispose()
 for(let k=0;k<N&&regions.length<100;k++)if(mask[k]){
  let end=1,head=0;queue[0]=k;mask[k]=0
  const v={x:w,r:0,y:h,b:0}
  while(head<end){
   const pos=queue[head++],x=pos%w,y=Math.floor(pos/w)
   v.x=Math.min(x,v.x);v.y=Math.min(y,v.y);v.r=Math.max(x,v.r);v.b=Math.max(y,v.b)
   for(let u=Math.max(y-1,0);u<=Math.min(y+1,h-1);u++)
    for(let t=Math.max(x-2,0);t<=Math.min(x+2,w-1);t++){
     const at=u*w+t
     if(mask[at]){queue[end++]=at;mask[at]=0}
    }
  }
  const wide=v.r-v.x+1,high=v.b-v.y+1
  if(end>=20&&high>=3&&wide>=4&&wide>=high*.55)regions.push(v)
 }
 return regions.sort((a,b)=>a.y-b.y||a.x-b.x)
}
async function read(p:Raster,l:number,t:number,r:number,b:number){
 l=Math.max(l,0);t=Math.max(t,0);r=Math.min(p.w,r);b=Math.min(p.h,b)
 const real=Math.min(1536,Math.max(8,Math.round((r-l)*48/(b-t))))
 const a=await infer(reader,tensor(p,Math.max(128,grid(real+16)),48,[l,t,r,b,real]))
 const values=a.data as Float32Array,classes=a.dims[2];let text='',n=0,score=0,previous=-1
 for(let i=0;i<a.dims[1];i++){
  let top=-1,id=0
  for(let j=0;j<classes;j++){const v=values[i*classes+j];if(v>top){top=v;id=j}}
  if(id>0&&id!==previous){text+=alphabet[id-1]||' ';score+=top;n++}
  previous=id
 }
 a.dispose()
 return n&&score/n>.48?text.trim():''
}
async function recognize(p:Raster){
 const scale=Math.min(2,1120/Math.max(p.w,p.h)),w=grid(p.w*scale),h=grid(p.h*scale)
 const regions=await boxes(p,w,h),lines:string[]=[]
 for(const v of regions){
  const height=v.b-v.y+1,pad=Math.max(2,.38*height),margin=Math.max(3,.72*height)
  const line=await read(p,(v.x-margin)*p.w/w,(v.y-pad)*p.h/h,(v.r+1+margin)*p.w/w,(v.b+1+pad)*p.h/h)
  if(line)lines.push(line)
 }
 if(!regions.length&&p.w>p.h*1.6)lines.push(await read(p,0,0,p.w,p.h))
 return lines.join('\n').trim()
}
self.onmessage=async event=>{
 try{await load(event.data.base);self.postMessage({text:await recognize(event.data.image)})}
 catch(e){self.postMessage({error:(e as Error)?.message?.slice(0,180)||'识别组件不可用'})}
}
