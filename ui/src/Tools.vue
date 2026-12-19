<script setup lang="ts">
import {ref,computed,onMounted,onUnmounted,watch} from 'vue'
import {ArrowLeftRight,MonitorSmartphone,Files,Star,ChevronRight,FolderOpen,ShieldCheck,Archive,ArchiveRestore,Trash2,EyeOff,
        Plus,RotateCcw,CircleCheck,HardDrive,Wifi,WifiOff,Monitor,Smartphone,RefreshCw,Check,Info,LockKeyhole,AlertTriangle,FileText,ArrowUp,ArrowDown} from 'lucide-vue-next'
import {state as s,main,docs,lan,lanText,connected,mobile,action,call,close,ask,panel,warn,toast,go,detail,targetScope,storage,conflicts,size,date} from './model'
import FileIcon from './FileIcon.vue'
import {Feather,Moon} from 'lucide-vue-next'
import {night,toggleNight} from './appearance'
import {quiet,systemQuiet,toggleMotion} from './motion'
const {p}=defineProps<{p:any}>()
const roots=ref<any>({roots:[]}),copy=ref(false),ip=ref(''),code=ref(''),finding=ref(false),found=ref<any[]>([])
const selected=ref(s.items.filter(i=>i.share===1).map(i=>i.id))
const original=[...selected.value]
const keyword=ref(''),only=ref('all'),working=ref(false),relocate=ref(false),candidate=ref('')
const audit=ref<any>(null)
const drafts=ref<any[]|null>(null)
async function scanDrafts(){
 working.value=true
 try{drafts.value=await call('drafts')}catch(e){warn(e)}
 finally{working.value=false}
}
async function keepDraft(d:any){
 if(working.value)return
 working.value=true
 try{
  const id=await action('keepDraft',{token:d.token,hash:d.hash},'已收藏。相同内容会合并来源，原稿仍保留。')
  if(id){await scanDrafts();detail(id)}
 }finally{working.value=false}
}
async function verify(){
 if(working.value)return
 working.value=true
 try{
  const result=await call('verify')
  audit.value=result
 }catch(e){warn(e)}
 finally{working.value=false}
}
const licenses=ref<string[]>([]),document=ref('')
const changed=computed(()=>selected.value.filter(id=>!original.includes(id)).length+original.filter(id=>!selected.value.includes(id)).length)
const choices=computed(()=>s.items.filter(i=>(!keyword.value||i.name.toLowerCase().includes(keyword.value.toLowerCase()))&&
    (only.value==='all'||(only.value==='shared')===selected.value.includes(i.id))))
