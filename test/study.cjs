// Pure frontend rules, using the same TypeScript sources as the packaged UI.
const fs=require('node:fs'),assert=require('node:assert/strict'),path=require('node:path')
const ts=require('../ui/node_modules/typescript')
const source=fs.readFileSync(path.join(__dirname,'../ui/src/study.ts'),'utf8')
const js=ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2020}}).outputText
const study={}
new Function('exports',js)(study)
const {splitPlan,joinPlan,combineChecks,makeChecks,listTask,recommend,matchesShelf}=study
const sample=makeChecks('比例尺\n图例\n图例\n\n口头说明')
assert.equal(sample.length,3)
const template=joinPlan('工作室二组',sample)
const one=template.replace('[ ] 比例尺','[x] 比例尺')
const two=template.replace('[ ] 图例','[x] 图例')
assert.equal(combineChecks([one,two]),one.replace('[ ] 图例','[x] 图例'))
for(const changed of [two.replace('二组','四组'),two.replace('图例','图版'),two.replace('核对','完成'),two.slice(0,-11),'正文',''])
 assert.equal(combineChecks([one,changed]),'')
assert.equal(splitPlan('普通笔记\n【核对清单】\n- [ ] 不要吞掉文字').checks.length,0)
assert.equal(splitPlan('【完成清单】\n- [ ] A\n- [ ] A').checks.length,0)
const checked=splitPlan(one).checks
assert(!makeChecks('测量比例尺',checked)[0].done)
assert(makeChecks('图例\n比例尺',checked)[1].done)
for(const active of [true,false]){
 const note=joinPlan('abc',checked,active)
 assert.equal(listTask({kind:'p',note}),active)
 assert(!listTask({kind:'p',note,current:'a'}))
 const fields=splitPlan(note)
 assert.equal(joinPlan(fields.body,fields.checks,fields.activity),note)
}
const courses=[
 {kind:'b',id:'1',name:'建筑设计 · 周一班',alias:'设计课、ARCH-204'},
 {kind:'b',id:'2',name:'建筑设计 · 周二班',alias:'设计课、ARCH-206'},
 {kind:'b',id:'3',name:'图像设计',alias:'Visual Design'},
 {kind:'b',id:'4',name:'人工智能',alias:'AI、CS-101'},
 {kind:'b',id:'5',name:'听力练习',alias:'Écoute、Listening'},
 {kind:'b',id:'6',name:'民法总论',alias:'民总、LAW 110'}]
const results=(name,body='')=>recommend(courses,{name,tags:[],note:'',sources:[],groups:[]},body).map(r=>r.book.id)
assert.deepEqual(results('设计课通知'),['1','2'])
assert.deepEqual(results('设计课 ARCH_206 作业'),['2'])
assert.deepEqual(results('ＡＲＣＨ２０４ 平面图'),['1'])
assert.deepEqual(results('设计课 建筑设计 · 周二班 课堂安排'),['2'])
assert.deepEqual(results('staircase.txt'),[])
assert.deepEqual(results('Visual Arts'),[])
assert.deepEqual(results('Visual Design 项目'),['3'])
assert.deepEqual(results('AI实践'),['4'])
assert.deepEqual(results('CS-1012'),[])
assert.deepEqual(results('对象','E\u0301coute 练习'),['5'])
assert.deepEqual(results('LAW110 课堂讨论'),['6'])
assert(matchesShelf(courses[0],'arch204'))
assert(matchesShelf(courses[3],'ＣＳ－１０１'))
console.log('PASS checklist merge, free text, hand-in invariants, duplicate labels, multilingual aliases and ambiguous classes.')
