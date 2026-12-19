const {launch,assert}=require('./browser.cjs')
const path=require('node:path'),fs=require('node:fs')
;(async()=>{
 const engine=process.argv[2]||'webkit'
 const isWide=engine==='chromium'
 const t=await launch(engine,isWide?1360:390,isWide?830:844,{lite:true})
 const {p,button,nav,dismiss,upload,shot,hide}=t
 const file=path.resolve(process.argv[3])
 assert.ok(fs.existsSync(file))
 try{
  await t.open()
  for(let i=0;i<2;i++){
   await t.menu()
   await button('从备份恢复').click()
   await upload(p.locator('.confirm .btn.primary'),[file])
   await p.locator('.panel-settings').waitFor({state:'hidden'})
   await p.locator('.cover-card').first().waitFor()
   await dismiss()
   await t.menu()
   assert.match(await p.locator('.web-plate h3').innerText(),/17 份资料/)
   await hide()
  }
  await nav('搜索')
  await p.locator('.main-search:visible').fill('录音笔')
  const row=p.locator('.row').filter({hasText:'群内通知'})
  await row.waitFor()
  assert.match(await row.innerText(),/周五记得带上录音笔/)
  await row.click()
  await p.locator('.panel-doc').waitFor()
  assert.match(await p.locator('.panel-doc').innerText(),/来自电脑/)
  await shot('return')
  assert.deepEqual(t.errors,[]);assert.deepEqual(t.bad,[])
  console.log('PASS restored Windows backup twice, 17 files, note and tag survived, no new copies')
 }catch(e){console.error(String(e.stack||e).slice(0,485),'body',(await t.texts().catch(()=>'?')).slice(-180));await shot('return-failed').catch(()=>{});process.exitCode=1}
 finally{await t.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
