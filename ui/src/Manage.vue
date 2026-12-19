<script setup lang="ts">
import {ref,computed,onMounted} from 'vue'
import {Folder,FolderOpen,Clipboard,Image,FilePlus,FileInput,ArrowLeftRight,Check,Library,FileText,Plus,Trash2,Star,Undo2,Archive,
 Files,Share2,ArrowRight,Download,Bookmark,Edit3,EyeOff,RefreshCw,Layers,ChevronRight,CheckCheck,FolderMinus,GitCompare,Copy,HardDrive,Hash} from 'lucide-vue-next'
import {state as s,mobile,main,docs,shelves,liveGroups,groupLabel,groupsOf,docLabels,storage,action,call,
        panel,close,detail,cancel,ask,toast,warn,reset,reload,patch,tags,go,removeDocs,syncGroup,targetScope,members,size,current,versionStem} from './model'
import {plates,plateNames,absolute,toLocal,deadline} from './course'
import FileIcon from './FileIcon.vue'
import Cover from './Cover.vue'
import StudyEditor from './StudyEditor.vue'
import {labels,splitPlan,joinPlan,makeChecks,matchesShelf,listTask,combineChecks} from './study'
const {p}=defineProps<{p:any}>()
const ids:string[]=p.ids||[]
const list=computed(()=>ids.map(id=>docs.value.get(id)).filter(Boolean))
const item=computed(()=>list.value[0])
const group=computed(()=>shelves.value.get(p.id))
const record=computed(()=>group.value||docs.value.get(p.id))
const kind=ref(group.value?.kind||p.preset||'b')
const initial=splitPlan(group.value?.note)
const initialLinks=group.value?.groups?.filter(id=>id.startsWith('b'))||[]
const fromBook=p.extra?.bookId?shelves.value.get(p.extra.bookId):null
const links=ref<string[]>(fromBook?[fromBook.id]:[...initialLinks])
const qualifier=ref('')
const outline=ref(labels(fromBook&&!fromBook.conflicts?.note?splitPlan(fromBook.note).checks:initial.checks))
const only=ref(listTask(group.value))
const name=ref(group.value?.name||(p.preset==='v'&&list.value.length?versionStem(list.value[0]).slice(0,90)+' · 版本':'')),note=ref(initial.body),alias=ref(group.value?.alias||''),color=ref(group.value?.color||fromBook?.color||plates[s.groups.length%plates.length])
const due=ref(toLocal(group.value?.due))
const body=ref(''),q=ref(''),busy=ref(false)
const chosen=ref<string[]>([]),tagText=ref('')
const groups=computed(()=>liveGroups.value.filter(g=>matchesShelf(g,q.value)))
const displayName=computed(()=>name.value.trim()+(kind.value==='b'&&qualifier.value.trim()?' · '+qualifier.value.trim():''))
const groupDetails=(g:any)=>g.kind==='p'?(g.groups||[]).map((id:string)=>shelves.value.get(id)?.name).filter(Boolean).join(' / '):''
const choices=computed(()=>main.value.filter(d=>!d.groups.includes(p.id)&&(!q.value||d.name.toLowerCase().includes(q.value.toLowerCase()))))
const syncable=computed(()=>list.value.filter(i=>i.share!==1).length)
const base=record.value?.rev
const conflictValues=ref<Record<string,string>>({})
const combined=computed(()=>group.value?.kind==='p'?combineChecks(group.value.conflicts?.note):'')
const conflictName=(key:string)=>({note:group.value?'简介':'备注',name:'名称',favorite:'星标',sorted:'已整理',trash:'回收站',alias:'别名',color:'封面',current:'当前采用',due:'截止时间',handed:'交稿记录',format:'原文件格式',kind:'资料类型',link:'网页地址'} as any)[key]||shelves.value.get(key)?.name||key.replace('tag:','标签 · ')
const formatChoice=(key:string,val:string)=>key==='due'?(val?deadline(val,Date.now(),true):'无截止时间'):
 key==='handed'?(val?deadline(val.split('@')[1],Date.now(),true)+' · '+(docs.value.get(val.slice(0,64))?.name||'稿件')+' · '+val.slice(0,8):'未交'):
 key==='current'?(val?(docs.value.get(val)?.name||'对端资料')+' · '+val.slice(0,8):'未选择'):/^(0|1)$/.test(val)&&!['note','name'].includes(key)?val==='1'?'是':'否':val||'（空）'