const total=computed(()=>selected.value.reduce((n,id)=>n+(docs.value.get(id)?.size||0),0))
const picked=computed(()=>s.items.filter(i=>i.share===1))
const removed=computed(()=>s.items.filter(i=>i.hidden&&!i.trash).length)
const deleted=computed(()=>s.items.filter(i=>i.trash).length+s.groups.filter(i=>i.trash).length)
const unmerged=computed(()=>main.value.filter(conflicts).length+s.groups.filter(conflicts).length)
let timer:number
async function rootLoad(){try{roots.value=await call('roots')}catch(e){warn(e)}}
function switchMode(r:string[]){
 const on=r[1]!=='copy'
 ask(on?'收藏这个目录的副本？':'新文件改为仅引用？',on?'已有和后续发现的资料都会在书架中保留副本。大目录将占用更多空间。':'已收藏的副本会保留，后续新增的文件只记录在电脑上的位置。',on?'自动收藏':'仅引用',()=>rootAction('rootMode',{path:r[0],copy:on}))
}
async function rootAction(op:string,args:any={}){await action(op,args);await rootLoad()}
async function discover(){
 finding.value=true
 try{
  found.value=await call('discover')
  const free=found.value.filter(x=>x.tag==='pair')
  if(free.length===1&&!ip.value)ip.value=free[0].ip
 }catch(e){warn(e)}finally{finding.value=false}
}
async function connect(){
 if(working.value)return
 working.value=true
 try{await action('connect',{address:ip.value.trim(),code:code.value})}finally{working.value=false}
}
async function loadCredits(){
 if(!mobile)return
 if(p.id)document.value=await action('credits',{file:p.id})
 else licenses.value=await action('credits')||[]
}
onMounted(()=>{
 if(p.kind==='roots'){rootLoad();timer=window.setInterval(rootLoad,1800)}
 if(p.kind==='sync'&&mobile&&!lan.value.paired)discover()
 if(p.kind==='credits')loadCredits()
 if(p.kind==='drafts')scanDrafts()
})
onUnmounted(()=>clearInterval(timer))
function change(id:string){if(selected.value.includes(id))selected.value=selected.value.filter(x=>x!==id);else selected.value.push(id)}
async function saveScope(){
 working.value=true
 try{
  const on=selected.value.filter(id=>!original.includes(id)),off=original.filter(id=>!selected.value.includes(id))
  if(off.length&&!await targetScope(off,false))return
  if(on.length&&!await targetScope(on,true))return
  close()
 }finally{working.value=false}
}
function clear(){
 ask('清理本机临时文件？',mobile?'仅清理打开和分享时临时生成的副本。收藏、来源和另一端不受影响。':'请先退出外部编辑器。只会清理和书架副本内容一致的临时文件，改过的副本可以在「找回修改稿」中收藏。','清理缓存',async()=>{
  const n=await call('clear');toast('已清理 '+size(n))
 })
}
async function reconnect(){
 if(!candidate.value.trim())return
 if(await action('reconnect',{address:candidate.value},'正在核对原配对设备'))relocate.value=false
}
function forget(){
 ask('取消配对？','此端将停止连接并移除配对密钥。已同步的离线副本仍保留。对端也可在同步页取消配对。','取消配对',()=>action('forget',{},'已取消配对'),true)
}
function restore(){
 ask('从备份合并？','先校验全部文件，再将备份与书架合并。同一内容只存一份，已有资料继续保留。请选择可信的 TermKite 或 Shelf 备份。','选择备份',()=>action('restore'))
}
function backup(){
 ask('创建完整备份？','备份包含可读取的本地引用、收藏副本、回收站和修改记录，不含配对密钥。ZIP 未加密，请保存在私密位置。'+(mobile?'':'外部编辑的临时稿请先用「找回修改稿」收藏。'),'选择保存位置',()=>action('backup'))
}
</script>
<template>
 <div v-if="p.kind==='settings'" class="panel-body settings">
  <section class="stat-book">
   <div><b>{{main.length}}</b> 份资料</div><span>本机副本 {{size(s.items.filter(i=>i.storage==='copy').reduce((n,i)=>n+i.size,0))}}</span>
  </section>
  <div class="menu">
    <button @click="panel('sync')"><MonitorSmartphone/><span>双向同步<small>{{lanText}} · {{picked.length}} 份在同步范围内</small></span><ChevronRight/></button>
    <button v-if="!mobile" @click="panel('roots')"><FolderOpen/><span>监看目录<small>管理聊天附件、浏览器下载和网盘本地目录</small></span><ChevronRight/></button>
    <button v-if="unmerged" class="warning" @click="go('conflicts')"><AlertTriangle/><span>待核对的修改 · {{unmerged}}</span><ChevronRight/></button>
  </div>
  <div class="menu motion-menu">
   <button class="motion-choice night-choice" role="switch" :aria-checked="night" @click="toggleNight">
    <Moon/><span>夜读配色<small>仅在本机使用深色界面</small></span><i aria-hidden="true"/>
   </button>
   <button class="motion-choice" role="switch" :aria-checked="systemQuiet||quiet" :disabled="systemQuiet" @click="toggleMotion">
    <Feather/><span>减少动效<small>{{systemQuiet?'已跟随系统减少动态效果':quiet?'本机不播放转场和装饰动画':'翻开书架、收资料和交稿时播放动画'}}</small></span>
    <i aria-hidden="true"/>
   </button>
  </div>
  <div class="section-title">资料与空间</div>
  <div class="menu">
   <button @click="backup"><Archive/><span>完整备份<small>本地 ZIP，包含资料和整理记录</small></span><ChevronRight/></button>
   <button @click="restore"><ArchiveRestore/><span>从备份恢复<small>校验后合并，保留已有资料</small></span><ChevronRight/></button>
   <button v-if="!mobile" @click="panel('drafts')"><FileText/><span>找回修改稿<small>检查用外部编辑器改过的临时副本</small></span><ChevronRight/></button>
   <button @click="panel('integrity')"><ShieldCheck/><span>检查资料完整性<small>检查离线副本和本地引用，找回缺少的文件</small></span><ChevronRight/></button>
   <button @click="go('removed')"><EyeOff/><span>本机移除 · {{removed}}</span><ChevronRight/></button>
   <button @click="go('trash')"><Trash2/><span>回收站 · {{deleted}}</span><ChevronRight/></button>
   <button @click="clear"><HardDrive/><span>清理本机缓存<small>仅移除临时打开和分享用的副本</small></span><ChevronRight/></button>
  </div>
  <div class="section-title">关于 TermKite</div>
  <div class="menu">
   <button @click="mobile?panel('credits'):action('credits')"><FileText/><span>开源许可与第三方声明</span><ChevronRight/></button>
  </div>
  <p class="help">TermKite 1.1.0-beta.2 · {{mobile?'Android':'Windows x64'}} · {{s.device}}<br>资料保存在本机。卸载应用或清除应用数据前，请先创建备份。{{mobile?'':'快捷键 Ctrl K 搜索，Ctrl O 收资料，Ctrl V 粘贴。'}}</p>
 </div>
 <div v-else-if="p.kind==='drafts'" class="panel-body form">
   <p class="help">曾用「打开副本」在 Word 等应用里继续修改？先在编辑器里保存并关闭文件，再检查本机临时副本。收进书架后才能一起备份。</p>
   <button class="btn wide" :disabled="working" @click="scanDrafts"><RefreshCw/>{{working?'正在核对文件…':'重新检查'}}</button>
   <section v-if="drafts">
     <div class="section-title">{{drafts.length?'待收藏 · '+drafts.length+' 份':'没有需要找回的副本'}}</div>
     <article class="saved-group" v-for="d in drafts"><b class="break">{{d.name}}</b>
      <p v-if="d.problem" class="help warning">{{d.problem}}</p>
      <template v-else>
       <p class="help">{{d.edited?'内容有修改':'书架中缺少这份副本'}} · {{size(d.size)}} · {{date(d.time,true)}}<br>SHA-256 · {{d.hash.slice(0,12)}}</p>
       <button class="btn primary" @click="keepDraft(d)" :disabled="working"><Plus/>收进书架</button>
      </template>
     </article>
   </section>
   <p class="help">另存到其他文件夹的资料，请在收件箱中选择或拖入。可以把两版一起选中，归入版本组。</p>
 </div>
 <div v-else-if="p.kind==='integrity'" class="panel-body form">
   <p class="help">逐份比对 SHA-256 指纹。损坏的副本会单独保留。如果原件与收录时一致，TermKite 会从原件重新收藏。依照文件数量和大小，检查可能需要几分钟。</p>
   <button class="btn primary wide" @click="verify" :disabled="working"><ShieldCheck/>{{working?s.pulse.work||'正在核对…':audit?'重新检查':'开始检查'}}</button>
   <template v-if="audit&&!working">
    <div class="stat-book"><div>检查了 <b>{{audit.count}}</b> 份</div><span>{{audit.problems.length?'待找回 '+audit.problems.length+' 份':'全部可用'}}</span></div>
    <p>有效副本 {{audit.copies}} 份 · 有效引用 {{audit.refs}} 份</p>
    <p v-if="audit.repaired">已从原件修复 {{audit.repaired}} 份副本。</p>
    <template v-if="audit.problems.length">
     <p class="help">请找回来源文件后再检查，可从备份合并或从已配对设备重新同步。下方列出上次检查时的问题。</p>
     <div class="cluster wrap"><button class="btn" @click="restore">从备份恢复</button><button class="btn" v-if="lan.paired" @click="action('sync',{},'已请求同步')">立即同步</button></div>
     <button class="link-row" v-for="e in audit.problems" :key="e.id" @click="detail(e.id)"><FileIcon :doc="docs.get(e.id)"/><span>{{docs.get(e.id)?.name}}<small>{{e.reason}}</small></span><ChevronRight/></button>
    </template>
   </template>
 </div>
 <div v-else-if="p.kind==='sync'" class="panel-body settings">
   <section class="pair-card">
     <div class="pair-state"><span><component :is="mobile?Monitor:Smartphone"/></span><div><h3>{{lan.paired?lanText:mobile?'连接电脑':'连接手机'}}</h3>
      <p>{{lan.paired?'最近成功 · '+date(lan.last,true):'在同一局域网或手机热点下使用'}}</p></div></div>
     <template v-if="!lan.paired">
       <template v-if="!mobile">
        <p v-if="!lan.code" class="help">在手机打开 TermKite，点顶部的「本机使用」。生成配对码后，选择这台电脑并输入号码。</p>
        <div v-else>
         <b class="pair-code">{{lan.code.slice(0,4)}} {{lan.code.slice(4)}}</b>
         <p>剩余 {{Math.floor(lan.remain/60)}} 分 {{lan.remain%60}} 秒 · 请勿转发</p>
         <p class="help">手机没找到电脑时，手动输入下方地址。<br><b v-for="addr in lan.ips" class="ip">{{addr}}</b><span v-if="!lan.ips?.length">没有可用的局域网地址，请检查网络。</span></p>
        </div>
        <button class="btn primary wide" @click="action('offer')">{{lan.code?'重新生成':'生成配对码'}}</button>
        <button v-if="lan.code" class="text-btn" @click="action('forget')">停止等待</button>
       </template>
       <form v-else class="form" @submit.prevent="connect">
        <p class="help">电脑打开 TermKite → 连接手机 → 生成配对码。请先检查下方的同步范围。</p>
        <button class="text-btn" type="button" :disabled="finding" @click="discover"><RefreshCw :class="{spin:finding}"/>{{finding?'正在寻找电脑':'重新查找附近电脑'}}</button>
        <div v-if="found.length" class="cluster wrap"><button type="button" class="chip" v-for="f in found" @click="ip=f.ip">{{f.ip}}{{f.tag==='pair'?' · 待配对':''}}</button></div>
        <label>电脑地址<input v-model="ip" placeholder="例如 192.168.1.8" inputmode="decimal" autocapitalize="none"></label>
        <label>配对码<input v-model="code" autocomplete="off" inputmode="numeric" maxlength="9" placeholder="电脑上的 8 位数字"></label>
        <small class="help">配对后，手机会发送已选的 {{picked.length}} 份资料（{{size(picked.reduce((n,i)=>n+i.size,0))}}）。可先在下方调整范围。</small>
        <button class="btn primary" :disabled="!ip.trim()||code.replace(/\s/g,'').length!==8||working||lan.state==='connecting'">{{lan.state==='connecting'?'正在核对…':'配对并同步'}}</button>
       </form>
     </template>
     <template v-else>
      <div v-if="lan.state==='working'" class="progress"><p class="truncate">{{lan.stage}}</p><progress :value="lan.total?lan.done:undefined" :max="lan.total||1"/><p v-if="lan.total">{{size(lan.done)}} / {{size(lan.total)}}</p></div>
      <p v-else-if="lan.state==='waiting'">已请求同步，请保持手机应用在前台。</p>
      <div class="traffic" v-else><span><ArrowUp/>发送 {{lan.up}} 项 · {{size(lan.outBytes)}}</span><span><ArrowDown/>接收 {{lan.down}} 项 · {{size(lan.inBytes)}}</span></div>
      <p v-if="lan.resumed&&lan.state!=='working'" class="help">本次续传已复用 {{size(lan.resumed)}}</p>
      <button class="btn primary wide" :disabled="lan.state==='working'" @click="action('sync',{},'已请求同步')"><RefreshCw/>{{lan.state==='error'?'重试':'立即同步'}}</button>
     </template>
   </section>
   <p v-if="lan.reason" class="help warning">{{lan.reason}}</p>
   <p v-if="lan.finding" class="help warning">{{lan.finding}}</p>
   <div class="section-title">哪些会同步</div>
   <div class="menu">
    <button @click="panel('scope')"><Files/><span>选择资料<small>{{picked.length}} 份 · {{size(picked.reduce((n,i)=>n+i.size,0))}}</small></span><ChevronRight/></button>
    <button @click="action('auto',{value:!s.auto})"><ArrowLeftRight/><span>自动加入新收藏<small>{{s.auto?'新保存的副本会加入同步范围':'新收藏默认仅留在本机'}}</small></span><i :class="['toggle',{on:s.auto}]"/></button>
   </div>
   <p class="help">仅同步已选副本及关联的书架、资料包、标签、备注、来源名称、截止时间、选稿和交稿记录。电脑监看目录的本地引用不会自动发出。</p>
   <div class="section-title"><span><LockKeyhole/> 本地加密连接</span></div>
   <p class="help">应用打开时自动同步。手机回到前台会补传未完成的文件。断网可继续使用本机资料。若连接失败，请检查网络隔离和 Windows 专用网络防火墙权限。</p>
   <div v-if="!mobile&&lan.paired" class="help">本机地址 <b v-for="addr in lan.ips" class="ip">{{addr}}</b></div>
   <button v-if="mobile&&lan.paired&&!relocate" class="text-btn" @click="relocate=true;candidate=lan.address">电脑地址变了？</button>
   <form v-if="mobile&&lan.paired&&relocate" class="form" @submit.prevent="reconnect">
     <label>新的电脑地址<input v-model="candidate" inputmode="decimal" autocapitalize="none" placeholder="电脑同步页的 IPv4 地址"></label>
     <p class="help">仅在验证通过后更新地址，保留原有配对和同步范围。</p>
     <div class="cluster"><button type="submit" class="btn primary">验证并连接</button><button type="button" class="btn" @click="relocate=false">取消</button></div>
   </form>
   <p v-if="lan.paired" class="help">已配对设备 {{lan.device}} · {{lan.address}}<br>证书指纹 {{lan.fingerprint}}…</p>
   <button v-if="lan.paired" class="text-btn danger" @click="forget">取消配对</button>
 </div>
 <template v-else-if="p.kind==='scope'">
   <div class="panel-body form">
    <p class="help">勾选的资料会在两端保存副本。取消勾选会暂停该资料的同步，不删除任一端已有副本。</p>
    <input v-model="keyword" placeholder="筛选文件名">
    <div class="switch"><button v-for="(v,k) in {all:'全部',shared:'已选',local:'未选'}" :class="{active:only===k}" @click="only=String(k)">{{v}}</button></div>
    <div class="pick-list">
      <button v-for="d in choices" @click="change(d.id)"><FileIcon :doc="d"/><span>{{d.name}}<small>{{size(d.size)}} · {{storage(d)}}{{d.trash?" · 回收站":d.hidden?" · 本机移除":""}}</small></span><i :class="['check',{chosen:selected.includes(d.id)}]"><Check v-if="selected.includes(d.id)"/></i></button>
    </div>
    <p v-if="!choices.length" class="help">没有符合条件的资料。</p>
   </div>
   <footer><span class="grow">{{selected.length}} 份 · {{size(total)}}</span><button class="btn primary" :disabled="!changed||working" @click="saveScope">{{working?'正在保存…':'保存范围'}}</button></footer>
 </template>
 <div v-else-if="p.kind==='roots'" class="panel-body settings">
  <p class="help">选择实际存放下载文件的目录。可按住 Ctrl 多选，也能分次添加。TermKite 会先扫描已有资料，打开期间定期补扫新文件。</p>
  <div class="switch wide"><button :class="{active:!copy}" @click="copy=false">本机引用</button><button :class="{active:copy}" @click="copy=true">自动收藏副本</button></div>
  <p class="help">{{copy?'包括已有文件，将额外占用磁盘空间。来源删除后仍可打开。':'只建索引，不复制文件。来源改变后可能不可用，重要资料请收藏副本。'}}</p>
  <button class="btn primary wide" @click="rootAction('folders',{copy})"><FolderOpen/>选择目录</button>
  <div class="section-title">已监看 {{roots.roots.length}} 个目录<button class="text-btn" @click="rootAction('scan')"><RefreshCw/>立即补扫</button></div>
  <div class="root" v-for="r in roots.roots"><b class="break">{{r[0]}}</b><div class="cluster"><span class="grow">{{r[1]==='copy'?'收藏副本':'本机引用'}}</span><button class="text-btn" @click="switchMode(r)">{{r[1]==='copy'?'改为引用':'改为收藏'}}</button><button class="text-btn" @click="ask('停止监看此目录？','已收录的资料保持原样，之后的变化不再收录。','停止监看',()=>rootAction('rootRemove',{path:r[0]}))">停止监看</button></div></div>
  <p class="help">{{roots.status||'等待新文件'}} · 已检查 {{roots.checked||0}} 份<br>本次运行新增 {{roots.added||0}} 份，跳过 {{roots.skipped||0}} 份</p>
  <p class="warning" v-if="roots.warn">{{roots.warn}}</p>
  <p class="help">只读取本地常见文档、图片、音视频和压缩包。临时文件、系统目录、符号链接和仅在线的占位文件可能被跳过。</p>
 </div>
 <div v-else-if="p.kind==='credits'" class="panel-body menu">
  <button v-for="f in licenses" @click="panel('credits',{id:f})"><FileText/><span>{{f}}</span><ChevronRight/></button>
  <pre class="transcript" v-if="document">{{document}}</pre>
 </div>
</template>
