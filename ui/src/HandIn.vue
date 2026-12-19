<script setup lang="ts">
import {ref,computed,watch,nextTick} from 'vue'
import {AlertTriangle,ArrowUpRight,CalendarPlus,Check,CheckCheck,ChevronRight,Copy,Download,FileCheck2,FolderInput,HardDrive,Share2,ShieldCheck} from 'lucide-vue-next'
import {mobile,members,shelves,docs,conflicts,action,call,detail,size,date,storage,close,panel,warn,toast} from './model'
import {draft,deadline,clock,statusOf,logSubmission,saveCalendar} from './course'
import FileIcon from './FileIcon.vue'
import Postmark from './Postmark.vue'
import Checklist from './Checklist.vue'
import {listTask} from './study'
import {Archive} from 'lucide-vue-next'
const {p}=defineProps<{p:any}>()
const g=computed(()=>shelves.value.get(p.id))
const d=computed(()=>draft(g.value))
const original=ref(g.value?.current||'')
const changed=computed(()=>(g.value?.current||'')!==original.value)
const submitted=computed(()=>g.value?.handed?.split('@')||[])
const previous=computed(()=>docs.value.get(submitted.value[0]))
const now=clock(),rename=ref(''),busy=ref(false)
const suffix=computed(()=>d.value?.ext&&/^[a-z\d]{1,12}$/i.test(d.value.ext)&&!/(exe|msi|msp|com|dll|bat|cmd|ps1|vbs|jse?|lnk|url|scr|reg|jar|apk)$/i.test(d.value.ext)?'.'+d.value.ext:'')
const status=computed(()=>g.value?statusOf(g.value):'plain')
const freshMark=ref(false)
const record=ref<HTMLElement>()
watch(status,(value,old)=>{
 freshMark.value=value==='done'&&old!=='done'
 if(freshMark.value)nextTick(()=>record.value?.scrollIntoView({block:'nearest',behavior:document.documentElement.classList.contains('quiet-motion')?'auto':'smooth'}))
})
const stampDate=computed(()=>{
 const dt=new Date(Number(submitted.value[1]))
 return [dt.getMonth()+1,dt.getDate()].map(i=>String(i).padStart(2,'0')).join('.')
})
const issue=computed(()=>{
 const f=d.value
 if(!g.value||g.value.trash||g.value.hidden)return '请先恢复该资料包'
 if(conflicts(g.value))return '资料包有尚未核对的修改'
 if(!f)return g.value.current?'这份提交稿暂时不在本机，请核对同步范围或回收站':'请先选一份提交稿'
 if(changed.value)return '核对期间换了稿件，请查看新文件后再确认'
 if(conflicts(f))return '提交稿有尚未核对的修改'
 if(f.kind==='link')return '链接保存的是网址，请先收下文件再选稿'
 if(f.storage==='ref')return '先把这份引用保存到本机'
 if(f.storage!=='copy')return '这份文件缺少副本，请从备份恢复或同步补齐'
 return ''
})
watch(()=>d.value?.id,()=>{rename.value=''})
async function output(share:boolean){
 const job=g.value,f=d.value
 if(busy.value||issue.value||!f||!job)return
 const req={id:f.id,itemRev:f.rev,task:job.id,base:job.rev,stem:suffix.value?rename.value.trim():''}
 busy.value=true
 try{
  const name=await call('outName',req)
  if(share)await call('share',req)
  else await call('save',{...req,name})
 }catch(e){warn(e)}finally{busy.value=false}
}
</script>
<template>
 <div v-if="!g||g.trash" class="panel-body">这份资料包已移走，请重新打开。</div>
 <div v-else-if="listTask(g)" class="panel-body handin"><Checklist :job="g" review/></div>
 <div v-else class="panel-body handin">
  <div class="review-title">
    <span class="tk-label"><FileCheck2 :size="16"/>本次作业</span>
    <h3>{{g.name}}</h3>
    <div class="review-date">
      <span>{{g.due?deadline(g.due,now,true)+' 截止':'未设置截止时间'}}</span>
      <button class="text-btn" @click="panel('edit',{id:g.id})">修改</button>
    </div>
    <button v-if="g.due&&!g.conflicts?.due" class="text-btn" @click="saveCalendar(g)"><CalendarPlus/>导出日历提醒</button>
  </div>
  <Checklist :job="g" review/>
  <div class="section-title">选中的提交稿<button class="text-btn" @click="panel('versions',{id:g.id})">{{d?'换一份':'选择提交稿'}} <ChevronRight/></button></div>
  <button v-if="d" class="proof-sheet" @click="detail(d.id)">
    <FileIcon :doc="d"/>
    <span><b>{{d.name}}</b><small>{{size(d.size)}} · {{storage(d)}} · 指纹 {{d.id.slice(0,8)}}</small></span>
    <ArrowUpRight/>
  </button>
  <button class="text-btn zip-link" v-if="members(p.id).length>1&&!conflicts(g)" @click="panel('bundle',{id:g.id})"><Archive/>多份文件合成提交 ZIP</button>
  <div v-if="issue" class="review-warning">
    <p><AlertTriangle/> {{issue}}</p>
    <button class="btn" v-if="conflicts(g)||conflicts(d)" @click="panel('conflict',{id:conflicts(g)?g.id:d.id})">核对修改</button>
    <button class="btn" v-else-if="changed&&d" @click="original=g.current">核对这份新稿</button>
    <button class="btn" v-else-if="d?.storage==='ref'" @click="action('keep',{ids:[d.id]},'已保存离线副本')"><HardDrive/>收藏副本</button>
    <button class="btn" v-else-if="!d" @click="panel('pickDocs',{id:g.id})"><FolderInput/>添加资料</button>
  </div>
  <template v-else>
   <label class="name-line" v-if="suffix">这次发出的文件名 <small>可选，留空用原名</small>
    <span><input type="text" v-model="rename" placeholder="例如 学号-姓名-作业05" maxlength="66" autocomplete="off" spellcheck="false"><b>{{suffix}}</b></span>
   </label>
   <div class="hand-buttons">
     <button class="btn primary grow" :disabled="busy" @click="output(mobile)"><component :is="mobile?Share2:Download"/>{{busy?'正在准备…':mobile?'只分享这份稿件':'只导出这份稿件'}}</button>
     <button v-if="mobile" class="btn" :disabled="busy" @click="output(false)"><Download/>另存</button>
   </div>
   <p class="hand-explain"><ShieldCheck/>单份原件，不附整包、备注或来源。改名只对这次副本生效。</p>
  </template>
  <div class="submission-record" ref="record" aria-live="polite" :class="{done:status==='done'}">
    <Postmark v-if="status==='done'" :when="stampDate" :fresh="freshMark"/>
    <div v-if="status==='done'"><b><CheckCheck/>已标记交稿</b><p>{{date(Number(submitted[1]),true)}} · {{submitted[0].slice(0,8)}}</p></div>
    <div v-else-if="status==='changed'"><b>选稿有变，请再次核对</b><p>上次标记的稿件为 {{previous?.name||'另一份文件'}} · {{submitted[0].slice(0,8)}}</p></div>
    <div v-else><b>交完记得回来勾选</b><p>记录会绑定到这份文件，分享不会自动标记。</p></div>
    <button v-if="!issue||(!changed&&status==='done')" class="btn" @click="logSubmission(g)"><Check v-if="status!=='done'"/>{{status==='done'?'改回待交':'标记已交'}}</button>
  </div>
 </div>
</template>
