<script setup lang="ts">
import {ref,computed,onMounted,onUnmounted,watch} from 'vue'
import {Check,Star,CloudOff,Link2,Smartphone,AlertCircle,MoreHorizontal,CheckCheck,ArrowRightLeft} from 'lucide-vue-next'
import {type Item,state,select,detail,groupsOf,patch,date,size,storage,call,conflicts,current,remember,panel,suggestion,docLabels,marked,sameTitles} from './model'
import FileIcon from './FileIcon.vue'
const p=defineProps<{d:Item,grid:boolean}>()
const selected=computed(()=>state.selection.includes(p.d.id))
const hit=computed(()=>state.page==='search'?state.hits[p.d.id]:null)
const parts=computed(()=>marked(hit.value?.text||'',state.q))
const duplicateName=computed(()=>(sameTitles.value.get(p.d.name.normalize('NFKC').toLowerCase())||0)>1)
const suggested=computed(()=>!p.d.groups.length?suggestion(p.d):null)
const adopted=computed(()=>current.value?current.value.current===p.d.id:groupsOf(p.d).some(g=>g.current===p.d.id))
const title=computed(()=>p.d.name.length>41?p.d.name.slice(0,-14):p.d.name)
const host=ref<HTMLElement>(),cover=ref('')
let observer:IntersectionObserver
function open(){
 if(state.picking||state.selection.length){select(p.d.id);return}
 if(state.page==='search')remember()
 detail(p.d.id)
}
let press=0,held=false
function start(e:PointerEvent){
 held=false
 if(e.pointerType==='mouse')return
 press=window.setTimeout(()=>{held=true;state.picking=true;select(p.d.id)},530)
}
function click(e:MouseEvent){
 if(held){held=false;return}
 if(e.ctrlKey||e.shiftKey||e.metaKey)select(p.d.id)
 else open()
}
function stop(){clearTimeout(press)}
function observe(){
 observer?.disconnect()
 if(!host.value||!['image','pdf'].includes(p.d.kind)||cover.value||!p.grid&&p.d.kind!=='image')return
 observer=new IntersectionObserver(entries=>{
  if(entries.some(e=>e.isIntersecting)){
    observer.disconnect()
    call('preview',{id:p.d.id,bound:p.grid?410:144}).then(r=>cover.value=r.src).catch(()=>{})
  }
 })
 observer.observe(host.value)
}
watch(()=>p.grid,observe)
onMounted(observe)
onUnmounted(()=>{observer?.disconnect();stop()})
</script>
<template>
<article ref="host" tabindex="0" :class="['row',{selected,hasHit:hit}]" @click="click" @keydown.enter.self="open" @pointerdown="start" @pointermove="stop" @pointerup="stop" @pointercancel="stop" @contextmenu.prevent @dragstart.prevent>
 <button :class="['check',{chosen:selected,show:state.picking||state.selection.length}]" :aria-label="selected?'取消选择':'选择资料'" @click.stop="select(d.id)" @pointerdown.stop><Check v-if="selected" :size="14"/></button>
 <div :class="['thumb',{photo:cover&&(grid||d.kind==='image')}]"><img v-if="cover&&(grid||d.kind==='image')" :src="cover" alt=""><FileIcon v-else :doc="d"/></div>
 <div class="row-main">
   <div class="row-name">
    <span class="filename" :title="d.name"><b>{{title}}</b><b v-if="title!==d.name">{{d.name.slice(-14)}}</b></span>
    <Star v-if="d.favorite" class="star" :size="14" fill="currentColor"/>
   </div>
   <p v-if="hit" class="snippet"><b>{{hit.by}}</b> <template v-for="(part,i) in parts"><mark v-if="i%2">{{part}}</mark><template v-else>{{part}}</template></template></p>
   <div class="row-sub">
    <strong v-if="adopted" class="chosen-text"><CheckCheck :size="13"/>当前采用</strong>
    <strong v-if="conflicts(d)" class="warning">有冲突</strong>
    <strong v-else-if="duplicateName" class="variant">同名 · {{d.id.slice(0,6)}}</strong>
    <span v-if="d.status==='wait'">正在索引</span>
    <span v-else-if="d.status==='more'">可继续识别</span>
    <span v-else-if="d.status==='error'" class="warning">待读取</span>
    <span v-if="!current&&groupsOf(d).length">{{groupsOf(d).map(g=>g.name).join(' / ')}}</span>
    <span v-else-if="!current||(!adopted&&!d.tags.length)">{{d.sources[0]?.split(' · ')[0]||docLabels(d.kind)}}</span>
    <span v-for="t in d.tags.slice(0,2)" :key="t">#{{t}}</span>
    <span class="narrow">{{date(d.time)}}</span>
   </div>
 </div>
 <button v-if="suggested&&!grid" class="suggest" @click.stop="patch([d.id],{[suggested.id]:'1'},'已归入 '+suggested.name)">＋ {{suggested.name}}</button>
 <span class="row-stat" :title="d.share===1?'已加入同步范围':d.share<0?'已暂停同步':'仅本机保存'"><ArrowRightLeft v-if="d.share===1" :size="13"/><Link2 v-else-if="d.storage==='ref'||d.kind==='link'" :size="13"/><AlertCircle v-else-if="d.storage==='missing'" :size="13"/>{{storage(d)}}</span>
 <span class="row-size">{{size(d.size)}}</span><span class="row-time">{{date(d.time)}}</span>
 <button class="icon quiet row-actions" aria-label="更多操作" @click.stop="panel('more',{ids:[d.id]})" @pointerdown.stop><MoreHorizontal :size="19"/></button>
</article>
</template>
