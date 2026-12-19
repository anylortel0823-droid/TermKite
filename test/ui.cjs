/* Responsive UI tests against the production bundle. The native bridge is simulated,
   all URLs intercepted in memory. No network service or user's library is used. */
const {chromium}=require('../ui/node_modules/playwright-core')
const fs=require('node:fs'), path=require('node:path'), assert=require('node:assert/strict')
const web=path.resolve(__dirname,'../ui/dist')
const output=path.resolve(__dirname,'../work/layout')
const capture=process.argv.includes('--shots')
const executablePath=process.env.TERMKITE_BROWSER||[
 'C:/Program Files/Google/Chrome/Application/chrome.exe',
 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
 'C:/Program Files/Microsoft/Edge/Application/msedge.exe'
].find(f=>fs.existsSync(f))
const fixture=()=>{
 const stamp=Date.now(),tomorrow=stamp+86400000
 const base={time:stamp,updated:stamp,rev:'v',share:0,hidden:false,trash:false,conflicts:{},note:''}
 const entry=(kind,n,name,color)=>({...base,kind,id:kind+String(n).padStart(32,'0'),name,color,alias:'',current:'',due:'',handed:'',auto:false})
 const books=['数学分析','高等代数','课程资料'.repeat(18),'程序设计基础','近现代艺术史','大一上学期'].map((n,i)=>entry('b',i,n,['wave','stair','pen','wire','bust','orbit'][i]))
 const a=entry('p',1,'数分第五次作业','wave'),b=entry('p',2,'读书会','bust'),v=entry('v',1,'同名稿件','pine')
 a.due=String(tomorrow)
 const doc=(value,groups)=>({...base,id:value.repeat(64),name:'个人负责部分_'+('abcdefghijklmnop'.repeat(8))+'_提交版本05.docx',kind:'word',
    size:35199,ext:'docx',link:'',storage:'copy',status:'ok',via:'',info:'',favorite:false,sorted:false,sources:['测试'],groups,tags:['测试']})
 const one=doc('1',[a.id,v.id,books[0].id]),two=doc('2',[a.id,b.id,v.id]),three={...doc('3',[]),name:'课堂提醒.docx'}
 a.current=one.id;b.current=v.current=two.id
 b.handed=b.current+'@'+stamp
 return {serial:1,auto:false,device:'fixture',items:[one,two,three],groups:[...books,a,b,v]}
}
async function run(){
 assert(executablePath,'Set TERMKITE_BROWSER to the local Chrome or Edge executable.')
 assert(fs.existsSync(path.join(web,'index.html')),'Build ui first.')
 if(capture)fs.mkdirSync(output,{recursive:true})
 const browser=await chromium.launch({executablePath,headless:true,args:['--disable-background-networking','--disable-sync']})
 const errors=[]
 try{
  const page=await browser.newPage({locale:'zh-CN',offline:true,reducedMotion:'reduce'})
  page.setDefaultTimeout(5000)
  page.on('pageerror',e=>errors.push(e.message))
  await page.route('**/*',route=>{
    const url=new URL(route.request().url()),file=path.resolve(web,'.'+url.pathname)
    if(url.hostname!=='termkite.invalid'||!file.startsWith(web+path.sep)||!fs.existsSync(file)){
      errors.push('unexpected request '+url.pathname)
      return route.abort()
    }
    return route.fulfill({path:file})
  })
  await page.addInitScript(data=>{
   const run=({op,seq})=>setTimeout(()=>{
    const snapshot=location.search==='?empty'?{...data,items:[],groups:[]}:data
    const result=op==='snapshot'?snapshot:op==='status'?{serial:data.serial,lan:{}}:null
    window.shelfReply({seq,value:structuredClone(result)})
   },5)
   window.swapDraft=()=>{data.groups.find(g=>g.name==='数分第五次作业').current=data.items[1].id;data.serial++}
   if(innerWidth<=760)window.ShelfNative={send:msg=>run(JSON.parse(msg))}
   else window.chrome.webview={addEventListener(){},postMessage:run}
  },fixture())
  const sizes=[320,360,412,560,760,761,1024,1306,1600]
  for(const width of sizes){
    const mobile=width<=760
    const nav=label=>page.locator(mobile?'nav.bottom button':'.sidebar nav button').filter({hasText:label}).first().click()
    await page.setViewportSize({width,height:width===320?580:width===412?780:width<762?712:813})
    const check=async label=>{
      await page.evaluate(()=>document.fonts.ready)
      const overflow=await page.evaluate(()=>[...document.querySelectorAll(
       '.app,main,.content,header,.heading,.next-task,.covers,.cover-card,.edition,.task-nav,.ticket,.row,.assignment,.stub-body,.panel,.panel-body,.proof-sheet,.review-title,.hand-buttons,.submission-record')].filter(
        e=>e.clientWidth>0&&e.scrollWidth>e.clientWidth+2).map(e=>[e.className,e.scrollWidth-e.clientWidth]))
      if(capture)await page.screenshot({path:path.join(output,width+'-'+label+'.png'),animations:'disabled'})
      assert.deepEqual(overflow,[],width+' '+label+' overflow: '+JSON.stringify(overflow))
    }
    const open=async suffix=>{
      await page.goto('https://termkite.invalid/index.html'+suffix)
      await page.locator('.content').waitFor()
    }
    await open('?empty')
    await page.locator('.opening-copy').waitFor()
    await check('welcome')
    await open('')
    await page.locator('.next-task').waitFor()
    await check('inbox')
    await nav('书架')
    assert.equal(await page.locator('.cover-card').count(),6)
    assert.equal(await page.locator('.edition').count(),1)
    await check('shelves')
    await nav('资料包')
    await check('assignments')
    await page.locator('.task-nav button').last().click()
    assert.equal(await page.locator('.assignment.done').count(),1)
    await page.locator('.task-nav button').nth(1).click()
    await page.locator('.assignment.todo').click()
    assert.equal(await page.locator('.row .variant').count(),2)
    await check('job')
    await page.locator('.stub-body .btn').click()
    assert.match(await page.locator('.proof-sheet').innerText(),/11111111/)
    await check('review')
    if([320,1306].includes(width)){
      await page.locator('.name-line input').fill('one-off-name')
      await page.evaluate(()=>window.swapDraft())
      await page.locator('.review-warning').waitFor()
      assert.equal(await page.locator('.hand-buttons').count(),0)
      await page.getByText('核对这份新稿',{exact:true}).click()
      assert.match(await page.locator('.proof-sheet').innerText(),/22222222/)
      assert.equal(await page.locator('.name-line input').inputValue(),'')
    }
    await page.locator('.review-date button').click()
    await check('edit')
    console.log(width,'passed')
  }
  assert.deepEqual(errors,[])
  console.log('9 viewports, empty states, long names, submission status and stale draft guard passed.')
 }finally{await browser.close()}
}
run().catch(error=>{console.error(error);process.exitCode=1})
