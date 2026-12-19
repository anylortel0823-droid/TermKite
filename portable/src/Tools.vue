<script setup lang="ts">
import {computed,ref,onMounted} from 'vue'
import {ArrowLeftRight,Archive,ArchiveRestore,ChevronRight,FileText,Trash2,EyeOff,Feather,Moon,Star,ShieldCheck,RefreshCw,TriangleAlert,Share,CloudOff,BookOpen,CheckCheck,LibraryBig,Smartphone} from 'lucide-vue-next'
import {state as s,action,main,go,ask,toast,panel,conflicts,date,reload,size,reset} from './model'
import {bookReopened,memoryOnly} from './web/store'
import {embedded,lite} from './web/embedded'
import {working,backupDate,needsBackup,offlineState,estimate,requestSpace,deviceStorage} from './web/engine'
const {p}=defineProps<{p:any}>()
import {night,toggleNight} from './appearance'
import {quiet,systemQuiet,toggleMotion} from './motion'
const removed=computed(()=>s.items.filter(x=>x.hidden&&!x.trash).length)
const trash=computed(()=>s.items.filter(x=>x.trash).length+s.groups.filter(x=>x.trash).length)
const pending=computed(()=>[...s.groups,...main.value].filter(i=>conflicts(i)).length)
const local=computed(()=>s.items.filter(i=>i.storage==='copy'))
const selected=computed(()=>s.items.filter(i=>p.ids?.includes(i.id)))
const audit=ref<any>()
const credits=ref(''),typed=ref(''),pasteOpen=ref(false)
function licenseText(){
 try{credits.value=credits.value?'':new TextDecoder().decode(embedded('notices'))}catch(e:any){toast(e.message)}
}
async function importText(){
 const text=typed.value.trim()
 if(!text)return
 ask('合并这份备份文字？','请仅恢复自己信任的资料。会合并记录、附件、清单和回收站。','合并备份',async()=>{
   if(await action('restoreText',{text})){typed.value='';await reload();go('shelves')}
 })
}
onMounted(()=>estimate())
async function restore(){
 ask('从备份合并？','选择自己的 TermKite 或 Shelf 备份 ZIP，不用解压。会保留不同修改，合并文件、归类、清单和回收站记录。','选择备份',async()=>{
   const ok=await action('restore')
   if(ok){await reload();go('shelves')}
 })
}
function save(){
 ask('创建完整备份？','包含本机全部可用副本、回收站与修改记录。文件没有加密，请保存到私密位置。','生成备份',()=>action('backup'))
}
function handoff(){
 ask('带到自己的另一台设备？','包含所选资料、相关集合的简介、标签、来源和修改历史。要交给老师请改用「导出副本」。','生成交接包',()=>action('handoff',{ids:p.ids}))
}
function demo(campus:boolean){
 ask('将虚构课程加到书架？',campus?'载入 6 门课程和 16 份资料。示例会并入当前库。':'载入 15 份题目、截图和文档。试试搜索「分组表」。','载入示例',async()=>{
   const ok=await action('sample',{campus})
   if(ok){await reload();go(campus?'shelves':'packs')}
 })
}
async function verify(){
 audit.value=await action('verify')
}
async function keep(){const ok=await requestSpace();toast(ok?'浏览器已授予持久存储，仍建议备份。':'浏览器尚未授予持久存储。请定期备份。')}
</script>
<template>
 <div class="panel-body browser-tools" v-if="p.kind==='settings'">
  <section class="web-plate"><small>TERMKITE　 /　{{lite?'LITE':'PORTABLE'}}</small><h3>{{main.length}} 份资料</h3>
   <span>{{memoryOnly?'本次暂存':'本机副本'}} {{size(local.reduce((n,i)=>n+i.size,0))}} · {{offlineState}}</span>
  </section>
  <p class="help web-message warning" v-if="memoryOnly">当前工具没有开放本机资料库。只可暂存，退出或刷新后会清空。请先测试导出，再决定是否继续使用。</p>
  <p class="help web-message" v-else><b>{{bookReopened?'已读回本地书架。':'先用示例测试关闭再打开。'}}</b>资料保存在当前浏览器或查看器里，HTML 文件本身不会改变。请固定使用同一工具和文件。先导出一份备份，确认能从「文件」或下载目录找到。</p>
  <div class="menu motion-menu">
   <button class="motion-choice night-choice" role="switch" :aria-checked="night" @click="toggleNight">
    <Moon/><span>夜读配色<small>仅在本机使用深色界面</small></span><i aria-hidden="true"/>
   </button>
   <button class="motion-choice" role="switch" :aria-checked="systemQuiet||quiet" :disabled="systemQuiet" @click="toggleMotion">
    <Feather/><span>减少动效<small>{{systemQuiet?'跟随系统设置':quiet?'保持静止':'翻书、收资料和交稿时播放动画'}}</small></span><i aria-hidden="true"/>
   </button>
  </div>
  <div class="section-title">资料与空间</div>
  <div class="menu">
   <button @click="panel('sync')"><ArrowLeftRight/><span>传资料与备份<small>用备份在自己的设备间合并</small></span><ChevronRight/></button>
   <button @click="save" :disabled="!!working"><Archive/><span>创建完整备份<small>{{backupDate?'上次生成 · '+date(backupDate,true)+(needsBackup?' · 之后有更新':''):'未生成过备份'}}</small></span><ChevronRight/></button>
   <button @click="restore" :disabled="!!working"><ArchiveRestore/><span>从备份恢复</span><ChevronRight/></button>
   <button @click="panel('integrity')"><ShieldCheck/><span>检查副本完整性<small>{{deviceStorage}}</small></span><ChevronRight/></button>
   <button @click="go('conflicts')" v-if="pending"><TriangleAlert/><span>待核对的修改 · {{pending}}</span><ChevronRight/></button>
   <button @click="go('star')"><Star/><span>星标资料</span><ChevronRight/></button>
   <button @click="go('removed')"><EyeOff/><span>本机移除 · {{removed}}</span><ChevronRight/></button>
   <button @click="go('trash')"><Trash2/><span>回收站 · {{trash}}</span><ChevronRight/></button>
   <button @click="panel('credits')"><FileText/><span>隐私、许可与说明</span><ChevronRight/></button>
  </div>
  <p class="help">单文件版 1.1.0-portable.1 · 更换查看器、移动文件、清理浏览数据或卸载可能使资料不可见。请保留独立备份。</p>
 </div>
 <div class="panel-body browser-tools" v-else-if="p.kind==='sync'||p.kind==='scope'">
  <section class="web-plate">
    <small>TERMKITE　 /　TRANSFER</small><h3>{{p.ids?'带走所选资料':'同一份课，两边接着做'}}</h3>
    <span>用 .shelf.zip 手动合并，保留不同修改。</span>
  </section>
  <p v-if="memoryOnly" class="help web-message warning">仅本次暂存，退出或刷新前请先导出并核对备份。</p>
  <p v-else class="help web-message">此版使用本地文件交换，没有自动配对。用自己的设备互传备份，不要将它用于交作业。</p>
  <template v-if="p.ids">
   <div class="section-title">所选 {{selected.length}} 份 · {{size(selected.reduce((n,i)=>n+i.size,0))}}</div>
   <p class="help">包含所选文件和关联的课程、标签、来源、备注及历史。未选的同组文件不会随包带走。建议在另一端使用相同或更新版本。</p>
   <button class="btn primary wide" @click="handoff" :disabled="!!working"><ArrowLeftRight/>导出交接包</button>
  </template>
  <template v-else>
   <div class="section-title">01　从其他设备导入</div>
   <p class="help">在另一端「设置与备份」创建完整备份。把备份 ZIP 保存在本机，直接选择，备份不用解压。</p>
   <button class="btn primary wide" @click="restore" :disabled="!!working"><ArchiveRestore/>从备份恢复</button>
   <div class="section-title">02　把成果带到另一端</div>
   <p class="help">在另一端选择「从备份恢复」。只传部分资料时，在资料包的「···」菜单中选择「把这个集合带到电脑」。</p>
   <button class="btn wide" @click="save" :disabled="!!working"><Archive/>创建完整备份</button>
   <button class="text-btn backup-switch" :aria-expanded="pasteOpen" @click="pasteOpen=!pasteOpen">从备份文字恢复</button>
   <div v-if="pasteOpen" class="backup-input">
    <p class="help">仅在查看器无法选文件时使用。粘贴另一端生成的完整备份文字，支持 1 MB 以内的小备份。</p>
    <textarea v-model="typed" aria-label="备份文字" maxlength="1500000" spellcheck="false" autocapitalize="off" autocomplete="off" placeholder="TermKite-v1.…"/>
    <button class="btn primary wide" :disabled="!!working||!typed.trim()" @click="importText">核对并恢复</button>
   </div>
   <div class="section-title">用虚构资料试一遍</div>
   <div class="menu">
    <button @click="demo(true)" :disabled="!!working"><LibraryBig/><span>六门课的书架<small>实验、设计、排练与调研</small></span><ChevronRight/></button>
    <button @click="demo(false)" :disabled="!!working"><BookOpen/><span>数分第五次作业<small>核对题目和提交稿</small></span><ChevronRight/></button>
   </div>
  </template>
  <p class="help">备份不含配对凭证。ZIP 未加密，请保存在私密位置。单个文件上限 100 MB，每包副本合计上限 256 MB。如果生成多份，请全部保存并逐份恢复。</p>
 </div>
 <div v-else-if="p.kind==='integrity'" class="panel-body browser-tools">
   <div class="section-title">{{deviceStorage}}</div>
   <p class="help">逐份检查已落地副本的 SHA-256 指纹。检查只读取资料，不会删除或覆盖文件。</p>
   <button class="btn primary wide" @click="verify" :disabled="!!working">{{working||'检查本机副本'}}</button>
   <section v-if="audit" class="audit-note"><b>已核对 {{audit.count}} 份 · {{audit.issues.length?'异常 '+audit.issues.length+' 份':'全部可读'}}</b><p v-for="name in audit.issues" class="break">{{name}}</p></section>
   <p v-if="local.length<s.items.length" class="warning">另有 {{s.items.length-local.length}} 份记录缺少副本，请从完整备份补齐。</p>
   <button v-if="!memoryOnly" class="btn wide" @click="keep">请求浏览器保留本机数据</button>
   <p class="help">浏览器自行决定是否保留。重要资料请另存一份完整备份。</p>
 </div>
 <div v-else class="panel-body browser-tools">
   <h3>TermKite 学期风筝</h3>
   <p>单文件{{lite?'轻量':''}}版 · 1.1.0-portable.1</p>
   <p>界面、示例和处理组件都在这一个 HTML 中。收集、检索和预览在本机完成。使用外部链接、分享或导出时，所选的应用会接收相应资料。</p>
   <p>只在可信工具中打开来自可信来源的 HTML。使用第三方查看器时，其存储隔离和隐私规则由该工具决定。同一工具里请避免打开来历不明的网页文件。</p>
   <div class="section-title">开源许可</div>
   <p>自有代码按 MIT 许可提供。Vue、Lucide、思源宋体、PDF.js 等分别保留上游声明。完整版还含 ONNX Runtime 和 RapidOCR 的识别模型。</p>
   <button class="text-btn" :aria-expanded="!!credits" @click="licenseText">{{credits?'收起许可':'查看完整声明与许可'}}</button>
   <pre class="full-notices" v-if="credits">{{credits}}</pre>
 </div>
</template>
