const {launch,assert,proofs}=require('./browser.cjs')
const path=require('node:path'),fs=require('node:fs')
;(async()=>{
 const engine=process.argv[2]||'webkit'
 const f=await launch(engine,390,844)
 const {p,button,nav,menu,dismiss,open,upload,shot,hide,wait,texts}=f
 const msg=err=>String(err).slice(0,200)
 const readIndex=async()=>p.evaluate(()=>new Promise((resolve,reject)=>{
   const req=indexedDB.open('TermKite.portable.v1')
   req.onsuccess=()=>{
    const db=req.result,r=db.transaction('state').objectStore('state').get('value')
    r.onsuccess=()=>{resolve(Object.values(r.result.index).map(x=>[x.status,x.via,x.info,x.body.slice(0,72)]));db.close()}
    r.onerror=()=>reject(r.error)
   };req.onerror=()=>reject(req.error)
 }))
 try{
  await open()
  await shot('welcome')
  const temporary=await p.locator('.local-line.transient').count()
  console.log('No server access before selecting fixtures')
  const fixtures=path.resolve(process.env.SAMPLE_FILES||'test/fixtures')
  const names=['手机/IMG_1216.png','手机/第五次习题.pdf','电脑/第五次解答.docx','电脑/分组表.xlsx']
  await upload(button('选择文件'),names.map(x=>path.join(fixtures,x)))
  await p.locator('.row').first().waitFor()
  await dismiss()
  const snap=async()=>{let idx;for(let i=0;i<115;i++){
    idx=await readIndex()
    if(idx.length>0&&!idx.some(r=>r[0]==='wait'))break
    await wait(670)
  }return idx}
  const idx=temporary?(await wait(8200),[]):await snap()
  console.log('INDEX',JSON.stringify(idx).slice(0,650));console.log('bad',f.bad.slice(-5))
  await shot('files')
  if(!temporary)assert.equal(idx.length,4)
  await nav('搜索')
  await p.locator('.main-search:visible').fill('改做');await wait(480);await shot('ocr')
  console.log('screenshot search',await p.locator('.row').count())
  const hits=await p.locator('.row').count()
  await p.locator('.main-search:visible').fill('第五次习题')
  await p.locator('.row').filter({hasText:'第五次习题.pdf'}).click()
  await p.locator('.panel-doc').waitFor()
  await p.locator('.panel-doc .media img').waitFor({timeout:6500}).catch(()=>{})
  await shot('paper');assert.equal(await p.locator('.panel-doc .media img').count(),1);console.log('PDF displayed',await p.locator('.panel-doc .media img').count(),(await texts()).slice(-215))
  await hide()
  if(!temporary){assert(idx.some(x=>x[1]==='图片文字'&&x[3].includes('改做')))
  assert(idx.some(x=>x[1].startsWith('PDF')&&x[0]==='ready'))
  assert.equal(idx.filter(x=>x[1]==='正文'&&x[0]==='ready').length,2)}
  assert.equal(hits,1)
  assert.equal(f.errors.length,0)
  assert.equal(f.bad.length,0)
  console.log('PASS browser file input + PDF + Word + Excel + OCR')
 }catch(e){console.error(e.message.slice(0,470), (await texts().catch(()=>'?')).slice(-200));await shot('media-failed').catch(()=>{});process.exitCode=1}
 finally{await f.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
