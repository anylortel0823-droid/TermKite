<script setup lang="ts">
import {computed} from 'vue'
import {CheckCheck,ChevronRight,Clock3,FileCheck2} from 'lucide-vue-next'
import {detail,panel,go,size,storage,type Item} from './model'
import {draft,deadline,clock,statusOf,phase,tasks} from './course'
import {listTask} from './study'
const {job}=defineProps<{job?:Item}>()
const now=clock()
const focus=computed(()=>job||tasks.value.find(x=>x.due))
const file=computed(()=>draft(focus.value))
const state=computed(()=>focus.value?statusOf(focus.value):'plain')
const late=computed(()=>state.value!=='done'&&+focus.value?.due>0&&+focus.value?.due<=now.value)
</script>
<template>
 <template v-if="focus">
  <button v-if="!job" class="next-task" :class="{late}" @click="go('group',focus.id)">
   <span><Clock3/>{{late?'已过截止时间':listTask(focus)?'近期任务':'近期作业'}}</span>
   <b class="truncate">{{focus.name}}</b>
   <time>{{deadline(focus.due,now)}}</time><ChevronRight/>
  </button>
  <section v-else-if="!listTask(focus)" class="ticket" :class="[state,{late}]">
   <div class="stub">
     <span><CheckCheck v-if="state==='done'"/><Clock3 v-else/>{{phase(focus,now)}}</span>
     <button @click="panel('edit',{id:focus.id})" :aria-label="focus.due?'编辑截止时间':'设置截止时间'">{{focus.due?deadline(focus.due,now):'＋ 截止时间'}}</button>
   </div>
   <div class="stub-body">
     <svg class="flight-path" aria-hidden="true" viewBox="0 0 298 94" fill="none">
       <path d="M0 95C74 81 117 45 136 62C148 77 85 85 125 58C159 36 177 80 241 39" stroke="#fcdf98" stroke-dasharray="3 5" stroke-width="1.3"/>
       <g class="in-flight" stroke="#fff2c4" stroke-linejoin="round">
         <path d="m208 30 68-20-36 31-32-11zm68-20-14 28-22 3 36-31zm-68 20 23 17 9-6m0 0 9 10 13-13"/>
         <path d="m209 30 31 11 36-31-68 20" fill="#f8d18a" fill-opacity=".62"/>
         <path d="m240 41 22-3-8 9-12-5" fill="#da5c33"/>
       </g>
     </svg>
     <button v-if="file" @click="detail(file.id)" class="current-draft"><small>提交稿　·　{{storage(file)}}　·　{{size(file.size)}}</small><b>{{file.name}}</b></button>
     <button v-else class="current-draft" @click="panel('versions',{id:focus.id})"><small>提交稿</small><b>{{focus.current?'本机未找到选中的稿件':'选择要交的那一份'}}</b></button>
     <button class="btn" @click="panel('handin',{id:focus.id})"><FileCheck2/>{{state==='done'?'交稿记录':'交前核对'}}</button>
   </div>
  </section>
 </template>
</template>
