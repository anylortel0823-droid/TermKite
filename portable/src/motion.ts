import {computed, ref, watch, onUnmounted, nextTick, type Ref, type ObjectDirective} from 'vue'
import {state, shelves} from './model'
import {statusOf, pendingTask} from './course'

// The preference belongs to the device. Neither it nor any motion state goes into a library.
const query = window.matchMedia('(prefers-reduced-motion: reduce)')
export const systemQuiet = ref(query.matches)
export const quiet = ref(false)
try { quiet.value = localStorage.getItem('quietMotion') === '1' } catch {}
const still = computed(() => systemQuiet.value || quiet.value)
export function toggleMotion() {
  quiet.value = !quiet.value
  try { localStorage.setItem('quietMotion', quiet.value ? '1' : '0') } catch {}
}
const running = new Set<Animation>()
function cancelAll() { for (const animation of running) animation.cancel() }
function canMove() { return !still.value && !document.hidden && !!Element.prototype.animate }
query.addEventListener('change', event => systemQuiet.value = event.matches)
watch(still, value => {
  document.documentElement.classList.toggle('quiet-motion', value)
  if (value) cancelAll()
}, { immediate:true, flush:'sync' })
document.addEventListener('visibilitychange', () => { if (document.hidden) cancelAll() })

const ease = 'cubic-bezier(.18,.78,.18,1)'
function play(el:Element, frames:Keyframe[], duration:number, delay=0) {
  const a = el.animate(frames, {duration, delay, fill:'backwards', easing:ease})
  running.add(a)
  a.onfinish = a.oncancel = () => running.delete(a)
  return a
}

// Keep the accent attached to the active button even with larger system fonts,
// a horizontally scrolled strip, or a switch between the two navigation layouts.
type Track = HTMLElement & { ruler?: ResizeObserver; tracked?: HTMLElement }
function measure(el:Track) {
  const button = el.querySelector<HTMLElement>('button.active')
  if (!button || !button.offsetWidth) { el.removeAttribute('data-traced'); return }
  const bar = el.classList.contains('bottom')
  const w = bar ? 25 : button.offsetWidth
  const side = el.classList.contains('rail')
  const x = side ? 0 : button.offsetLeft + (button.offsetWidth - w)/2
  const y = side ? button.offsetTop : 0
  el.style.setProperty('--trace-x',x+'px')
  el.style.setProperty('--trace-y',y+'px')
  el.style.setProperty('--trace-w',w+'px')
  el.style.setProperty('--trace-h',button.offsetHeight+'px')
  el.setAttribute('data-traced','')
}
function track(el:Track) {
  const button = el.querySelector<HTMLElement>('button.active')
  if (el.tracked === button && el.ruler) return
  if (el.tracked) el.ruler?.unobserve(el.tracked)
  el.tracked = button
  if (button) el.ruler?.observe(button)
  measure(el)
}
export const vTrace:ObjectDirective<Track> = {
  mounted(el) {
    if (typeof ResizeObserver !== 'undefined') {
      el.ruler = new ResizeObserver(() => measure(el))
      el.ruler.observe(el)
    }
    track(el)
  },
  updated:track,
  unmounted(el) { el.ruler?.disconnect() }
}

function rise(root:Element, selector:string, start=0, limit=8) {
  let i=0
  for (const node of Array.from(root.querySelectorAll(selector)).slice(0,limit)) {
    const r=node.getBoundingClientRect()
    if (!r.width || r.top>=innerHeight || r.bottom<0) continue
    play(node,[{opacity:.18,transform:'translate3d(0,9px,0)'},{opacity:1,transform:'none'}],
      310, start + i++*29)
  }
}

function findPlate(id:string) {
  const card = Array.from(document.querySelectorAll<HTMLElement>('[data-volume]')).find(
    item => item.dataset.volume === id)
  return card?.querySelector<HTMLElement>('.plate,.packet-print')
}
function visibleRect(el?:Element) {
  const r=el?.getBoundingClientRect()
  if (!r?.width || !r.height || r.top<0 || r.bottom>innerHeight) return
  return r
}

