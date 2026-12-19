/* Private pipes to the real packaged desktop backend, no network listeners.
   Tests replace only the OS UI bridge and never use the installed user's library. */
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict')
const {spawn}=require('node:child_process'),{createInterface}=require('node:readline')
const {chromium}=require('../ui/node_modules/playwright-core')
const desktop=path.resolve(__dirname,'../work/desktop')
const web=path.resolve(__dirname,'../ui/dist')
const location='https://termkite.invalid/index.html'
const executablePath=process.env.TERMKITE_BROWSER||[
 'C:/Program Files/Google/Chrome/Application/chrome.exe',
 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
 'C:/Program Files/Microsoft/Edge/Application/msedge.exe'
].find(f=>fs.existsSync(f))
async function fixture(width,height,options={}){
 assert(executablePath,'Set TERMKITE_BROWSER to a local Chrome or Edge executable.')
 const run=fs.mkdtempSync(path.resolve(__dirname,'../work/window-'))
 const library=path.join(run,'library')
 const windows=spawn(path.join(desktop,'runtime/bin/java.exe'),
   ['-Djava.awt.headless=true','-Dfile.encoding=UTF-8','-Xmx768m','-cp','lib/*','cn.shelf.Desktop',library],
   {windowsHide:true,cwd:desktop,env:{...process.env,TERMKITE_LOOPBACK_ONLY:'1'}})
 const errors=[],pending=new Map()
 let seq=0
 const closed=new Promise((resolve,reject)=>{
   windows.once('error',reject)
   windows.once('close',code=>{
    for(const {reject} of pending.values())reject(Error('backend closed'))
    code===0?resolve():reject(Error('backend exit '+code))
   })
 })
 windows.stderr.on('data',b=>process.stderr.write(b))
 createInterface({input:windows.stdout}).on('line',line=>{
   const msg=JSON.parse(line),handler=pending.get(msg.seq)
   if(handler){
     pending.delete(msg.seq)
     if(msg.error)handler.reject(Error(msg.error));else handler.resolve(msg.value)
   }
 })
 const rpc=(op,args={})=>new Promise((resolve,reject)=>{
   pending.set(++seq,{resolve,reject});windows.stdin.write(JSON.stringify({op,args,seq})+'\n')
 })
 let browser
 try {
   const mobile=options.mobile??width<=760
   const context={viewport:{width,height},offline:true,locale:'zh-CN',reducedMotion:options.reducedMotion||'no-preference',
     deviceScaleFactor:options.dpr||1,hasTouch:mobile,isMobile:mobile}
   browser=await chromium.launch({executablePath,headless:true,args:['--disable-background-networking','--disable-sync','--disable-component-update','--disable-features=Translate','--force-color-profile=srgb']})
   const p=await browser.newPage(context)
   p.setDefaultTimeout(7000)
   p.on('pageerror',e=>errors.push(e.message))
   p.on('console',m=>{if(m.type()==='error')errors.push(m.text().slice(0,240))})
   await p.route('**/*',route=>{
     const url=new URL(route.request().url()),file=path.resolve(web,'.'+url.pathname)
     if(url.hostname!=='termkite.invalid'||!file.startsWith(web+path.sep)||!fs.existsSync(file)){
       errors.push('unexpected request '+url.pathname)
       return route.abort()
     }
     return route.fulfill({path:file})
   })
   await p.exposeFunction('testRequest',async({seq,op,args})=>{
      try {
        // Only allow interactions exercised by UI tests.
        if(op==='appearance')return {seq,value:true}
        if(!['status','snapshot','group','patch','text','detail','preview','search','submissionZip','roots'].includes(op))throw Error('unexpected operation '+op)
        return {seq,value:await rpc(op,args)}
      }catch(e){
        errors.push(e.message)
        return {seq,error:e.message}
      }
   })
   await p.addInitScript(phone=>{
      const post=payload=>window.testRequest(payload).then(msg=>window.shelfReply(msg))
      if(phone)window.ShelfNative={send:s=>post(JSON.parse(s))}
      else window.chrome.webview={addEventListener(){},postMessage:post}
   },mobile)
   const open=async()=>{
     await p.goto(location)
     await p.locator('.content').waitFor()
     await p.evaluate(()=>document.fonts.ready)
   }
   const nav=label=>p.locator(mobile?'nav.bottom button':'.sidebar nav button').filter({hasText:label}).first().click()
   const close=async()=>{
     try{await browser.close()}finally{windows.stdin.end();await closed}
     assert.deepEqual(errors,[])
   }
   return {p,open,mobile,rpc,nav,errors,close,browser,run,library}
 }catch(e){if(browser)await browser.close();windows.stdin.end();await closed;throw e}
}
module.exports={fixture}
