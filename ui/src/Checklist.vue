<script setup lang="ts">
import {computed,ref} from 'vue'
import {ListChecks,Check,ChevronRight,PenLine,CalendarPlus,Clock3} from 'lucide-vue-next'
import {patch,panel,conflicts,type Item} from './model'
import {joinPlan,splitPlan,listTask} from './study'
import {clock,deadline,saveCalendar,phase} from './course'
const props=defineProps<{job:Item;review?:boolean}>()
const plan=computed(()=>splitPlan(props.job.note))
const only=computed(()=>listTask(props.job))
const count=computed(()=>plan.value.checks.filter(c=>c.done).length)
const template=computed(()=>props.job.kind==='b')
const open=ref(only.value||props.review),busy=ref(false)
const now=clock()
async function toggle(i:number){
 const g=props.job
 if(template.value||busy.value||conflicts(g))return
 const fresh=splitPlan(g.note)
 fresh.checks[i].done=!fresh.checks[i].done
 busy.value=true
 try{await patch([g.id],{note:joinPlan(fresh.body,fresh.checks,fresh.activity)},'',{base:g.rev})}
 finally{busy.value=false}
}
</script>
<template>
 <section v-if="plan.checks.length" :class="['checks',{only,complete:count===plan.checks.length}]">
  <div class="activity-title" v-if="only">
    <span><Clock3 :size="16"/>{{phase(job,now)}}</span>
    <time v-if="job.due">{{deadline(job.due,now)}} 截止</time>
    <button v-if="job.due&&!conflicts(job)" class="icon" aria-label="导出日历提醒" title="导出日历提醒" @click="saveCalendar(job)"><CalendarPlus/></button>
  </div>
  <button class="disclosure" :aria-expanded="open" @click="open=!open">
    <ListChecks/><span>{{template?'常用清单':only?'完成清单':'交前清单'}}</span>
    <i v-if="!template" class="check-progress"><i :style="{transform:'scaleX('+count/plan.checks.length+')'}"/></i>
    <small>{{template?plan.checks.length+' 项':count+' / '+plan.checks.length}}</small>
    <ChevronRight class="chevron"/>
  </button>
  <div class="check-lines" v-if="open">
   <template v-for="(v,i) in plan.checks" :key="v.label">
    <p v-if="template">{{v.label}}</p>
    <button v-else role="checkbox" :aria-checked="v.done" :disabled="busy||conflicts(job)" @click="toggle(i)">
     <i class="check" :class="{chosen:v.done}"><Check v-if="v.done"/></i><span>{{v.label}}</span>
    </button>
   </template>
   <div class="check-foot">
    <small>{{conflicts(job)?'请先核对两端的不同修改。':template?'新建资料包时可以沿用。':only?'全部勾选即完成，无需交稿。':'只记录核对进度，交稿后仍需手动标记。'}}</small>
    <button class="text-btn" @click="panel('edit',{id:job.id,extra:{plan:true}})" v-if="!conflicts(job)"><PenLine/>编辑</button>
   </div>
  </div>
 </section>
</template>
