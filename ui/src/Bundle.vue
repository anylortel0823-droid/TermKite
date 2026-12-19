<script setup lang="ts">
import {computed,ref} from 'vue'
import {Check,Archive,ShieldCheck} from 'lucide-vue-next'
import {type Item,call,shelves,docs,members,top,close,conflicts,reload,toast,warn,size} from './model'
import FileIcon from './FileIcon.vue'
const props=defineProps<{p:any}>()
const job=computed(()=>shelves.value.get(props.p.id))
const owner=top.value
const base=job.value?.rev
const selected=ref<Record<string,string>>({})
const title=ref((job.value?.name||'课程').replace(/[\\/:*?"<>|]/g,'_').slice(0,52)+'-提交')
const busy=ref(false),include=ref(false)
const all=computed(()=>members(props.p.id))
function usable(d:Item){return d.storage==='copy'&&d.kind!=='link'&&!conflicts(d)}
const ids=computed(()=>Object.keys(selected.value))
const stale=computed(()=>!job.value||job.value.rev!==base||conflicts(job.value)||ids.value.some(k=>{
 const d=docs.value.get(k)
 return !d||d.rev!==selected.value[k]||!d.groups.includes(props.p.id)||d.trash||d.hidden||!usable(d)
}))
const total=computed(()=>ids.value.reduce((sum,k)=>sum+(docs.value.get(k)?.size||0),0))
function choose(d:Item){
 if(selected.value[d.id])delete selected.value[d.id]
 else selected.value[d.id]=d.rev
}
async function create(){
 if(stale.value||ids.value.length<2||busy.value)return
 busy.value=true
 try{
  const hash=await call('submissionZip',{task:props.p.id,base,ids:ids.value,revisions:selected.value,stem:title.value.trim(),include:include.value})
  await reload()
  if(top.value===owner)close()
  toast('已选用 '+(docs.value.get(hash)?.name||'提交 ZIP')+'，请核对后再发送')
 }catch(e){warn(e)}finally{busy.value=false}
}
</script>
<template>
 <div class="panel-body form bundle-body">
   <p class="help"><ShieldCheck :size="16"/> 只放勾选的文件，保留文件内原有信息。不会附上书架里的来源、标签、清单或备注。同名文件自动加序号。</p>
   <div class="pick-list">
     <button v-for="d in all" :key="d.id" role="checkbox" :aria-checked="!!selected[d.id]" :disabled="busy||!usable(d)" @click="choose(d)">
      <FileIcon :doc="d"/><span>{{d.name}}<small>{{usable(d)?size(d.size)+' · '+d.id.slice(0,8):d.kind==='link'?'链接没有本机文件':conflicts(d)?'待核对':'请先收藏副本'}}</small></span>
      <i class="check" :class="{chosen:selected[d.id]}"><Check v-if="selected[d.id]"/></i>
     </button>
   </div>
   <label class="name-line">提交包文件名<span><input v-model="title" aria-label="提交包文件名" maxlength="66" :disabled="busy"><b>.zip</b></span></label>
   <button role="checkbox" class="activity-mode" :aria-checked="include" @click="include=!include" :disabled="busy">
    <i class="check" :class="{chosen:include}"><Check v-if="include"/></i>
    <span>把新 ZIP 加入同步范围<small>默认仅存本机。相同的已有 ZIP 沿用原同步选择。</small></span>
   </button>
   <p class="warning" v-if="stale">资料包或文件已变化，请返回重新打开核对。</p>
   <p class="help" v-else>已选 {{ids.length}} 份 · {{size(total)}}。合成后会设为提交稿，原件仍保留。原件更新后请重新合成。</p>
 </div>
 <footer><button class="btn primary grow" :disabled="busy||stale||ids.length<2||!title.trim()" @click="create"><Archive/>{{busy?'正在合成…':'合成并设为提交稿'}}</button></footer>
</template>
