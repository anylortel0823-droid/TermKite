<script setup lang="ts">
import {computed,ref} from 'vue'
import {Check,ChevronRight,ListChecks,X,Plus,BookMarked} from 'lucide-vue-next'
import {liveGroups,shelves,type Item} from './model'
import {examples,labels,makeChecks,splitPlan} from './study'
const props=defineProps<{pack:boolean;locked:boolean;expanded:boolean}>()
const outlines=defineModel<string>('outline',{required:true})
const linked=defineModel<string[]>('linked',{required:true})
const only=defineModel<boolean>('only',{required:true})
const listOpen=ref(props.expanded)
const books=computed(()=>liveGroups.value.filter(g=>g.kind==='b'))
const choices=computed(()=>books.value.filter(g=>!linked.value.includes(g.id)))
const count=computed(()=>makeChecks(outlines.value).length)
const templates=computed(()=>books.value.filter(b=>splitPlan(b.note).checks.length&&!b.conflicts?.note))
const reuse=computed(()=>{
 if(!props.pack)return []
 const present=new Set(makeChecks(outlines.value).map(c=>c.label))
 return templates.value.filter(b=>linked.value.includes(b.id)&&splitPlan(b.note).checks.some(c=>!present.has(c.label)))
})
function pick(event:Event){
 const el=event.target as HTMLSelectElement
 if(el.value)linked.value=[...linked.value,el.value]
 el.selectedIndex=0
}
function add(rows:string){
 outlines.value=labels(makeChecks(outlines.value+'\n'+rows))
 listOpen.value=true
}
function insert(event:Event){
 const el=event.target as HTMLSelectElement
 const key=el.value
 if(key.startsWith('b'))add(labels(splitPlan(shelves.value.get(key)?.note).checks))
 else if(key)add(examples[Number(key)].slice(1).join('\n'))
 el.selectedIndex=0
}
function useCourse(course:Item){
 add(labels(splitPlan(course.note).checks))
}
</script>
<template>
 <div v-if="pack&&(books.length||linked.length)" class="course-picker">
  <div class="flow-label">
   <span>关联书架 <small>可多选</small></span>
   <select v-if="choices.length" @change="pick" aria-label="添加关联书架">
    <option value="">＋ 选择书架</option>
    <option v-for="g in choices" :key="g.id" :value="g.id">{{g.name}}</option>
   </select>
  </div>
  <div class="study-chips" v-if="linked.length">
   <button type="button" class="chip" v-for="id in linked" :key="id" @click="linked=linked.filter(v=>v!==id)"
    :aria-label="'取消关联 '+(shelves.get(id)?.name||'未在本机的书架')">
    <BookMarked :size="14"/><span class="truncate">{{shelves.get(id)?.name||'未在本机的书架'}}</span><X :size="14"/>
   </button>
  </div>
 </div>
 <section class="outline-editor">
  <button class="disclosure" type="button" :aria-expanded="listOpen" @click="listOpen=!listOpen">
   <ListChecks/><span>{{pack?'任务清单':'常用清单'}}<small>{{count?count+' 项':pack?'按老师的要求定制':'供这门课的资料包套用'}}</small></span><ChevronRight class="chevron"/>
  </button>
  <div v-if="listOpen" class="outline-body">
    <button type="button" class="text-btn reuse" v-for="g in reuse" :key="g.id"
     @click="useCourse(g)"><Plus/><span class="truncate">沿用「{{g.name}}」清单</span></button>
    <select class="preset-picker" @change="insert" aria-label="追加清单范例">
     <option value="">从范例追加，也可直接填写</option>
     <optgroup v-if="templates.length" label="我的书架">
       <option v-for="g in templates" :key="g.id" :value="g.id">{{g.name}}</option>
     </optgroup>
     <optgroup label="可改写的范例">
       <option v-for="(sample,i) in examples" :key="i" :value="i">{{sample[0]}}</option>
     </optgroup>
    </select>
    <textarea v-model="outlines" :rows="Math.max(3,Math.min(count,6))" aria-label="自定义清单" maxlength="2800"
     :placeholder="'每行一项，例如\n附上访谈提纲\n核对展示时长'"/>
    <small>每行一项，重复项自动合并。{{pack?'改名的项目需要重新勾选。':'每次套用都会复制一份，之后可以分开修改。'}}</small>
    <button v-if="pack&&!locked" type="button" class="activity-mode" role="checkbox" :aria-checked="only" @click="only=!only">
     <i class="check" :class="{chosen:only}"><Check v-if="only"/></i>
     <span>只需完成清单，不交文件<small>适合阅读、排练、答辩等任务，全部勾选即完成</small></span>
    </button>
  </div>
 </section>
</template>
