<script setup lang="ts">
import {nextTick,ref,watch,onUnmounted} from 'vue'
import {Download,Share,FileCheck2,X,Check} from 'lucide-vue-next'
import {output,shareAvailable} from './web/engine'
import {size} from './model'
const dialog=ref<HTMLDialogElement>()
import {encodeBackup,maxCopy} from './web/carry'
const backupString=ref(''),area=ref<HTMLTextAreaElement>(),copyMessage=ref('')
async function showBackup(f:File){
 try{
  busy.value=true;backupString.value=await encodeBackup(f)
  await nextTick();area.value?.select()
 }catch(e:any){error.value=e.message}
 finally{busy.value=false}
}
async function copyBackup(){
 area.value?.focus();area.value?.select()
 try{await navigator.clipboard.writeText(backupString.value);copyMessage.value='已复制，请在私密位置保存。'}
 catch{copyMessage.value='请在文字框中长按全选并复制。'}
}
const error=ref(''),done=ref(false),busy=ref(false)
let urls:string[]=[]
function release(){
 const list=urls;urls=[]
 setTimeout(()=>list.forEach(v=>URL.revokeObjectURL(v)),30000)
}
function close(){backupString.value='';copyMessage.value='';dialog.value?.close();output.value=undefined;release()}
watch(output,async v=>{
 if(!v)return
 error.value='';done.value=false
 await nextTick()
 if(dialog.value&&!dialog.value.open)dialog.value.showModal()
})
onUnmounted(release)
async function take(share:boolean,index=0){
 const d=output.value
 if(!d||busy.value)return
 error.value='';busy.value=true
 try{
  if(d.guard)await d.guard()
  if(share){
   await navigator.share(d.text?{text:d.text}:{files:d.files})
   close()
  }else if(d.text){
   await navigator.clipboard.writeText(d.text);done.value=true
  }else{
   const file=d.files[index]
   const href=URL.createObjectURL(file)
   urls.push(href)
   const el=document.createElement('a')
   el.href=href;el.download=file.name;el.rel='noopener';el.style.display='none'
   document.body.appendChild(el);el.click();el.remove();done.value=true
  }
 }catch(e:any){
  if(e?.name!=='AbortError')error.value=e.name==='NotAllowedError'?'系统未允许分享，请另存到「文件」。':e.message||'操作未完成，请重试'
 }finally{busy.value=false}
}
</script>
<template>
 <dialog class="web-output" ref="dialog" @cancel.prevent="close" aria-labelledby="web-output-title">
  <template v-if="output">
   <div class="delivery-title"><FileCheck2/><strong id="web-output-title">已准备好{{output.text?'文字':output.files.length+' 份副本'}}</strong>
    <button class="icon" @click="close" aria-label="关闭导出"><X/></button>
   </div>
   <p class="help">{{output.message}}</p>
   <div class="delivery-files">
    <p class="copy-content" v-if="output.text">{{output.text}}</p>
    <div class="delivery-row" v-for="(f,i) in output.files" :key="i">
      <span class="break">{{f.name}} <small>{{size(f.size)}}</small></span>
      <button class="icon" :disabled="busy" v-if="output.files.length>1" :aria-label="'下载 '+f.name" @click="take(false,i)"><Download/></button>
    </div>
   </div>
   <template v-if="output.files.length===1&&output.files[0].name.endsWith('.shelf.zip')">
    <p class="help">备份未加密，请确认文件已存到私密位置。{{output.files[0].size<=maxCopy?'若下载无反应，可用下方的备份文字。':'若无法下载，请先尝试系统分享。'}}</p>
    <button class="text-btn" v-if="!backupString&&output.files[0].size<=maxCopy" :disabled="busy" @click="showBackup(output.files[0])">生成备份文字</button>
    <div class="backup-input" v-if="backupString">
     <textarea readonly :value="backupString" ref="area" aria-label="完整备份文字" spellcheck="false" @focus="area?.select()"/>
     <button class="text-btn" @click="copyBackup">复制全部文字</button>
     <p role="status" class="help">{{copyMessage}}可从「传资料 → 从备份文字恢复」导入。</p>
    </div>
   </template>
   <p v-if="error" class="help warning" role="alert">{{error}}</p>
   <p v-if="done" class="help" role="status">{{output.text?'已复制':'请在浏览器下载列表或「文件」中确认保存。'}}</p>
   <div class="delivery-actions">
    <button v-if="shareAvailable" class="btn primary" :disabled="busy" @click="take(true)"><Share/>系统分享</button>
    <button v-if="output.files.length<=1" :class="['btn',{primary:!shareAvailable}]" :disabled="busy" @click="take(false)"><Download/>{{output.text?'复制原文':'下载副本'}}</button>
    <button v-if="done||output.files.length>1" class="btn" @click="close"><Check/>完成</button>
   </div>
  </template>
 </dialog>
</template>
