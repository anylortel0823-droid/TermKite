import {ref, nextTick} from 'vue'
import {call} from './model'

export const night = ref(false)
let view:ViewTransition | undefined
let desired = false
try {desired = localStorage.getItem('nightReading') === '1'} catch {}

function apply(value:boolean) {
  night.value = value
  document.documentElement.classList.toggle('night',value)
  document.querySelector('meta[name=theme-color]')?.setAttribute('content',value?'#122330':'#fbf9f2')
  // WebView content stays usable if the host cannot recolour its system frame.
  call('appearance',{night:value}).catch(()=>{})
}
apply(desired)

export function toggleNight(event:MouseEvent) {
  desired=!desired
  const value=desired
  const update=async()=>{
    if (desired!==value) return
    apply(value)
    try {localStorage.setItem('nightReading',value?'1':'0')} catch {}
    await nextTick()
  }
  view?.skipTransition()
  const root=document.documentElement
  if (!document.startViewTransition||root.classList.contains('quiet-motion')||document.hidden) {
    update()
    return
  }
  // Only the palette uses a native view transition, never navigation or a file action.
  const r=(event.currentTarget as Element).getBoundingClientRect()
  root.style.setProperty('--sun-x',(r.x+r.width/2)+'px')
  root.style.setProperty('--sun-y',(r.y+r.height/2)+'px')
  const active=document.startViewTransition(update)
  view=active
  active.finished.then(()=>{if (view===active) view=undefined},()=>{if (view===active) view=undefined})
}
