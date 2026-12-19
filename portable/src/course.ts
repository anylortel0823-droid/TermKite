import {computed,ref,onMounted,onUnmounted} from 'vue'
import {listTask,splitPlan} from './study'
import {type Item, liveGroups, docs, conflicts, ask, patch, call, warn, action} from './model'

export const plates=['wave','stair','pen','wire','bust','orbit','pine','clay','blue','sage','ochre','plum','botany','sonata','arcade','flask','scales','atlas']
export const plateNames=['曲面','阶梯','飞笔','线路','雕塑','星轨','松山','钟楼','白帆','柳岸','石桥','远塔','草木','弦乐','拱廊','实验','天平','经纬']
export const modern=(key:string)=>plates.indexOf(key)>=12||plates.slice(0,6).includes(key)
export function draft(g:Item){
 if(!g?.current)return
 const f=docs.value.get(g.current)
 return f&&!f.hidden&&!f.trash&&f.groups.includes(g.id)?f:undefined
}
export function statusOf(g:Item):'check'|'done'|'changed'|'todo'|'plain'{
 if(conflicts(g))return 'check'
 if(listTask(g))return splitPlan(g.note).checks.every(c=>c.done)?'done':'todo'
 if(g.handed){
   if(g.handed.split('@')[0]!==g.current||!draft(g))return 'changed'
   return 'done'
 }
 return g.due||g.current?'todo':'plain'
}
export const pendingTask=(g:Item)=>statusOf(g)!=='done'&&!!(g.due||g.current||g.handed||listTask(g))
export const tasks=computed(()=>liveGroups.value.filter(g=>g.kind==='p'&&pendingTask(g))
 .sort((a,b)=>(+a.due||Infinity)-(+b.due||Infinity)||b.updated-a.updated))
const pad=(i:number)=>String(i).padStart(2,'0')
export const toLocal=(stamp:string|number)=>{
 if(!Number(stamp))return ''
 const d=new Date(Number(stamp))
 return d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate())+'T'+pad(d.getHours())+':'+pad(d.getMinutes())
}
export function absolute(local:string){
 if(!local)return ''
 const value=new Date(local).getTime()
 if(!Number.isFinite(value)||local.slice(0,16)!==toLocal(value)||+local.slice(0,4)<2000||+local.slice(0,4)>2199)throw Error('请检查截止日期和时间')
 return String(value)
}
export function deadline(stamp:string,now:number,exact=false){
 if(!stamp)return '未设截止时间'
 const date=new Date(+stamp), today=new Date(now), t=pad(date.getHours())+':'+pad(date.getMinutes())
 const diff=Date.UTC(date.getFullYear(),date.getMonth(),date.getDate())-Date.UTC(today.getFullYear(),today.getMonth(),today.getDate())
 const day=diff===0?'今天':diff===86400000?'明天':diff===-86400000?'昨天':''
 const fixed=(date.getFullYear()!==today.getFullYear()?date.getFullYear()+'年':'')+(date.getMonth()+1)+'月'+date.getDate()+'日'
 return (!exact&&day?day:fixed+(exact?' 周'+'日一二三四五六'[date.getDay()]:''))+' '+t
}
export function clock(){
 const time=ref(Date.now())
 const tick=()=>{time.value=Date.now()}
 let handle:number
 onMounted(()=>{handle=window.setInterval(tick,15000);document.addEventListener('visibilitychange',tick)})
 onUnmounted(()=>{clearInterval(handle);document.removeEventListener('visibilitychange',tick)})
 return time
}
export function phase(g:Item,time:number){
 const s=statusOf(g)
 if(s==='check')return '有修改待核对'
 if(s==='changed')return '选稿有变 · 请核对'
 if(s==='done')return listTask(g)?'已完成':'已交'
 if(g.due&&+g.due<=time)return '已过截止时间'
 if(s==='plain')return '资料包'
 if(listTask(g))return '待完成'
 return !g.current?'待选提交稿':'待交'
}
export function logSubmission(g:Item){
 if(listTask(g))return
 const rev=g.rev,done=statusOf(g)==='done',d=draft(g)
 if(!done&&!d)return
 ask(done?'改回待交？':'确认这份已经交了？',done?'这会撤回本次标记，文件和选稿都会保留。':
 '「'+d.name+'」 · '+d.id.slice(0,8)+'。请先确认老师或提交平台已收到。这里只记录状态，不会替你发送。',done?'撤回标记':'确认已交',
 ()=>patch([g.id],{handed:done?'':'confirm'},done?'已改回待交':'',{base:rev}))
}
export function saveCalendar(g:Item){
 const req={id:g.id,base:g.rev,calendar:true}
 ask('导出日历提醒？','日历文件只包含作业名称、截止时间、事件标识和提前一小时提醒。用日历应用导入后生效，实际提醒取决于日历设置。更改截止时间后请手动更新日历。','导出 .ics',
  async()=>{try{const name=await call('outName',req);await action('save',{...req,name})}catch(e){warn(e)}})
}