async function clipboard(){
 const text=await action('paste')
 if(text)body.value=text;else toast('剪贴板里暂时没有文字')
}
onMounted(()=>{if(p.kind==='paste'&&p.extra)clipboard()})
function pick(id:string){
 if(chosen.value.includes(id))chosen.value=chosen.value.filter(i=>i!==id)
 else chosen.value.push(id)
}
async function submit(){
 if(busy.value)return
 busy.value=true
 try{
   switch(p.kind){
    case 'paste':
      await call('text',{text:body.value,name:name.value});await reload();reset();go('inbox');toast('已保存到本机');break
    case 'create':case 'edit':{
      const rows=makeChecks(outline.value,initial.checks)
      if(only.value&&!rows.length){toast('请至少填写一项要完成的任务');return}
      if(displayName.value.length>100){toast('请把名称和班级信息控制在 100 字以内');return}
      if(Object.keys(group.value?.conflicts||{}).length){toast('请先核对两端的不同修改');return}
      const plan=kind.value==='v'?joinPlan(note.value,initial.checks,initial.activity):joinPlan(note.value,rows,only.value)
      if(plan.length>5000){toast('简介和清单合计超过 5000 个字符，请精简');return}
      const fields:Record<string,string>={name:displayName.value,alias:alias.value,note:plan,color:color.value,...(kind.value==='p'?{due:absolute(due.value)}:{})}
      if(p.kind==='edit'){
        if(kind.value==='p'){
          for(const id of initialLinks)if(!links.value.includes(id))fields[id]='0'
          for(const id of links.value)if(!initialLinks.includes(id))fields[id]='1'
        }
        if(await patch([p.id],fields,'已保存',{base})){
          close()
          if(s.panels[s.panels.length-1]?.kind==='groupMenu')close()
        }
        break
      }
      const gid=await call('group',{...fields,kind:kind.value,courses:kind.value==='p'?links.value:[]})
      await reload()
      if(ids.length){
        if(!await patch(ids,{[gid]:'1'},'已加入 '+name.value))return
      }
      go('group',gid)
      break
    }
    case 'organize':{
      const fields:Record<string,string>={}
      for(const gid of chosen.value)fields[gid]='1'
      for(const t of tags(tagText.value))fields['tag:'+t]='1'
      if(!Object.keys(fields).length){toast('请选择书架、资料包或填写标签');break}
      if(await patch(ids,fields,'已整理 '+ids.length+' 份资料')){cancel();close();if(s.panels[s.panels.length-1]?.kind==='more')close()}
      break
    }
    case 'pickDocs':{
      if(await patch(chosen.value,{[p.id]:'1'},'已加入 '+group.value.name))close()
      break
    }
    case 'conflict':{
      if(await patch([p.id],conflictValues.value,'已采用所选内容',{base}))close()
      break
    }
   }
 }catch(x){warn(x)}finally{busy.value=false}
}
async function launch(op:string,args:any={}){
 if(await action(op,args))close()
}
async function saveOne(){
 const d=item.value
 if(!d)return
 try{await launch('save',{id:d.id,name:mobile?d.name:await call('filename',{id:d.id})})}catch(e){warn(e)}
}
async function batch(fields:any){
 if(await patch(ids,fields,'已更新 '+ids.length+' 份资料')){cancel();close()}
}
function moreSync(){
 const on=!!syncable.value
 ask(on?'同步这 '+ids.length+' 份资料？':'暂停这些资料的同步？',on?'将保存本机引用的副本，并同步文件和相关分类、备注与来源。':'两端已有副本继续保留，可随时重新加入。',on?'加入同步':'暂停同步',async()=>{if(await targetScope(ids,on)){close();cancel()}})
}
function deleteGroup(){
 const g=group.value
 ask('将「'+g.name+'」移到回收站？','集合会从书架隐藏，成员文件仍可使用。已开启同步的集合也会在另一端移到回收站。恢复时会保留原有归类和选稿。','移到回收站',async()=>{
  if(await patch([g.id],{trash:'1'},'集合已移到回收站'))go(g.kind==='p'?'packs':'shelves')
 },true)
}
</script>
<template>
 <div v-if="p.kind==='add'" class="panel-body menu">
  <button v-if="mobile" @click="launch('photo')"><Image/><span><b>相册多选</b><small>一次收好板书和聊天截图</small></span><ChevronRight/></button>
  <button @click="launch('pick')"><FilePlus/><span><b>选择文件</b><small>多选文件，保存独立的离线副本</small></span><ChevronRight/></button>
  <button @click="panel('paste',{extra:true})"><Clipboard/><span><b>粘贴文字或链接</b><small>{{mobile?'课堂通知、网盘链接':'课堂通知、网盘链接 · Ctrl V'}}</small></span><ChevronRight/></button>
  <button v-if="!mobile" @click="panel('roots')"><FolderOpen/><span><b>添加监看目录</b><small>自动发现已有文件和后续下载</small></span><ChevronRight/></button>
  <p class="help">{{mobile?'也可以在微信、QQ 或相册使用系统分享，选择「保存到 TermKite」。若应用不允许分享，先保存到手机，再选取文件。':'可以直接拖入文件，或拖入目录开始监看。目录默认仅建本机引用。'}}</p>
 </div>
 <form v-else-if="p.kind==='paste'" class="panel-body form" @submit.prevent="submit">
  <textarea v-model="body" autofocus placeholder="粘贴通知、笔记或网盘分享文字，自动识别第一个网址…" rows="7"></textarea>
  <button class="text-btn" type="button" @click="clipboard"><Clipboard/>读取剪贴板</button>
  <input v-model="name" maxlength="100" placeholder="标题（可选）">
  <p class="help">分享文字会完整保留，网页和网盘文件需另行下载。</p>
  <button class="btn primary" :disabled="busy||!body.trim()">收进收件箱</button>
 </form>
 <form v-else-if="p.kind==='create'||p.kind==='edit'" class="group-editor" @submit.prevent="submit">
  <div class="panel-body form">
  <div class="study-name" :class="{dual:kind==='b'&&!group}">
    <label>{{groupLabel(kind)}}名称<input v-model="name" maxlength="100" autofocus :placeholder="kind==='b'?'课程、学期或项目名称':kind==='p'?'如 第二次实验、期末展示':'如 设计提案的不同稿件'"></label>
    <label v-if="kind==='b'&&!group">学期或班级（可选）<input v-model="qualifier" maxlength="45" placeholder="如 秋季 · 02班"></label>
  </div>
  <small v-if="qualifier.trim()" class="help break">将建为「{{displayName}}」</small>
  <label v-if="kind==='b'">课程号或别名（可选）<input v-model="alias" placeholder="如 视传、ART-207、Visual Design" maxlength="300">
    <small>多个叫法用逗号或顿号隔开，便于搜索和建议归类。</small>
  </label>
  <StudyEditor v-if="kind!=='v'" :pack="kind==='p'" :locked="!!(group?.current||group?.handed)" :expanded="!!p.extra?.plan||!!fromBook&&!!outline"
   v-model:outline="outline" v-model:linked="links" v-model:only="only"/>
  <label v-if="kind==='p'" class="due-control"><span>截止时间（可选）<button class="text-btn" v-if="due" type="button" @click="due=''">清除</button></span>
    <input v-model="due" type="datetime-local" min="2000-01-01T00:00" max="2199-12-31T23:59" aria-label="截止时间">
    <small>按本地时间填写。保存后可导出日历提醒。</small>
  </label>
  <label>简介（可选）<textarea v-model="note" rows="2" maxlength="5000" placeholder="如 提交格式、分组要求或阅读范围"></textarea></label>
  <div><span class="label">封面插画</span>
    <div class="swatches"><button type="button" v-for="(c,i) in plates" :aria-label="plateNames[i]" :aria-pressed="c===color" :class="[c,{picked:c===color}]" @click="color=c"><i/><span>{{plateNames[i]}}</span></button></div>
  </div>
  <p v-if="ids.length" class="help">创建后将所选 {{ids.length}} 份资料加入其中。</p>
  </div>
  <footer><button class="btn primary grow" :disabled="busy||!name.trim()">{{p.kind==='edit'?'保存修改':ids.length?'创建并加入':'创建'+groupLabel(kind)}}</button></footer>
 </form>
 <template v-else-if="p.kind==='organize'">
  <div class="panel-body form">
   <p class="help">为 {{ids.length}} 份资料追加分类，已有分类会保留。</p>
   <div class="cluster wrap">
    <button class="btn" @click="panel('create',{preset:'b',ids})"><Plus/>书架</button><button class="btn" @click="panel('create',{preset:'p',ids})"><Plus/>资料包</button>
    <button v-if="ids.length>=2" class="btn" @click="panel('create',{preset:'v',ids})"><GitCompare/>设为版本组</button>
   </div>
   <input v-if="liveGroups.length>7" v-model="q" placeholder="查找名称、课程号或别名">
   <div class="pick-list" v-if="groups.length">
    <button v-for="g in groups" @click="pick(g.id)"><Cover :g="g" small/><span>{{g.name}}<small>{{groupLabel(g.kind)}}{{groupDetails(g)?' · '+groupDetails(g):''}}{{list.every(d=>d.groups.includes(g.id))?' · 已加入':''}}</small></span><i class="check" :class="{chosen:chosen.includes(g.id)}"><Check v-if="chosen.includes(g.id)"/></i></button>
   </div>
   <label>添加标签<input v-model="tagText" placeholder="如 作业、待提交（用空格或逗号分隔）"></label>
  </div>
  <footer><button class="btn primary grow" :disabled="busy||!chosen.length&&!tagText.trim()" @click="submit">确定归类</button></footer>
 </template>
 <template v-else-if="p.kind==='pickDocs'">
  <div class="panel-body form"><input type="search" v-model="q" placeholder="按文件名筛选">
   <div class="pick-list"><button v-for="d in choices" @click="pick(d.id)"><FileIcon :doc="d"/><span>{{d.name}}<small>{{docLabels(d.kind)}} · {{size(d.size)}} · {{storage(d)}}</small></span><i class="check" :class="{chosen:chosen.includes(d.id)}"><Check v-if="chosen.includes(d.id)"/></i></button></div>
   <p v-if="!choices.length" class="help">没有更多可添加的资料。可先通过「收资料」保存到本机。</p>
  </div>
  <footer><button class="btn grow primary" :disabled="busy||!chosen.length" @click="submit">添加 {{chosen.length}} 份资料</button></footer>
 </template>
 <div v-else-if="p.kind==='groupMenu'&&group" class="panel-body menu">
  <button v-if="group.kind==='p'&&!listTask(group)" @click="panel('handin',{id:p.id})"><CheckCheck/>交前核对与记录</button>
  <button @click="panel('edit',{id:p.id})"><Edit3/>编辑{{groupLabel(group.kind)}}</button>
  <button @click="syncGroup(group)"><ArrowLeftRight/>{{group.auto?'暂停整组同步':'同步整个'+groupLabel(group.kind)}}</button>
  <button :disabled="!members(p.id).length" @click="panel('export',{id:p.id,ids:members(p.id).map(d=>d.id)})"><Download/>整包导出</button>
  <button v-if="group.kind!=='b'&&!listTask(group)" @click="panel('versions',{id:p.id})"><CheckCheck/>选择当前采用的版本</button>
  <button class="danger" @click="deleteGroup"><FolderMinus/>将集合移到回收站</button>
 </div>
 <div v-else-if="p.kind==='more'&&item" class="panel-body menu">
  <p class="help break">{{ids.length===1?item.name:'已选择 '+ids.length+' 份资料'}}</p>
  <button @click="panel('organize',{ids})"><Library/>加入书架或资料包</button>
  <button v-if="current" @click="batch({[current.id]:'0'})"><FolderMinus/>从当前集合移除</button>
  <button @click="batch({favorite:list.every(d=>d.favorite)?'0':'1'})"><Star/>{{list.every(d=>d.favorite)?'取消星标':'加星标'}}</button>
  <button @click="batch({sorted:list.every(d=>d.sorted)?'0':'1'})"><Archive/>{{list.every(d=>d.sorted)?'取消已整理标记':'标记已整理'}}</button>
  <button v-if="list.some(d=>d.storage!=='copy')" @click="launch('keep',{ids})"><HardDrive/>收藏离线副本</button>
  <button @click="moreSync"><ArrowLeftRight/>{{syncable?'加入同步范围':'暂停同步'}}</button>
  <button v-if="mobile" @click="launch('share',{ids})"><Share2/>分享文件</button>
  <button @click="panel('export',{ids})"><Download/>导出副本</button>
  <button @click="removeDocs(ids)"><EyeOff/>仅从本机移除</button>
  <button class="danger" @click="removeDocs(ids,true)"><Trash2/>移到回收站</button>
 </div>
 <div v-else-if="p.kind==='export'" class="panel-body form">
  <p>共 {{list.length}} 份资料 · {{size(list.reduce((n,d)=>n+d.size,0))}}</p>
  <p class="help">整包导出包含文件和资料清单，清单会注明标签、备注、来源和选定提交稿。同名文件分别保存。</p>
  <button v-if="list.length===1&&!group" class="btn" @click="saveOne"><FileInput/>仅另存文件</button>
  <button class="btn primary" @click="launch('export',{ids,group:p.id||'',name:group?.name||'TermKite 资料'})"><Download/>导出 ZIP</button>
 </div>
 <template v-else-if="p.kind==='conflict'&&record">
  <div class="panel-body form">
   <p class="help">这些字段在两端分别修改过。选择要保留的内容，{{group?'简介':'备注'}}可以合并编辑，原始修改记录仍保存在备份中。</p>
   <section v-for="(values,key) in record.conflicts"><h3>{{conflictName(key)}}</h3>
    <button class="choice" v-for="str in values" @click="conflictValues[key]=str" :class="{selected:conflictValues[key]===str}">{{formatChoice(key,str)}}</button>
    <template v-if="key==='note'">
      <button v-if="combined" class="text-btn" @click="conflictValues[key]=combined">合并两端已勾选项</button>
      <button v-else class="text-btn" @click="conflictValues[key]=values.join('\n')">合并为一条{{group?'简介':'备注'}}</button>
      <p v-if="combined" class="help">任意一端勾过的项目都会保留勾选。请核对下方内容，确认后才会保存。</p>
      <textarea :rows="combined?7:4" aria-label="核对合并后的内容" v-model="conflictValues[key]"/>
    </template>
   </section>
  </div>
  <footer><button class="btn primary grow" :disabled="busy||Object.keys(conflictValues).length!==Object.keys(record.conflicts).length" @click="submit">采用所选修改</button></footer>
 </template>
</template>
