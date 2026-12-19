const {launch,assert}=require('./browser.cjs')
;(async()=>{
 const engine=process.argv[2]||'webkit'
 const t=await launch(engine,1366,850,{lite:true})
 const {p,shot,wait,menu}=t
 const sizes=[[320,568],[375,667],[390,844],[430,932],[844,390],[768,1024],[1024,768],[1366,850],[1512,982]]
 const fit=async screen=>{
  for(const [width,height] of sizes){
   await p.setViewportSize({width,height});await wait(170)
   const a=await p.evaluate(()=>({
     doc:document.documentElement.scrollWidth-innerWidth,
     app:document.querySelector('.app').scrollWidth-innerWidth,
     scroll:document.querySelector('.scroll').scrollWidth-document.querySelector('.scroll').clientWidth,
     sidebar:document.querySelector('.sidebar').getBoundingClientRect().width,
     nav:document.querySelector('.bottom').getBoundingClientRect().width
   }))
   assert(a.doc<=1&&a.app<=1&&a.scroll<=1,screen+' '+width+' '+JSON.stringify(a))
   assert.equal(a.sidebar>0,width>760)
   assert.equal(a.nav>0,width<=760)
  }
 }
 try{
  await t.open()
  await fit('start')
  await p.locator('.field-trip').click()
  await p.locator('.cover-card').first().waitFor()
  await t.dismiss();await fit('shelves')
  await p.keyboard.press('Meta+k')
  await p.locator('.app.page-search').waitFor()
  await p.locator('.main-search:visible').fill('双声部')
  await p.locator('.row').first().waitFor()
  await fit('search')
  await menu()
  await t.button('切换到夜读').count()
  await p.getByRole('switch').filter({hasText:'夜读配色'}).click()
  await t.hide()
  await shot('night')
  await fit('night-search')
  assert.deepEqual(t.bad,[]);assert.deepEqual(t.errors,[])
  console.log('PASS responsive layout',sizes.length,'sizes x 4 views + Meta K, night mode',engine)
 }catch(e){console.error(String(e.stack||e).slice(0,520),(await t.texts().catch(()=>'?')).slice(-180));await shot('layout-failed').catch(()=>{});process.exitCode=1}
 finally{await t.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
