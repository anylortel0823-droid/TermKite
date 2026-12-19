<script setup lang="ts">
import kitePrint from './prints/kite.webp'
import windowPrint from './prints/window.webp'
import lakePrint from './prints/campus.webp'
defineProps<{landscape?:boolean,flight?:boolean}>()
</script>
<template>
 <span :class="['art',{landscape}]" aria-hidden="true">
   <img :src="flight?kitePrint:landscape?lakePrint:windowPrint" draggable="false" alt="">
   <svg v-if="flight" class="sky-motion" aria-hidden="true" viewBox="0 0 900 323" fill="none">
     <g class="breeze" stroke="#fff3ca" stroke-width="1.9" stroke-linecap="round">
       <path d="M292 187q104-28 188-31m-58 14 71-8m146-96 62-30m-49 30 30-15m-30 145q50-13 92-45"/>
     </g>
     <g class="loose-leaf" stroke="#28495c" stroke-linejoin="round" stroke-width="1">
       <path d="M-17-6Q-3-5 5-8L17 3Q7 8-9 8Z" fill="#fff9e8"/>
       <path d="M-17-6Q-6-3-9 8Z" fill="#28495c"/>
       <path d="M-9-3 5-5M-6 0 8-2M-4 3 10 1" opacity=".66"/>
     </g>
     <g class="wake" stroke="#fff9e2" stroke-width="1.55" stroke-linecap="round">
       <path d="M289 314h44m18-5h19m9 9h29m6-10h24m-9 7h7m17-3h9m60 5h30m12-7h17m25 4h27m9 7h34m23-15h21m13 11h36m52-6h22m23 7h37"/>
     </g>
   </svg>
 </span>
</template>
