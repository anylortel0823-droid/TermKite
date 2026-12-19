<script setup lang="ts">
defineProps<{theme:string}>()
</script>
<template>
<!-- Coordinates follow the individual tiles of subjects.webp. -->
<svg aria-hidden="true" class="foil" viewBox="0 0 100 100" preserveAspectRatio="none" fill="none" stroke="#fff2b6" stroke-width="1.3" stroke-linecap="round">
 <template v-if="theme==='wave'">
  <path class="etch" pathLength="1" d="M-1 44Q31-24 53 47T108 53"/>
  <circle cx="76" cy="20" r="18" class="corona"/>
 </template>
 <template v-else-if="theme==='stair'">
  <path class="etch" pathLength="1" d="M2 29 14 21V29L24 23V16L35 9 46 16 57 10 68 16 81 9"/>
  <path class="etch" pathLength="1" d="m19 88 35-20 10 6 12-7 0-7 10-6"/>
 </template>
 <path v-else-if="theme==='pen'" class="etch" pathLength="1" d="M8 84Q18 78 44 91C65 99 47 71 60 66Q78 60 67 52Q56 45 59 56Q62 68 73 35"/>
 <template v-else-if="theme==='wire'">
  <path class="etch" pathLength="1" d="M9 4V39Q9 45 17 45H43Q49 45 49 51V56Q49 62 43 62H27Q21 62 21 68V96"/>
  <path class="etch" pathLength="1" d="M3 70V26Q3 21 10 21H75Q81 21 81 14V1"/>
 </template>
 <circle v-else-if="theme==='bust'" class="corona" cx="68" cy="34" r="33"/>
 <template v-else-if="theme==='orbit'">
  <ellipse class="etch" pathLength="1" cx="52" cy="48" rx="47" ry="12" transform="rotate(-22 52 48)"/>
  <path class="shimmer" d="M32 3 33 10 40 11 33 12 32 19 31 12 24 11 31 10Z" fill="#fff8dd"/>
 </template>
 <path class="etch" v-else-if="theme==='botany'" pathLength="1" d="M28 106Q41 43 70 4"/>
 <path class="etch" v-else-if="theme==='sonata'" pathLength="1" d="M-3 71Q16 73 31 53T70 26T109 17"/>
 <path class="etch" v-else-if="theme==='arcade'" pathLength="1" d="M15 99v-6h7v-5h8v-5h8v-6h7v-5h8v-5h8v-5h8v-6h7"/>
 <circle v-else-if="theme==='flask'" class="corona" cx="84" cy="20" r="6"/>
 <path class="etch" v-else-if="theme==='scales'" pathLength="1" d="M5 59 22 27 39 59M22 27 77 20 94 51"/>
 <circle v-else-if="theme==='atlas'" class="corona" cx="79" cy="22" r="14"/>
 <template v-else>
  <path class="etch" pathLength="1" d="M8 77h12m4 0h13m20-5h14m-40 9h5m28-2h4m5 0h14"/>
 </template>
</svg>
</template>