// A travelling print is decorative only. Nothing waits for it to land and no
// document text, thumbnails or event listeners are copied to the overlay.
function carry(from:DOMRect, target:HTMLElement, back:boolean) {
  const to=visibleRect(target)
  if (!to || !canMove()) return
  const paper=document.createElement('span')
  paper.className='travelling-print'
  paper.setAttribute('aria-hidden','true')
  const look=getComputedStyle(target)
  paper.style.background=look.background
  paper.style.width=to.width+'px'
  paper.style.height=to.height+'px'
  const pose=(dx:number,dy:number,kx:number,ky:number,r:number) =>
    'translate3d('+dx+'px,'+dy+'px,0) rotate('+r+'deg) scale('+kx+','+ky+')'
  const x=from.left+from.width/2-to.width/2, y=from.top+from.height/2-to.height/2
  const w=from.width/to.width, h=from.height/to.height
  document.body.appendChild(paper)
  const a=play(paper,[
    {transform:pose(x,y,w,h,0)},
    {offset:.5,transform:pose((x+to.left)/2,(y+to.top)/2-14,(1+w)/2,(1+h)/2,back?3.5:-3.5)},
    {offset:.9,opacity:1},
    {transform:pose(to.left,to.top,1,1,0),opacity:0}
  ],395)
  const reveal=play(target,[{opacity:0},{opacity:1}],90,265)
  const stop=()=>{a.cancel();reveal.cancel();paper.remove()}
  const release=()=>{
    paper.remove()
    document.removeEventListener('pointerdown',stop,true)
    document.removeEventListener('scroll',stop,true)
    window.removeEventListener('resize',stop)
  }
  a.finished.then(release,release)
  document.addEventListener('pointerdown',stop,true)
  document.addEventListener('scroll',stop,true)
  window.addEventListener('resize',stop)
}

export function usePages(tab:Ref<string>) {
  let origin:{id:string;page:string;tab:string;scroll:number}|undefined
  let visit=0
  watch([()=>state.page,()=>state.group,()=>state.ready],([page,id,ready],[prior,oldId])=>{
    const turn=++visit
    cancelAll()
    const opening=page==='group' && (prior==='packs'||prior==='shelves')
    const returning=prior==='group' && origin?.id===oldId && origin?.page===page
    const start=canMove() && (opening || returning) ?
      visibleRect(opening?findPlate(id):document.querySelector('.bookplate')):null
    const scroll=document.querySelector<HTMLElement>('main .scroll')
    if (opening) origin={id,page:prior,tab:tab.value,scroll:scroll?.scrollTop||0}
    const group=shelves.value.get(oldId)
    tab.value=returning && group && page==='packs' &&
      (origin.tab==='todo'?pendingTask(group):origin.tab==='done' && statusOf(group)==='done') ?
        origin.tab:'all'
    if (!ready) return
    nextTick(()=>{
      if (turn!==visit) return
      const content=document.querySelector('.content')
      if (!content) return
      if (returning) {
        if(scroll)scroll.scrollTop=origin.scroll
        findPlate(oldId)?.closest('button')?.focus({preventScroll:true})
        origin=undefined
      }
      if (!canMove()) return
      const target=opening ? content.querySelector<HTMLElement>('.bookplate') : returning?findPlate(oldId):null
      if (target && start) carry(start,target,returning)
      rise(content,'.heading .grow,.opening-copy,.ticket,.next-task,.lookup-print,.book-empty',0,3)
      rise(content,'.row,.cover-card,.assignment,.edition,.shortcuts button,.chip',40)
    })
  })
  watch([tab,()=>state.filter,()=>state.grid],()=>{
    const turn=visit
    nextTick(()=>{
      if (turn!==visit||!canMove())return
      const root=document.querySelector('.content')
      if (root && !running.size) rise(root,'.assignment,.row,.empty-tab,.mini-empty',0,6)
    })
  })
  onUnmounted(()=>{visit++;cancelAll()})
}
