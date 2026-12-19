const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url'),assert=require('node:assert/strict')
const {webkit,chromium}=require('playwright-core')
const base=path.resolve(__dirname,'../dist')
const proofs=process.env.PROOFS||path.resolve(__dirname,'../test-output')
fs.mkdirSync(proofs,{recursive:true})
async function launch(engine='webkit',width=390,height=844,extra={}){
 const log=[],errors=[],bad=[],all=[]
 const dir=extra.dir||process.env.TERMKITE_DIST||base
 const url=pathToFileURL(path.join(dir,extra.lite?'TermKite-Lite.html':'TermKite.html')).href
 const opts={headless:true}
 if(engine==='chromium'){
  opts.executablePath=process.env.TERMKITE_BROWSER||['C:/Program Files/Google/Chrome/Application/chrome.exe','C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'].find(fs.existsSync)
  opts.args=['--disable-background-networking','--disable-sync','--disable-component-update']
 }
 const browser=engine==='webkit'?webkit:chromium
 const options={viewport:{width,height},deviceScaleFactor:extra.dpr||1,isMobile:width<=760,hasTouch:width<=760,locale:'zh-CN',timezoneId:'Asia/Shanghai',acceptDownloads:true,serviceWorkers:'block'}
 const b=extra.profile?null:await browser.launch(opts)
 const context=b?await b.newContext(options):await browser.launchPersistentContext(extra.profile,{...opts,...options})
 const p=context.pages()[0]||await context.newPage()
 if(extra.deny)await p.addInitScript(()=>{Object.defineProperty(window,'indexedDB',{value:undefined});Object.defineProperty(window,'localStorage',{get:()=>{throw Error('denied')}})})
 // No request interception. The WebKit port also intercepts local file: URLs with routing on.
 if(engine==='chromium')await context.setOffline(true)
 console.log('engine',engine,context.browser()?.version()||'',width)
 p.on('worker',w=>{console.log('WORKER',w.url().slice(0,60));w.on('close',()=>console.log('worker exit'))})
 p.setDefaultTimeout(8500)
 p.on('pageerror',e=>{errors.push(e.message);console.error('PAGE',e.message.slice(0,190))})
 p.on('console',msg=>{if(['warning','error'].includes(msg.type())){log.push(msg.text());console.log('LOG',msg.text().slice(0,165))}})
 context.on('request',req=>{if(/^https?:/.test(req.url()))bad.push(req.url());all.push(req.url().slice(0,160))})
 const wait=ms=>p.waitForTimeout(ms)
 const ready=async()=>{await p.locator('.content').waitFor({timeout:18000});await p.evaluate(()=>document.fonts.ready);await wait(600)}
 const open=async()=>{await p.goto(url);await ready();console.log('opened offline',engine,width,await p.locator('.local-line').innerText(),await info())}
 const button=name=>p.getByRole('button',{name,exact:true}).filter({visible:true}).last()
 const nav=async name=>{await p.locator(width<=760?'nav.bottom button':'.sidebar nav button').filter({hasText:name}).first().click();await wait(490)}
 const dismiss=async()=>{await p.evaluate(()=>document.querySelector('.toast')?.click());await wait(280)}
 const shot=async name=>{await wait(390);await p.screenshot({path:path.join(proofs,engine+'-'+width+'-'+name+'.png')})}
 const upload=async(locator,files)=>{const f=p.waitForEvent('filechooser');await locator.click();await (await f).setFiles(files)}
 const hide=async()=>{await button('关闭').click();await wait(375)}
 const info=()=>p.evaluate(async()=>[isSecureContext,document.title,!!navigator.serviceWorker,document.body.scrollWidth,innerWidth])
 const menu=async()=>{if(width<=760)await button('设置与备份').click();else await p.locator('.side-footer>button').last().click();await wait(360)}
 const close=async()=>{await context.close();if(b)await b.close()}
 const texts=()=>p.locator('body').innerText()
 return {p,open,ready,wait,b,context,url,button,nav,dismiss,shot,upload,hide,info,menu,close,texts,bad,log,errors,all}
}
module.exports={launch,proofs,assert}
