const {launch,assert,proofs}=require('./browser.cjs')
const path=require('node:path'),fs=require('node:fs')
;(async()=>{
 const engine=process.argv[2]||'webkit'
 const t=await launch(engine,390,844,{lite:true})
 const {p,open,ready,wait,button,nav,shot,dismiss,hide,upload,texts}=t
 const zip=path.resolve(process.env.WINDOWS_EXPORT||'public/campus.shelf.zip')
 const count=process.env.WINDOWS_EXPORT?32:16
 const restore=async file=>{
  await p.locator('.sync-badge').click()
  await button('从备份恢复').click()
  await upload(p.locator('.confirm .btn.primary'),[file])
  await p.locator('.cover-card').first().waitFor({timeout:17000})
  await wait(500);await dismiss()
 }
 const search=async (q,match)=>{
  await nav('搜索')
  await p.locator('.main-search:visible').fill(q)
  const row=p.locator('.row').filter({hasText:match}).first()
  await row.waitFor({timeout:12000})
  return await row.innerText()
 }
 const backup=async(name)=>{
  await p.locator('.sync-badge').click();await button('创建完整备份').click()
  await p.locator('.confirm .btn.primary').click()
  await p.locator('dialog.web-output[open]').waitFor()
  const file=path.join(proofs,engine+'-'+name+'.shelf.zip')
  const dl=p.waitForEvent('download',{timeout:12000})
  await button('下载副本').click()
  const d=await dl
  assert.match(d.suggestedFilename(),/\.shelf\.zip$/)
  await d.saveAs(file);assert.ok(fs.statSync(file).size>512)
  await button('完成').click()
  await hide()
  return file
 }
 try{
  await open()
  await restore(zip)
  await restore(zip)
  await t.menu()
  assert.match(await p.locator('.panel-settings .web-plate h3').innerText(),new RegExp(count+' 份资料'))
  await hide()
  console.log('PASS two imports of the same backup retained',count,'items')
  if(process.env.WINDOWS_EXPORT){
   const text=await search('录音笔','苹果端笔记')
   await shot('from-windows')
   assert.match(text,/周五带上录音笔/)
   await p.locator('.row').filter({hasText:'苹果端笔记'}).first().click()
   await p.locator('.panel-doc').waitFor()
   assert.match(await p.locator('.panel-doc').innerText(),/来自电脑/)
   await hide()
   console.log('PASS Windows changes to note and tag')
  }
  await nav('收件箱')
  await p.locator('nav.bottom .add-main,nav.bottom button[aria-label="收资料"],nav.bottom button:nth-child(3)').first().click()
  await p.locator('.panel-add button').filter({hasText:'粘贴文字或链接'}).click()
  await p.locator('.panel-paste textarea').fill('下次野外观察调整到湿地公园东门。')
  await p.locator('.panel-paste input').fill('群内通知')
  await button('收进收件箱').click()
  await p.locator('.panel-paste').waitFor({state:'hidden'})
  await dismiss()
  await search('湿地公园','群内通知')
  await nav('收件箱')
  const exported=await backup('from-browser')
  console.log('PASS text capture, search and full download',fs.statSync(exported).size,'bytes')
  const other=await t.b.newContext({viewport:{width:390,height:844},isMobile:true,hasTouch:true,locale:'zh-CN'})
  other.on('request',r=>{if(/^https?:/.test(r.url()))t.bad.push(r.url())})
  if(engine==='chromium')await other.setOffline(true)
  const q=await other.newPage();q.setDefaultTimeout(14000)
  await q.goto(t.url);await q.locator('.field-trip').waitFor()
  await q.locator('.sync-badge').click()
  await q.getByRole('button',{name:'从备份恢复',exact:true}).click()
  const pick=q.waitForEvent('filechooser')
  await q.locator('.confirm .btn.primary').click()
  await (await pick).setFiles(exported)
  await q.locator('.cover-card').first().waitFor()
  await q.locator('nav.bottom button').filter({hasText:'搜索'}).first().click()
  await q.locator('.main-search:visible').fill('湿地公园')
  await q.locator('.row').filter({hasText:'群内通知'}).first().waitFor()
  await other.close()
  assert.deepEqual(t.errors,[]);assert.deepEqual(t.bad,[])
  console.log('PASS downloaded ZIP imported into blank profile, note recovered')
 }catch(e){console.error(String(e.stack||e).slice(0,620),'body',(await texts().catch(()=>'?')).slice(-400));await shot('workflow-failure').catch(()=>{});process.exitCode=1}
 finally{await t.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
