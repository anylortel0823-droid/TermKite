<script setup lang="ts">
import {ref,computed,onMounted,watch} from 'vue'
import {Star,ExternalLink,Share2,ChevronRight,ChevronLeft,Maximize,Plus,CheckCheck,Download,MoreHorizontal,Loader2,
  AlertTriangle,RefreshCw,Clipboard,Link,FileSearch,Copy,FolderOpen,X,GitCompare,ArrowLeftRight,ZoomIn,ZoomOut,PenLine,HardDrive,RotateCcw,Check} from 'lucide-vue-next'
import {state as s,docs,shelves,groupsOf,groupLabel,main,storage,size,date,conflicts,mobile,action,call,panel,
        patch,detail,go,close,reset,toast,warn,tags,targetScope,members,ask,related,suggestion,docLabels,versionStem,marked} from './model'
import FileIcon from './FileIcon.vue'
import Cover from './Cover.vue'
import {recommend,listTask} from './study'
const {p}=defineProps<{p:any}>()
const d=computed(()=>docs.value.get(p.id))
const group=computed(()=>shelves.value.get(p.id))
const data=ref<any>({body:'',available:true}),image=ref(''),page=ref(s.page==='search'?Math.max(0,(s.hits[p.id]?.page||1)-1):0),pages=ref(0),zoom=ref(1),busy=ref(false),problem=ref('')
const editing=ref(false),name=ref(''),note=ref(''),tag=ref(''),base=ref('')
const media=computed(()=>['image','pdf'].includes(d.value?.kind))
const matches=computed(()=>related(d.value))
const options=computed(()=>d.value?recommend([...shelves.value.values()].filter(b=>!b.trash&&!b.hidden),d.value,(data.value.body||'').slice(0,20000)):[])
const suggested=computed(()=>options.value.length===1?options.value[0].book:null)
const highlighted=computed(()=>marked(data.value.body||'',s.q))
const inText=computed(()=>marked(data.value.body.slice(0,430),s.q))
const focusHit=ref<HTMLElement>()
watch(highlighted,()=>{if(p.kind==='transcript')focusHit.value?.querySelector('mark')?.scrollIntoView({block:'center'})},{flush:'post'})
const preview=p.kind==='preview'
const version=p.kind==='versions'
const showImage=async()=>{
 if(!media.value)return
 busy.value=true;problem.value=''
 try{
  const value=await call('preview',{id:p.id,page:page.value,bound:preview?2150:1100})
  image.value=value.src;pages.value=value.pages
 }catch(e:any){problem.value=e.message}
 finally{busy.value=false}
}
async function load(){
 if(!d.value)return
 try{data.value=await call('detail',{id:p.id})}catch(e){warn(e)}
}
onMounted(()=>{if(!version){load();showImage()}})
watch(()=>d.value?.status,load)
watch(page,()=>{
 zoom.value=1
 document.querySelector('.panel-preview .full-image')?.scrollTo(0,0)
 showImage()
})
function jump(event:Event){
 const input=event.target as HTMLInputElement
 const value=parseInt(input.value)
 if(Number.isFinite(value)&&value>0&&value<=pages.value)page.value=value-1
 input.value=String(page.value+1)
}
function edit(){
 name.value=d.value.name;note.value=d.value.note;tag.value=d.value.tags.join(' ');base.value=d.value.rev;editing.value=true
}
async function save(){
 const fields:Record<string,string>={name:name.value,note:note.value}
 const chosen=tags(tag.value)
 for(const t of d.value.tags)if(!chosen.includes(t))fields['tag:'+t]='0'
 for(const t of chosen)fields['tag:'+t]='1'
 if(await patch([p.id],fields,'修改已保存',{base:base.value}))editing.value=false
}
async function scope(){
 const on=d.value.share!==1
 ask(on?'将这份资料同步到另一端？':'暂停此资料同步？',on?'本机会保存副本并同步文件、标签、来源及所属集合信息。':'保留两端已有内容，暂停后续变化。',on?'加入同步':'暂停同步',()=>targetScope([p.id],on))
}
function adopt(g:any,id:string){
 const prev=g.current
 const save=()=>patch([g.id],{current:id},id?'已设为当前采用':'已取消当前选择',{base:g.rev})
 if(id&&listTask(g))ask('改为提交文件的任务？','清单会继续保留，之后需核对这份文件并手动标记已交。','设为提交稿',save)
 else if(prev&&id&&prev!==id)ask('更换采用的版本？','旧稿继续保留，当前标记将转移到这份资料。','更换',save)
 else save()
}
function remove(g:any){
 ask('从「'+g.name+'」移除？','只解除这一项归类。文件和其他集合不受影响，已同步的归类也会在另一端更新。','移除归类',()=>patch([p.id],{[g.id]:'0'},'已解除归类'))
}
function shareLink(){
 ask('在浏览器打开链接？',d.value.link+'  ·  访问外部网站需要联网，请先核对地址。','打开链接',()=>action('link',{id:p.id}))
}
function relatedVersion(id:string){
 panel('create',{preset:'v',ids:[p.id,id]})
}
</script>
<template>
 <div class="panel-body form" v-if="version&&group">
   <h3 class="break">{{group.name}}</h3><p class="help">选定一份作为当前采用版本，其他稿件仍可查看和导出。指纹不同代表文件内容有差异。</p>
   <button class="btn primary" v-if="!members(p.id).length" @click="panel('pickDocs',{id:p.id})">先添加资料</button>
   <section v-for="entry in members(p.id)" class="version-item">
    <button @click="detail(entry.id)"><FileIcon :doc="entry"/><span><b>{{entry.name}}</b><small>{{date(entry.time,true)}} · {{size(entry.size)}}</small><small>SHA-256 · {{entry.id.slice(0,12)}}</small></span><ChevronRight/></button>
    <button class="text-btn" @click="adopt(group,group.current===entry.id?'':entry.id)"><CheckCheck v-if="group.current===entry.id"/>{{group.current===entry.id?'当前采用 · 取消':group.kind==='p'?'设为提交稿':'采用这一版'}}</button>
   </section>
 </div>
 <template v-else-if="d">
   <div class="panel-body document" v-if="p.kind==='doc'">
    <div class="doc-title">
      <FileIcon :doc="d"/><div class="grow"><h2>{{d.name}}</h2>
      <span>{{docLabels(d.kind)}} · {{size(d.size)}} · {{storage(d)}}</span></div>
      <button :class="['icon',{star:d.favorite}]" aria-label="星标" :aria-pressed="d.favorite" @click="patch([d.id],{favorite:d.favorite?'0':'1'})"><Star :fill="d.favorite?'currentColor':'none'"/></button>
    </div>
    <button v-if="d.trash||d.hidden" class="strip" @click="patch([d.id],{trash:'0'},'已恢复',{hidden:false});reset()"><RotateCcw/>恢复到书架</button>
    <button v-if="conflicts(d)" class="strip warning" @click="panel('conflict',{id:d.id})"><AlertTriangle/>有不同的修改，点此核对<ChevronRight/></button>
    <p v-if="!data.available" class="help warning">来源不可用。可从其他设备获取副本，或从完整备份恢复。</p>
    <div v-if="media" class="media" @click="panel('preview',{id:d.id})">
      <img v-if="image" :src="image" alt="资料预览"/><span v-else-if="busy"><Loader2 class="spin"/>加载中</span><span v-else>{{problem}}</span>
      <span class="expand" v-if="image"><Maximize :size="15"/>{{d.kind==='pdf'?'第 '+(page+1)+' / '+pages+' 页':'查看原图'}}</span>
    </div>
    <a v-else-if="d.link" class="url" @click="shareLink"><Link/>{{d.link}}</a>
    <button v-if="!media&&data.body&&data.body.trim()!==d.link" class="body-sample" @click="panel('transcript',{id:d.id})">
     <p><template v-for="(part,i) in inText"><mark v-if="i%2">{{part}}</mark><template v-else>{{part}}</template></template></p><span>查看提取正文<ChevronRight/></span>
    </button>
    <div class="index-info"><span>{{d.status==='wait'?'正在读取内容…':d.info||((d.via||'正文')+' · 已建立索引')}}</span>
      <button v-if="media&&data.body" class="text-btn" @click="panel('transcript',{id:d.id})">查看文字</button>
      <button v-if="d.status==='more'" class="text-btn" @click="action('retry',{id:d.id},'已加入识别队列，每次最多补读 16 页')"><RefreshCw/>继续识别</button>
      <button v-if="['error','empty'].includes(d.status)" class="text-btn" @click="action('retry',{id:d.id})"><RefreshCw/>重试</button>
    </div>
    <button v-if="mobile&&(d.link||d.kind==='text')&&d.size<=196608"  class="text-btn" @click="action('shareText',{id:d.id})"><Share2/>分享原文</button>
    <div class="doc-actions">
      <button class="btn primary" @click="d.link?shareLink():action('open',{id:d.id})"><ExternalLink/>{{d.link?'打开链接':'打开副本'}}</button>
      <button v-if="d.link" class="btn" @click="action('clipboard',{text:data.body||d.link},'已复制分享文字')"><Copy/>复制</button>
      <button class="btn" v-else-if="mobile" @click="action('share',{id:d.id})"><Share2/>分享</button>
      <button class="btn" v-else @click="panel('export',{ids:[d.id]})"><Download/>导出</button>
      <button class="btn icon" aria-label="更多操作" @click="panel('more',{ids:[d.id]})"><MoreHorizontal/></button>
    </div>
    <section>
      <div class="section-title">所属集合<button class="text-btn" @click="panel('organize',{ids:[d.id]})"><Plus/>加入</button></div>
      <div v-if="suggested" class="strip"><span class="grow">建议归入「{{suggested.name}}」</span><button class="text-btn" @click="patch([d.id],{[suggested.id]:'1'},'已归类')">接受</button></div>
      <div class="ambiguity" v-if="options.length>1">
       <p>匹配到多个书架，请选一个合适的</p>
       <button v-for="option in options" :key="option.book.id" class="text-btn" @click="patch([d.id],{[option.book.id]:'1'},'已归类')"><Plus/>{{option.book.name}}</button>
      </div>
      <p v-else-if="!d.groups.length&&!suggested" class="muted">还未归类，可同时加入多个书架和资料包。</p>
      <div class="membership" v-for="g in groupsOf(d)">
        <div class="cluster">
          <button class="link-row" @click="go('group',g.id)"><Cover :g="g" small/><span>{{g.name}}<small>{{groupLabel(g.kind)}}</small></span><ChevronRight/></button>
          <button class="icon quiet" aria-label="从集合移除" @click="remove(g)"><X :size="15"/></button>
        </div>
        <div class="cluster version-actions" v-if="g.kind!=='b'">
         <button class="text-btn" @click="adopt(g,g.current===d.id?'':d.id)"><CheckCheck/>{{g.current===d.id?'当前采用 · 取消':g.kind==='p'?'设为提交稿':'采用这一版'}}</button>
         <button class="text-btn quiet" @click="panel('versions',{id:g.id})">对照版本</button>
        </div>
      </div>
    </section>
    <section>
     <div class="section-title">标签与备注<button v-if="!editing" class="text-btn" @click="edit"><PenLine/>编辑</button></div>
     <div class="form" v-if="editing">
      <label>显示名称<input v-model="name" maxlength="240"></label>
      <label>标签<input v-model="tag" placeholder="用空格或逗号分隔"></label>
      <label>备注<textarea v-model="note" maxlength="32768" rows="4" placeholder="记下老师的要求或修改说明"></textarea></label>
      <div class="cluster"><button class="btn primary" @click="save">保存</button><button class="btn" @click="editing=false">取消</button></div>
     </div>
     <template v-else><div class="cluster wrap"><button class="chip" v-for="t in d.tags" @click="go('search');s.q=t"># {{t}}</button></div>
     <p :class="['notes',{muted:!d.note}]">{{d.note||'还没有备注'}}</p></template>
    </section>
    <section>
     <div class="section-title">保存与来源</div>
     <p v-if="!mobile&&!d.link&&['word','sheet','slide','text','pdf'].includes(d.kind)" class="help">「打开副本」使用临时文件。编辑后请另存，或在关闭编辑器后<button class="text-btn" @click="panel('drafts')">找回修改稿</button>。</p>
     <button class="link-row" @click="scope"><ArrowLeftRight/><span>{{d.share===1?'已加入同步范围':d.share<0?'已暂停同步':'仅本机保存'}}<small>{{d.link?'已离线保存分享文字，访问网页需要联网':d.storage==='copy'?'原件移走后仍可使用':'来源改变或删除后可能无法打开'}}</small></span><ChevronRight/></button>
     <button class="btn" v-if="d.storage!=='copy'" @click="action('keep',{ids:[d.id]},'已收藏副本')"><HardDrive/>收藏离线副本</button>
     <p class="meta">{{date(d.time,true)}} 收录 · {{data.edits||1}} 次记录</p>
     <p class="meta break" v-for="src in d.sources">{{src}}</p>
     <div v-if="data.path">
       <p class="path" v-for="path in data.paths">{{path}}</p>
       <div class="cluster" v-if="data.sourceAvailable">
        <button class="text-btn" @click="action('source',{id:d.id})"><ExternalLink/>打开原件</button>
        <button class="text-btn" @click="action('showSource',{id:d.id})"><FolderOpen/>所在目录</button>
       </div>
       <p class="warning" v-else>来源已经移动或不可用</p>
     </div>
     <button class="meta" @click="action('clipboard',{text:d.id},'已复制完整指纹')">SHA-256 · {{d.id.slice(0,16)}}… <Copy :size="13"/></button>
    </section>
    <section v-if="matches.length">
     <div class="section-title">相关资料</div>
     <div v-for="m in matches">
       <button class="link-row" @click="detail(m.item.id)"><FileIcon :doc="m.item"/><span>{{m.item.name}}<small>{{m.score>=25?'疑似不同版本 · ':''}}{{size(m.item.size)}} · {{date(m.item.time)}}</small></span><ChevronRight/></button>
       <button v-if="m.score>=25&&!d.groups.some(x=>x[0]==='v'&&m.item.groups.includes(x))" class="text-btn" @click="relatedVersion(m.item.id)"><GitCompare/>把两份归为版本组</button>
     </div>
    </section>
   </div>
   <template v-else-if="preview">
     <div class="panel-body full-image"><img v-if="image" :src="image" :style="{width:zoom*100+'%'}" @dblclick="zoom=zoom>1?1:2"><span v-if="busy">正在载入…</span><p class="help">{{problem}}</p></div>
     <footer>
       <button class="icon" aria-label="缩小" @click="zoom=Math.max(1,zoom-.5)"><ZoomOut/></button><button class="icon" aria-label="放大" @click="zoom=Math.min(4,zoom+.5)"><ZoomIn/></button>
       <span class="grow"/><button class="icon" aria-label="上一页" @click="page--" :disabled="page===0||busy"><ChevronLeft/></button><span v-if="pages>1" class="page-jump"><input aria-label="跳到页码" type="number" min="1" :max="pages" :value="page+1" @focus="($event.target as HTMLInputElement).select()" @change="jump" @keydown.enter="($event.target as HTMLInputElement).blur()" :disabled="busy"/> / {{pages}}</span><span v-else>1 / 1</span><button class="icon" aria-label="下一页" @click="page++" :disabled="page>=pages-1||busy"><ChevronRight/></button>
     </footer>
   </template>
   <template v-else>
     <div class="panel-body"><h3 class="break">{{d.name}}</h3><p class="help">{{media?'自动识别结果可能有误，请以原文为准。':'离线正文预览，版式以原文件为准。'}}</p>
      <pre ref="focusHit" class="transcript"><template v-for="(part,i) in highlighted"><mark v-if="i%2">{{part}}</mark><template v-else>{{part}}</template></template></pre>
     </div>
     <footer><button class="btn" @click="action('clipboard',{text:data.body},'已复制文字')"><Copy/>复制文字</button><button class="btn primary" @click="action('open',{id:d.id})">打开副本</button></footer>
   </template>
 </template>
</template>
