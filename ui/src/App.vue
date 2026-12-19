<script setup lang="ts">
import {computed,ref,onMounted,onUnmounted,nextTick,watch} from 'vue'
import {Inbox,Library,Layers,Search,Bookmark,WifiOff,CheckCheck,Plus,FolderOpen,Files,Camera,Clipboard,Settings2,Star,ArrowLeftRight,
  ArrowLeft,ArrowRight,CloudOff,MonitorSmartphone,HardDrive,FilePlus2,List,LayoutGrid,FolderPlus,Boxes,SquareCheck,Tags,X,ChevronDown,
  Download,MoreHorizontal,Check,FolderSync,History,RefreshCw,FileSearch,Image,ChevronRight,BookOpen,ShieldCheck,SlidersHorizontal,Info,AlertTriangle} from 'lucide-vue-next'
import {state as s,main,mobile,current,liveGroups,counts,top,docs,lan,lanText,connected,inbox,members,conflicts,action,call,
        back,go,panel,detail,reset,select,cancel,patch,pulse,toast,warn,remember,syncGroup,includeMissing,groupLabel,confirm,size} from './model'
import Art from './Art.vue'
import Vignette from './Vignette.vue'
import {usePages,vTrace} from './motion'
import {Moon,Sun} from 'lucide-vue-next'
import {night,toggleNight} from './appearance'
import {type Item,shelves} from './model'
import {splitPlan,listTask,specialty,matchesShelf} from './study'
import Checklist from './Checklist.vue'
import WorkPlan from './WorkPlan.vue'
import {clock,deadline,statusOf,phase,pendingTask,modern,draft} from './course'
import Brand from './Brand.vue'
import Row from './Row.vue'
import Cover from './Cover.vue'
import Panels from './Panels.vue'
function browserClear(){localStorage.removeItem("queries")}
const nav=[
 {id:'inbox',label:'收件箱',icon:Inbox},{id:'shelves',label:'书架',icon:Library},
 {id:'packs',label:'资料包',icon:Layers},{id:'search',label:'搜索',icon:Search}
]
const names:any={inbox:'收件箱',shelves:'我的书架',packs:'资料包',search:'搜索',star:'星标资料',all:'全部资料',trash:'回收站',removed:'本机移除',conflicts:'待处理的冲突'}
const name=computed(()=>current.value?.name||names[s.page])
const isGroup=computed(()=>['shelves','packs'].includes(s.page))
const now=clock()
const tab=ref('all')
usePages(tab)
const today=computed(()=>{
 const d=new Date(now.value)
 return (d.getMonth()+1)+'月'+d.getDate()+'日　周'+'日一二三四五六'[d.getDay()]
})
const activeNav=computed(()=>current.value?(current.value.kind==='p'?'packs':'shelves'):s.page)
const modal=computed(()=>!!(top.value||s.confirm))
function deactivate(el:Element){el.setAttribute('inert','');el.setAttribute('aria-hidden','true')}
const packs=computed(()=>liveGroups.value.filter(g=>g.kind==='p'))
const category=ref('')
const courses=(g:Item)=>(g?.groups||[]).map(id=>shelves.value.get(id)).filter(c=>c&&c.kind==='b'&&!c.trash&&!c.hidden)
const linkedNames=(g:Item)=>courses(g).map(b=>b.name).join(' / ')
const courseOptions=computed(()=>{
 const ids=new Set(packs.value.flatMap(g=>g.groups||[]))
 return liveGroups.value.filter(b=>b.kind==='b'&&ids.has(b.id))
})
const scope=computed(()=>category.value?packs.value.filter(g=>g.groups?.includes(category.value)):packs.value)
const dueCount=computed(()=>scope.value.filter(pendingTask).length)
const doneCount=computed(()=>scope.value.filter(g=>statusOf(g)==='done').length)
const mixed=computed(()=>scope.value.some(listTask))
const attached=computed(()=>packs.value.filter(g=>g.groups?.includes(s.group)))
const groupHits=computed(()=>s.page==='search'&&s.q.trim()?liveGroups.value.filter(g=>matchesShelf(g,s.q)):[])
watch(category,()=>{tab.value='all'})
watch(()=>s.page,p=>{if(p!=='packs'&&p!=='group')category.value=''})
watch(courseOptions,books=>{if(category.value&&!books.some(b=>b.id===category.value))category.value=''})
function linkPack(){panel('create',{preset:'p',extra:{bookId:s.group}})}
const groups=computed(()=>{
 const isPack=s.page==='packs'
 const list=isPack?scope.value.filter(g=>tab.value==='all'||(tab.value==='todo'?pendingTask(g):statusOf(g)==='done')):liveGroups.value.filter(g=>g.kind!=='p')
 return list.sort((a,b)=>{
   if(isPack&&tab.value!=='done'){
     const left=pendingTask(a)&&a.due?Number(a.due):Infinity,right=pendingTask(b)&&b.due?Number(b.due):Infinity
     if(left!==right)return left-right
     if(statusOf(a)==='done'&&statusOf(b)!=='done')return 1
     if(statusOf(b)==='done'&&statusOf(a)!=='done')return -1
   }
   return b.updated-a.updated
 })
})
const books=computed(()=>groups.value.filter(g=>g.kind==='b'))
const editions=computed(()=>groups.value.filter(g=>g.kind==='v'))
const quick=computed(()=>liveGroups.value.filter(g=>g.kind==='b').slice(-5).reverse())
const affected=computed(()=>main.value.filter(conflicts))
const inBin=computed(()=>s.groups.filter(g=>g.trash))
const disputed=computed(()=>s.groups.filter(conflicts))
const totalShared=computed(()=>main.value.filter(i=>i.share===1).length)
const featured=computed(()=>{
 if(!current.value?.current)return
 const item=docs.value.get(current.value.current)
 if(item&&!item.trash&&!item.hidden&&item.groups.includes(current.value.id))return item
})
const source=computed(()=>{
 if(s.page==='removed')return s.items.filter(i=>i.hidden&&!i.trash)
 if(s.page==='trash')return s.items.filter(i=>i.trash)
 if(s.page==='star')return main.value.filter(i=>i.favorite)
 if(s.page==='group')return members(s.group)
 if(s.page==='inbox')return inbox.value
 if(s.page==='conflicts')return affected.value
 if(s.page==='search')return s.q.trim()?main.value.filter(i=>s.hits[i.id]):[]
 return main.value
})
const outside=computed(()=>current.value?source.value.filter(i=>i.share!==1).length:0)
const filters=[['all','全部'],['doc','文档'],['image','图片'],['note','文字和链接'],['star','星标'],['ref','本地引用']]
const filterList=computed(()=>{
 const known=new Set<string>(source.value.map(d=>specialty(d.ext)))
 return [...filters.filter(f=>f[0]!=='ref'||!mobile),...
  [['code','代码与数据'],['design','设计文件'],['media','影音与乐谱'],['zip','压缩包']].filter(f=>known.has(f[0])||s.filter===f[0])]
})
const filtered=computed(()=>{
 const results=source.value.filter(i=>{
   switch(s.filter){case 'doc':return ['pdf','word','slide','sheet'].includes(i.kind);case 'note':return ['text','link'].includes(i.kind);case 'star':return i.favorite;case 'ref':return i.storage==='ref';case 'image':return i.kind==='image';case 'all':return true;default:return specialty(i.ext)===s.filter}
 })
 return results.sort((a,b)=>{
  if(s.page==='search'&&s.order==='recent'){
    const diff=Number(s.hits[b.id]?.by==='文件名')-Number(s.hits[a.id]?.by==='文件名')
    if(diff)return diff
  }
  return s.order==='size'?b.size-a.size:s.order==='name'?a.name.localeCompare(b.name,'zh-CN'):s.order==='update'?b.updated-a.updated:b.time-a.time
 })
})
const recentTags=computed(()=>[...new Set(main.value.flatMap(i=>i.tags))].slice(0,16))
const hint=computed(()=>{
 switch(s.page){
   case 'inbox':return inbox.value.length?inbox.value.length+' 份待整理，归入书架或资料包后自动移出':'先收下，稍后再整理'
   case 'all':return main.value.length+' 份资料 · '+totalShared.value+' 份在同步范围内'
   case 'shelves':return groups.value.length?books.value.length+' 个书架'+(editions.value.length?' · '+editions.value.length+' 个版本组':'')+' · '+main.value.length+' 份资料':'按课程、学期或项目整理'
   case 'packs':return packs.value.length?'临近截止的任务排在前面':'把参考资料、任务清单和提交稿放在一起'
   case 'group':{
      const note=splitPlan(current.value?.note).body
      return source.value.length+' 份资料'+(note?' · '+note:'')
   }
   case 'search':return s.q.trim()?(s.searching?'正在搜索…':'找到 '+source.value.length+' 份资料'):'查找文件名、正文、截图文字、标签和备注'
   case 'trash':return '仅移入回收站，配对端也能恢复。不会自动清空。'
   case 'removed':return '仅从本机隐藏，原件、离线副本和另一端都不受影响。'
   case 'conflicts':return '双方修改都已保留，打开资料选择采用的内容。'
   default:return source.value.length+' 份资料'
 }
})
const opening=computed(()=>s.page==='inbox'&&!source.value.length)
const drag=ref(false),search=ref<HTMLInputElement>()
let polling:number
const allSelected=computed(()=>filtered.value.length>0&&filtered.value.every(i=>s.selection.includes(i.id)))
function chooseAll(){s.selection=allSelected.value?[]:filtered.value.map(i=>i.id)}
function focusSearch(){
 if(s.page!=='search')go('search')
 nextTick(()=>search.value?.focus())
}
function drop(e:DragEvent){
 drag.value=false
 if(!e.dataTransfer?.files.length)return
 call('drop',{},Array.from(e.dataTransfer.files)).then(pulse).catch(warn)
}
function keys(e:KeyboardEvent){
 if(e.key==='Escape'){back();return}
 if((e.ctrlKey||e.metaKey)&&['k','f'].includes(e.key.toLowerCase())){
    e.preventDefault();focusSearch();return
 }
 if((e.target as HTMLElement)?.matches('input,textarea,select')||top.value||s.confirm)return
 if(e.ctrlKey&&e.key==='a'){e.preventDefault();chooseAll()}
 if(e.ctrlKey&&e.key==='o'){e.preventDefault();action('pick')}
 if(e.ctrlKey&&e.key==='v'){e.preventDefault();panel('paste',{extra:true})}
 if(e.key==='/'){e.preventDefault();focusSearch()}
}
function keyword(q:string){go('search');s.q=q;nextTick(()=>search.value?.blur())}
function makeGroup(){panel('create',{preset:s.page==='packs'?'p':'b',extra:s.page==='packs'&&category.value?{bookId:category.value}:undefined})}
onMounted(()=>{
 document.documentElement.classList.toggle('phone',mobile)
 pulse();polling=window.setInterval(pulse,1200);window.addEventListener('keydown',keys);document.addEventListener('visibilitychange',pulse)
})
onUnmounted(()=>{clearInterval(polling);window.removeEventListener('keydown',keys);document.removeEventListener('visibilitychange',pulse)})
</script>
<template>
<div class="app" :class="['page-'+s.page,{opening,collecting:top?.kind==='add',working:lan.state==='working'}]" @dragover.prevent="drag=true" @dragleave.prevent="!$event.relatedTarget&&(drag=false)" @drop.prevent="drop">
 <aside class="sidebar" :inert="modal">
   <Brand inverse/>
   <nav class="rail" v-trace><button v-for="n in nav" :key="n.id" :aria-current="activeNav===n.id?'page':undefined" :class="{active:activeNav===n.id}" @click="go(n.id)"><component :is="n.icon"/>{{n.label}}<i v-if="n.id==='inbox'&&inbox.length">{{inbox.length}}</i></button></nav>
   <nav class="secondary">
     <button :class="{active:s.page==='all'}" @click="go('all')"><Files/>全部资料<i>{{main.length}}</i></button>
     <button :class="{active:s.page==='star'}" @click="go('star')"><Star/>星标资料</button>
     <button v-if="affected.length+disputed.length" class="warning" @click="go('conflicts')"><AlertTriangle/>待处理冲突<i>{{affected.length+disputed.length}}</i></button>
   </nav>
   <section class="quick">
    <div class="side-title">常用书架<button aria-label="新建书架" class="icon" @click="panel('create',{preset:'b'})"><Plus/></button></div>
    <button v-if="!quick.length" class="empty-side" @click="panel('create',{preset:'b'})"><Plus/>创建第一个书架</button>
    <button v-for="g in quick" :key="g.id" :class="{active:s.group===g.id}" @click="go('group',g.id)"><Cover :g="g" small/><span class="truncate">{{g.name}}</span></button>
   </section>
   <div class="side-footer">
    <button @click="panel('sync')" class="device"><span class="device-icon"><MonitorSmartphone/><i :class="{on:connected}"/></span><span><b>{{lanText}}</b><small>{{lan.paired?'与手机同步':'连接手机'}}</small></span><ChevronRight :size="15"/></button>
    <button @click="panel('settings')"><Settings2/>设置与备份</button>
   </div>
 </aside>
 <main :inert="modal">
  <header :class="{searching:s.page==='search'}">
   <button class="compact icon" v-if="s.page==='group'||!nav.some(n=>n.id===s.page)" aria-label="返回" @click="back"><ArrowLeft/></button>
   <Brand v-else class="compact" :inverse="night"/>
   <label class="search-box" :class="{current:s.page==='search'}">
    <Search :size="18"/><input class="main-search" ref="search" v-model="s.q" maxlength="140" type="search" placeholder="搜索文件名、正文和图片文字" @focus="focusSearch" @keydown.enter="remember();search?.blur()">
    <kbd v-if="!s.q">Ctrl K</kbd>
   </label>
   <button class="compact sync-badge" @click="panel('sync')"><i :class="{on:connected}"/>{{lanText}}</button>
   <button class="icon day-night" :aria-label="night?'切换到纸色':'切换到夜读'" :title="night?'切换到纸色':'切换到夜读'" @click="toggleNight"><component :is="night?Sun:Moon"/></button>
   <button class="compact icon" aria-label="设置与备份" @click="panel('settings')"><Settings2/></button>
   <span class="header-status truncate" v-if="s.pulse.work||s.pulse.index||s.pulse.scan"><RefreshCw class="spin" :size="14"/>{{s.pulse.work||s.pulse.scan||'索引中'}}</span>
   <time class="dateline full-only" v-if="s.page!=='inbox'&&!s.pulse.work&&!s.pulse.index&&!s.pulse.scan">{{today}}</time>
   <button class="btn primary full-only" @click="panel('add')"><Plus :size="18"/>收资料</button>
  </header>
  <div class="scroll" @scroll="($event.target as HTMLElement).scrollHeight-($event.target as HTMLElement).scrollTop-($event.target as HTMLElement).clientHeight<160&&(s.limit+=60)">
    <div v-if="!s.ready" class="empty">
        <Brand :inverse="night"/><h3>{{s.error||'正在打开本机书架…'}}</h3><button v-if="s.error" class="btn" @click="pulse">重试</button>
    </div>
    <div v-else class="content">
    <button class="back full-only" v-if="s.page==='group'" @click="back"><ArrowLeft :size="15"/>{{current?.kind==='p'?'全部资料包':'我的书架'}}</button>
    <div class="heading" :class="{illustrated:isGroup}" v-if="!opening">
      <Art v-if="s.page==='inbox'" flight class="small-print"/>
      <div v-if="current" :class="['bookplate',current.color||'pine',{subject:modern(current.color)}]" aria-hidden="true"></div>
      <div class="grow">
       <span v-if="isGroup" class="print-line" aria-hidden="true">{{s.page==='packs'?'ASSIGNMENTS':'COLLECTIONS'}}</span>
       <span v-else-if="s.page==='inbox'" class="print-line">{{today}}</span>
       <h1>{{name}}</h1><p>{{hint}}</p></div>
      <Vignette v-if="isGroup" :desk="s.page==='packs'"/>
      <button v-if="isGroup" class="btn primary" :aria-label="s.page==='packs'?'新建资料包':'新建书架'" @click="makeGroup"><Plus/><span>新建<span class="full-only">{{s.page==='packs'?'资料包':'书架'}}</span></span></button>
      <div class="cluster" v-if="current">
       <button class="btn full-only" @click="panel('export',{ids:source.map(d=>d.id),id:current.id})" :disabled="!source.length"><Download/>导出</button>
       <button class="btn primary add-members" aria-label="添加资料" @click="panel('pickDocs',{id:current.id})"><Plus/><span>添加资料</span></button>
       <button class="btn icon" aria-label="集合操作" @click="panel('groupMenu',{id:current.id})"><MoreHorizontal/></button>
      </div>
      <button class="btn compact" v-else-if="s.page==='inbox'" @click="go('all')">全部资料<ChevronRight/></button>
      <div class="switch full-only" v-if="!isGroup&&!current&&source.length&&s.page!=='inbox'">
         <button aria-label="列表" :class="{active:!s.grid}" @click="s.grid=false"><List/></button><button aria-label="网格" :class="{active:s.grid}" @click="s.grid=true"><LayoutGrid/></button>
      </div>
    </div>
    <div v-if="mobile&&(s.pulse.work||s.pulse.index)" class="indexing truncate"><RefreshCw class="spin"/>{{s.pulse.work||'索引中 · '+s.pulse.index}}</div>
    <template v-if="current">
      <button v-if="conflicts(current)" class="strip warning" @click="panel('conflict',{id:current.id})"><AlertTriangle/>这个集合有不同修改，点击核对<ChevronRight/></button>
      <div v-if="current.kind==='b'" class="study-chips course-children">
        <button class="text-btn" @click="linkPack"><Plus/>新建资料包</button>
        <button v-for="a in attached" :key="a.id" class="chip" @click="go('group',a.id)"><Layers :size="14"/><span class="truncate">{{a.name}}</span></button>
      </div>
      <div v-if="current.kind==='p'&&courses(current).length" class="study-chips course-children">
       <button v-for="b in courses(current)" :key="b.id" class="chip" @click="go('group',b.id)"><Cover :g="b" small/><span class="truncate">{{b.name}}</span><ChevronRight :size="14"/></button>
      </div>
      <WorkPlan v-if="current.kind==='p'" :job="current"/>
      <button v-else-if="featured" class="strip" @click="detail(featured.id)"><CheckCheck/>当前采用 <b class="truncate">{{featured.name}}</b><ChevronRight/></button>
      <p v-else-if="current.current" class="strip warning"><AlertTriangle/>当前采用的资料不在本机书架中，请检查同步范围、回收站和本机移除。</p>
      <Checklist v-if="current.kind!=='v'" :key="current.id" :job="current"/>
      <button class="strip plain" v-if="!current.auto&&source.length&&(!mobile||outside)" @click="syncGroup(current)"><ArrowLeftRight/>同步整个{{groupLabel(current.kind)}}<small v-if="outside">另有 {{outside}} 份未选</small><ArrowRight/></button>
      <button class="strip plain" v-else-if="current.auto&&outside" @click="includeMissing(current)"><ArrowLeftRight/>另有 {{outside}} 份未加入同步，点此补齐<ArrowRight/></button>
    </template>
    <div class="saved-groups" v-if="(s.page==='trash'&&inBin.length)||(s.page==='conflicts'&&disputed.length)">
      <div class="section-title">{{s.page==='trash'?'已移除的集合':'待核对的集合'}}</div>
      <div class="cluster saved-group" v-for="g in (s.page==='trash'?inBin:disputed)" :key="g.id">
       <Cover :g="g" small/><div class="grow break">{{g.name}}<small>　{{groupLabel(g.kind)}} · {{counts.get(g.id)||0}} 份资料</small></div>
       <button class="btn" v-if="s.page==='trash'" @click="patch([g.id],{trash:'0'},'已恢复集合与归类')">恢复集合</button>
       <button class="btn" v-else @click="panel('conflict',{id:g.id})">核对修改</button>
      </div>
      <div v-if="source.length" class="section-title">单份资料</div>
    </div>
    <template v-if="isGroup">
      <div v-if="s.page==='packs'&&packs.length" class="task-nav" v-trace>
        <button v-for="f in [['all','全部',scope.length],['todo',mixed?'待办':'待交',dueCount],['done',mixed?'完成':'已交',doneCount]]" :key="String(f[0])" :aria-pressed="tab===f[0]" :class="{active:tab===f[0]}" @click="tab=String(f[0])">{{f[1]}} <b>{{f[2]}}</b></button>
        <select v-if="courseOptions.length" class="course-filter" aria-label="按书架筛选资料包" v-model="category">
         <option value="">所有书架</option>
         <option v-for="b in courseOptions" :key="b.id" :value="b.id">{{b.name}}</option>
        </select>
      </div>
      <div v-if="s.page==='packs'&&packs.length" class="assignments">
        <button v-for="g in groups" :key="g.id" class="assignment" :data-volume="g.id" :class="[statusOf(g),{late:+g.due>0&&+g.due<=now&&statusOf(g)!=='done'}]" @click="go('group',g.id)">
          <div class="packet-folder" aria-hidden="true" :class="g.color"><div :class="['packet-print',g.color,{subject:modern(g.color)}]"><i/></div></div>
          <div class="packet-copy">
            <span class="packet-caption"><CheckCheck v-if="statusOf(g)==='done'"/>{{phase(g,now)}}<span v-if="linkedNames(g)" class="packet-course truncate">{{linkedNames(g)}}</span><i v-if="g.auto"><ArrowLeftRight/>同步</i></span>
            <b>{{g.name}}</b>
            <span v-if="g.due" class="packet-date">{{deadline(g.due,now)}} 截止</span>
            <span v-else class="packet-date">{{counts.get(g.id)||0}} 份资料</span>
          </div>
          <span class="packet-count" v-if="g.due">{{counts.get(g.id)||0}} 份</span>
          <ChevronRight/>
        </button>
        <p v-if="!groups.length" class="empty-tab">{{tab==='done'?'还没有已完成的任务或已交的作业。':'暂无待办。可设置截止时间、完成清单或提交稿。'}}</p>
      </div>
      <template v-else-if="groups.length">
       <div class="covers" v-if="books.length">
        <button class="cover-card" v-for="g in books" :data-volume="g.id" :key="g.id" @click="go('group',g.id)">
          <Cover :g="g"/><div><span>{{counts.get(g.id)||0}} 份资料</span><span v-if="conflicts(g)" class="warning">待核对</span><span v-else-if="g.auto"><ArrowLeftRight :size="13"/> 整组同步</span><span v-else-if="g.current"><CheckCheck :size="13"/> 已选稿</span></div>
        </button>
       </div>
       <section v-if="editions.length" class="edition-list">
        <h2>版本组<small>{{editions.length}}</small></h2>
        <div v-for="g in editions" :key="g.id" class="edition">
          <button class="edition-main" @click="go('group',g.id)">
           <span :class="['paper-stack',g.color]" aria-hidden="true"><i/></span>
           <span class="grow"><b>{{g.name}}</b>
             <small class="warning" v-if="conflicts(g)">有不同的修改，请核对</small>
             <small v-else>{{counts.get(g.id)||0}} 份资料<span v-if="draft(g)"> · 采用 {{draft(g)?.name}} · {{g.current.slice(0,8)}}</span><span v-else-if="g.current"> · 选稿不在本机</span></small>
           </span>
          </button>
          <button class="text-btn" @click="panel('versions',{id:g.id})">对照版本<ChevronRight/></button>
        </div>
       </section>
      </template>
      <div v-else class="empty book-empty">
        <Art landscape/><h2>{{s.page==='packs'?'把一次课程任务的资料放在一起':'给课程留一格书架'}}</h2>
        <p>{{s.page==='packs'?'放入要求、参考资料和成果，按需要添加清单、截止时间或提交稿。':'按课程、学期或项目建架。同一份资料可以同时放在多个书架。'}}</p>
        <button class="btn primary" @click="makeGroup"><Plus/>新建{{s.page==='packs'?'资料包':'书架'}}</button>
      </div>
    </template>
    <template v-else-if="s.page==='search'&&!s.q.trim()">
      <section v-if="s.history.length" class="chunk"><div class="section-title">最近搜索<button class="text-btn" @click="s.history=[];browserClear()">清空</button></div>
        <div class="cluster wrap"><button v-for="q in s.history" class="chip" @click="keyword(q)"><History :size="14"/>{{q}}</button></div></section>
      <section v-if="recentTags.length" class="chunk"><div class="section-title">标签</div><div class="cluster wrap"><button class="chip" v-for="t in recentTags" @click="keyword(t)"># {{t}}</button></div></section>
      <div class="shortcuts"><button @click="go('all')"><Files/>全部资料<ChevronRight/></button><button @click="go('star')"><Star/>星标资料<ChevronRight/></button></div>
      <div class="lookup-print"><Art landscape/><p>试试老师说过的一句话，或用空格组合几个关键词。</p></div>
    </template>
    <template v-else-if="s.page==='inbox'&&!source.length">
     <section class="welcome">
       <Art flight/>
       <div class="opening-copy" :class="{organized:main.length}">
       <div class="print-line issue-date">{{today}}</div>
       <div class="opening-top"><h1>收件箱</h1><button class="text-btn" v-if="main.length" @click="go('all')">全部资料<ChevronRight/></button></div>
       <p>{{main.length?'都整理好了。可以在书架和资料包里找到它们。':mobile?'在聊天或相册中点分享，选择「保存到 TermKite」。':'把文件拖到这里，或添加目录自动收取。'}}</p>
       <div class="cluster wrap">
        <button class="btn primary" @click="action(mobile?'photo':'pick')"><component :is="mobile?Image:FilePlus2"/>{{mobile?'相册多选':'选择文件'}}</button>
        <button class="btn" @click="mobile?action('pick'):panel('roots')"><FolderOpen/>{{mobile?'选择文件':'添加目录'}}</button>
       </div></div>
     </section>
     <WorkPlan/>
     <div class="section-title welcome-label">{{main.length?'接着整理':'更多收集方式'}}</div>
     <div class="shortcuts">
       <button v-if="main.length" @click="go('packs')"><Layers/><span><b>资料包</b><small>{{liveGroups.filter(g=>g.kind==='p').length}} 个资料包</small></span><ChevronRight/></button>
       <button v-else @click="panel('paste',{extra:true})"><Clipboard/><span><b>文字或链接</b><small>粘贴通知、网页或网盘地址</small></span><ChevronRight/></button>
       <button @click="panel('sync')"><MonitorSmartphone/><span><b>{{lan.paired?'双向同步':mobile?'连接电脑':'连接手机'}}</b><small>{{lan.paired?'查看进度，管理同步范围':'局域网配对，无需账号'}}</small></span><ChevronRight/></button>
     </div>
     <p class="privacy"><ShieldCheck :size="15"/>收藏会在本机保存副本，来源文件保持原样。</p>
    </template>
    <template v-else-if="source.length||!(s.page==='trash'&&inBin.length||s.page==='conflicts'&&disputed.length)">
      <WorkPlan v-if="s.page==='inbox'"/>
      <div class="study-chips group-hits" v-if="groupHits.length">
       <button class="chip" v-for="g in groupHits" :key="g.id" @click="go('group',g.id)"><Cover :g="g" small/><span class="truncate">{{g.name}}{{linkedNames(g)?' · '+linkedNames(g):''}}</span><ChevronRight :size="14"/></button>
      </div>
      <div v-if="current&&listTask(current)&&!source.length" class="optional-files">
       <button class="text-btn" @click="panel('pickDocs',{id:current.id})"><Plus/>添加参考资料（可选）</button>
      </div>
      <div v-else class="toolbar">
       <div class="filters" v-trace>
        <button v-for="f in filterList" :key="f[0]" :aria-pressed="s.filter===f[0]" :class="{active:s.filter===f[0]}" @click="s.filter=f[0]">{{f[1]}}</button>
       </div>
       <div class="cluster">
        <label class="order full-only"><SlidersHorizontal/><select v-model="s.order" aria-label="排序"><option value="recent">最近收录</option><option value="update">最近修改</option><option value="name">名称</option><option value="size">大小</option></select></label>
        <div class="switch full-only" v-if="s.page==='inbox'">
         <button aria-label="列表" :class="{active:!s.grid}" @click="s.grid=false"><List/></button><button aria-label="网格" :class="{active:s.grid}" @click="s.grid=true"><LayoutGrid/></button>
        </div>
        <button class="text-btn compact" @click="s.picking?cancel():s.picking=true">{{s.picking?'取消':'多选'}}</button>
       </div>
      </div>
      <div v-if="filtered.length" :class="['results',{grid:s.grid&&s.page!=='search'}]">
       <div class="table-head" v-if="!s.grid||s.page==='search'">
         <button class="check" aria-label="全选" :class="{chosen:allSelected}" @click="chooseAll"><Check v-if="allSelected" :size="14"/></button>
         <span class="grow">名称</span><span class="row-stat">保存方式</span><span class="row-size">大小</span><span class="row-time">收录时间</span><span class="row-actions"/>
       </div>
       <Row v-for="d in filtered.slice(0,s.limit)" :key="d.id" :d="d" :grid="s.grid&&s.page!=='search'"/>
      </div>
      <div class="empty mini-empty" v-else-if="(!groupHits.length||source.length)&&!(current&&listTask(current)&&!source.length)"><FileSearch :size="42"/><h3>{{s.searching?'正在搜索…':s.page==='search'?'没有匹配的资料':s.filter==='all'?'这里暂时是空的':'没有符合条件的资料'}}</h3>
       <p v-if="s.page==='search'">换个短词试试，图片和长文档需要一些时间建立索引。</p>
       <button v-if="s.filter!=='all'" class="text-btn" @click="s.filter='all'">查看全部</button>
       <button v-else-if="current" class="btn" @click="panel('pickDocs',{id:current.id})">选择已有资料</button>
      </div>
    </template>
    </div>
  </div>
 </main>
 <nav class="bottom" :inert="modal" v-trace>
   <template v-for="(n,i) in nav"><button v-if="i===2" class="plus" aria-label="收资料" @click="panel('add')"><Plus :size="27"/></button>
   <button :aria-current="activeNav===n.id?'page':undefined" :class="{active:activeNav===n.id}" @click="go(n.id)"><component :is="n.icon"/>{{n.label}}</button></template>
 </nav>
 <Transition name="tray" @before-leave="deactivate">
 <div v-if="s.selection.length||s.picking" class="batch" :inert="modal">
  <button class="icon" aria-label="结束多选" @click="cancel"><X/></button>
  <span>已选 {{s.selection.length}}</span><button class="text-btn" @click="chooseAll">{{allSelected?'清空':'全选'}}</button>
  <i></i><template v-if="s.page==='removed'||s.page==='trash'"><button class="btn" @click="patch(s.selection,{trash:'0'},'已恢复',{hidden:false});cancel()">恢复</button></template>
  <template v-else>
    <button class="btn" :disabled="!s.selection.length" @click="panel('organize',{ids:[...s.selection]})"><Library/>归类</button>
    <button class="btn full-only" :disabled="!s.selection.length" @click="panel('export',{ids:[...s.selection]})"><Download/>导出</button>
  </template>
  <button class="icon" aria-label="批量操作" :disabled="!s.selection.length" @click="panel('more',{ids:[...s.selection]})"><MoreHorizontal/></button>
 </div>
 </Transition>
 <Transition name="veil" @before-leave="deactivate"><Panels v-if="top" :inert="!!s.confirm"/></Transition>
 <Transition name="veil" @before-leave="deactivate">
 <div v-if="s.confirm" class="shade above" @click.self="s.confirm=null"><section class="confirm card">
   <h2>{{s.confirm.title}}</h2><p>{{s.confirm.text}}</p><footer><button class="btn" @click="s.confirm=null">取消</button><button :class="['btn',s.confirm.danger?'red':'primary']" @click="confirm">{{s.confirm.action}}</button></footer>
 </section></div>
 </Transition>
 <Transition name="tray" @before-leave="deactivate">
 <div class="toast" :class="{bad:s.bad}" role="status" v-if="s.toast" @click="s.toast=''"><component :is="s.bad?Info:Check" :size="17"/>{{s.toast}}</div>
 </Transition>
 <div class="drag" v-if="drag"><div><Files :size="42"/><h2>松开收进 TermKite</h2><p>文件保存副本，目录仅在本机监看</p></div></div>
</div>
</template>
