import type {Item} from './model'

export type CheckItem={label:string;done:boolean}
const marker='【核对清单】\n', activity='【完成清单】\n'

// The editable list is a readable, versioned section of the existing note.
// Earlier clients can still read it, export it, and retain both offline edits.
export function splitPlan(text=''):{body:string;checks:CheckItem[];activity:boolean}{
 const none={body:text,checks:[] as CheckItem[],activity:false}
 const start=Math.max(text.lastIndexOf(marker),text.lastIndexOf(activity))
 if(start<0||start!==0&&text.slice(start-2,start)!=='\n\n')return none
 const checks:CheckItem[]=[]
 for(const line of text.slice(start+marker.length).split('\n')){
  const m=/^- \[([ xX])\] (.+)$/.exec(line)
  if(!m||!m[2].trim()||checks.some(i=>i.label===m[2]))return none
  checks.push({label:m[2],done:m[1]!==' '})
 }
 return {body:text.slice(0,Math.max(0,start-2)),checks,activity:text.startsWith(activity,start)}
}
export function listTask(g:Item){
 return !!g&&g.kind==='p'&&!g.current&&!g.handed&&splitPlan(g.note).activity
}
export function joinPlan(body:string,checks:CheckItem[],only=false){
 if(!checks.length)return body
 return (body?body+'\n\n':'')+(only?activity:marker)+checks.map(c=>'- ['+(c.done?'x':' ')+'] '+c.label).join('\n')
}
// Only offer a reviewable union when every task and the note text match.
// In particular, never guess how a renamed or deleted task should be merged.
export function combineChecks(values:string[]=[]){
 if(values.length<2)return ''
 const plans=values.map(splitPlan),first=plans[0]
 if(!first.checks.length||!plans.every(plan=>plan.body===first.body&&plan.activity===first.activity&&
   plan.checks.length===first.checks.length&&plan.checks.every((c,i)=>c.label===first.checks[i].label)))return ''
 const result=first.checks.map((c,i)=>({label:c.label,done:plans.some(plan=>plan.checks[i].done)}))
 return joinPlan(first.body,result,first.activity)
}
export function labels(rows:CheckItem[]){return rows.map(row=>row.label).join('\n')}
export function makeChecks(value:string,original:CheckItem[]=[]){
 const done=new Set(original.filter(i=>i.done).map(i=>i.label))
 return [...new Set(value.split(/\r?\n/).map(s=>s.trim()).filter(Boolean))]
   .map(label=>({label,done:done.has(label)}))
}

// Suggestions only. Students can combine, change or discard individual lines.
export const examples=[
 ['实验实训','核对实验条件和单位','保留原始数据','整理图表和误差分析','附上实验报告'],
 ['论文研读','明确研究问题','核对引文和页码','整理参考文献','检查正文格式'],
 ['设计作品','核对尺寸与色彩模式','整理可编辑源文件','导出成图或展板','补齐设计说明'],
 ['编程项目','放入源码与依赖说明','检查示例数据','验证运行步骤','移除个人路径与密钥'],
 ['小组汇报','核对成员和分工','合并演示文稿','准备讲稿','计时彩排'],
 ['调研访谈','整理访谈提纲','核对使用授权','隐去受访者个人信息','整理调研报告'],
 ['口语与表演','核对选段与时长','试听录音或录像','附上台词或曲谱','确认文件格式'],
 ['练习与订正','核对题号和更正通知','检查解答与步骤','按要求命名'],
 ['课程实习','确认实习要求','整理过程记录','补齐评价表','完成总结']
]

export const normalize=(s:string)=>(s||'').normalize('NFKC').toLowerCase().trim()
const code=/^([a-z]{1,12})[ ._\-–—]*([0-9]{1,8}[a-z]?)$/
export function aliases(s:string){
 return normalize(s).split(/[，,、;；\n]+/).flatMap(part=>{
  const phrase=part.trim(),words=phrase.split(/\s+/)
  if(words.length>1&&(words.every(w=>/[\u3400-\u9fff]/.test(w))||words.every(w=>code.test(w))))return words
  return [phrase]
 }).filter(Boolean)
}
function matches(text:string,key:string){
 if(key.length<2)return false
 const course=key.match(code)
 if(course){
  const pattern=new RegExp('(^|[^a-z0-9])'+course[1]+'[ ._–—-]*'+course[2]+'(?![a-z0-9])')
  return pattern.test(text)
 }
 if(!/[a-z0-9]/.test(key))return text.includes(key)
 if(/^[0-9]+$/.test(key)&&key.length<4)return false
 let at=-1
 while((at=text.indexOf(key,at+1))>=0){
  const before=at?text[at-1]:'',after=text[at+key.length]||''
  if(/^[a-z0-9]/.test(key)&&/[a-z0-9]/.test(before))continue
  if(/[a-z0-9]$/.test(key)&&/[a-z0-9]/.test(after))continue
  return true
 }
 return false
}
export function matchesShelf(g:Item,q:string){
 const text=normalize(q)
 if(!text)return true
 return normalize(g.name+' '+g.alias).includes(text)||
  !!text.match(code)&&[g.name,...aliases(g.alias)].some(k=>matches(normalize(k),text))
}
export function recommend(books:Item[],d:Item,body=''){
 const title=normalize(d.name+' '+d.tags.join(' '))
 const extra=normalize([d.note,...d.sources,body].join(' '))
 const results:{book:Item;reason:string;score:number}[]=[]
 for(const g of books){
  if(g.kind!=='b'||d.groups.includes(g.id))continue
  const base=normalize(g.name).split(/\s+·\s+/)[0]
  const keys=new Set([normalize(g.name),base,...aliases(g.alias)])
  let best=0,reason=''
  for(const key of keys){
    const importance=matches(title,key)?200:matches(extra,key)?100:0
    if(!importance)continue
    const score=importance+(code.test(key)?60:Math.min(key.length,50))
    if(score>best){best=score;reason=key}
  }
  if(best)results.push({book:g,reason,score:best})
 }
 results.sort((a,b)=>b.score-a.score)
 return results.filter(x=>x.score===results[0]?.score)
}

export function specialty(ext:string){
 if(/^(dwg|dxf|stp|step|iges|igs|stl|3dm|sldprt|sldasm|skp|rvt|blend|fbx|glb|gltf|psd|ai|indd|fig|xd|eps|svg|procreate|sai|kra|afdesign)$/.test(ext))return 'design'
 if(/^(m4a|mp3|mp4|mov|wav|aac|flac|ogg|opus|webm|mkv|avi|mid|midi|mxl|mscz|abc|ly|musicxml|srt|vtt|lrc|textgrid)$/.test(ext))return 'media'
 if(/^(r|rmd|qmd|rtex|sql|sas|do|jl|m|ino|ipynb|go|rs|swift|kt|kts|dart|cs|scala|lua|hs|cpp|c|h|hpp|cc|cxx|f90|asm|vhd|sv|v|jsx|tsx|vue|py|java|js|ts|toml|yaml|yml|xml|css|html?|jsonl?|geojson|fasta|fa|cif|mol|dta|sav|zsav|opju|mat|rds|rdata|sps|shp|qgz|gpx|kml)$/.test(ext))return 'code'
 if(/^(zip|rar|7z)$/.test(ext))return 'zip'
 return ''
}
