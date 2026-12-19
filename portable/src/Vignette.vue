<script setup lang="ts">
defineProps<{desk?:boolean}>()
</script>

<template>
<!-- Small, original spot illustrations. Every pen stroke stays in the local bundle. -->
<svg :class="['vignette',desk?'desk':'library']" viewBox="0 0 356 108" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.35" stroke-linecap="round" stroke-linejoin="round">
 <template v-if="!desk">
  <g class="v-sun" stroke="none" fill="#db643a">
   <circle cx="246" cy="50" r="33"/>
   <circle class="moon-cut" cx="231" cy="37" r="27" fill="var(--paper)"/>
   <path d="M215 38h20l-22 1M254 27l26-1v2M234 22l-26 3v-2M270 50l24 1-26 1" fill="var(--paper)"/>
  </g>
  <g opacity=".55" stroke-width=".9">
   <path d="M4 87h56m-37-4h55m-49-5h29m-21-4h42m-18-5h23M305 78h24m-26 4h34m-31 5h44M17 51h60l22-2H70l-13-3-18 1-12 3m64-11h34m138-3h66m-49-3h34l-12-3h-11l-5 2m-188-7h26m-11-3h26"/>
   <path d="M31 88c11-3 10-10 19-9q3-10 12-7 7-15 17-6l9 17m188-4 12-17 10 8 6-3q9 2 8 12 9 2 10 10"/>
  </g>
  <g v-for="([x,y,s],i) in [[67,58,.9],[83,42,1.38],[100,59,.81],[284,45,1.33],[300,61,.85],[312,70,.56]]" :key="i" :transform="'translate('+x+' '+y+') scale('+s+')'">
   <path d="M-1 0Q4 2 3 8L6 19 5 21 7 28Q8 34 1 34L0 27l-2 7Q-10 32-6 23L-7 22-3 7Z" fill="currentColor" stroke="none"/>
   <path d="M-3 27l3 3-1-13 1 6 3-3m-4-5 1-6" stroke="var(--paper)" stroke-width=".76"/>
   <path d="M0 32v5"/>
  </g>
  <path d="M94 91V58h171v33M88 59l13-12h154l18 12z" fill="var(--paper)"/>
  <path d="M90 59l12-10h153l17 10H90M95 64h169" fill="currentColor"/>
  <path d="m91 57 180 .3M105 53l32 1m79-3h32" stroke="var(--paper)" stroke-width=".75"/>
  <path v-for="x in [101,112,123,134,214,225,236,247,258]" :key="'w'+x" :d="'M'+x+' 88V73a3 3 0 0 1 6 0v15zm0-14h6'" fill="currentColor"/>
  <path d="M162 50V28h31v22m-34-22 18-13 19 13zm1 3h35m-31 12h28" fill="var(--paper)"/>
  <path d="M177 15V5l13 3-13 4" fill="#be4127" stroke="#be4127"/>
  <path d="M161 27l16-11 17 11h-7l-10-8-10 8z" fill="currentColor"/>
  <circle cx="177" cy="38" r="5" fill="var(--paper)"/>
  <path d="M177 35v3l2 1m-13-6v10m22-10v10"/>
  <path d="M142 90V58h70v32M136 59l41-18 42 18v3h-83z" fill="var(--paper)"/>
  <path d="M143 57l34-13 35 13zm5 7h58v24h-58z" fill="currentColor"/>
  <path d="M144 88V64h64v24" stroke="currentColor" stroke-width="4"/>
  <g v-for="n in 6" :key="'c'+n" :transform="'translate('+(130+13.5*n)+' 0)'">
   <path d="M-4 64h8l-1 2H2l1 21 1 2h-8l1-2 1-21h-1Z" fill="var(--paper)" stroke-width=".75"/>
   <path d="M-1 68v18" stroke-width=".55"/>
  </g>
  <path d="M22 92h310M4 95h22m11 0h67m144 0h64m7 0h23M71 98h32m123 0h46m-215 3h27m173 0h36m-163-4h92m-97 3h103m-88-6h73m-78-4h83M10 89h65m190 0h63"/>
  <g class="v-flock" stroke-width="1.6">
   <path d="M119 29q7 0 9 5 1-6 9-7m2-8 7 3q2-4 6-4m-52 16q4 0 7 3l5-4"/>
  </g>
 </template>
 <template v-else>
  <path d="M15 94h326m-300 4h83m-91 3h36m29-10h168m-87 7h48m-15 3h77m5-3h33" opacity=".88"/>
  <!-- Cloth-bound stack, signatures and ribbon marker -->
  <path d="M58 91c-10 0-10-16 0-16h77q-4 8 0 16zM49 74h75q10-7 0-14H49q4 7 0 14z" fill="var(--paper)"/>
  <path d="M135 76H59c-7 0-8 13 0 13h76l2 2H57c-11 0-11-17 0-17h80zm-86-16h75q12 6 0 14H51l-1-2h71q8-4 0-10H49z" fill="currentColor"/>
  <path d="M100 79h31m-65-1h24m6 8h37M69 70h42m-60-5h21m6 0h44m-67 3h53" opacity=".6" stroke-width=".75"/>
  <g transform="rotate(-10 114 56)">
    <path d="M55 43h69v14H55c-9 0-9-14 0-14z" fill="#c74a2a" stroke="#a8371b"/>
    <path d="M56 46h69v8H56c-6 0-6-8 0-8Z" fill="#f3e5bf"/>
    <path d="M70 48h51m-18 3h17" stroke-width=".7"/>
    <path d="M79 48v16l4-3 5 2V48Z" fill="#c44526" stroke="none"/>
  </g>
  <!-- Enamel lamp -->
  <path d="M131 90v-4q8-4 23-3l8 3v4zm12-7-21-51 6-2 22 52zm-15-54 46-12 1 5-47 13z" fill="var(--paper)"/>
  <path d="M145 81l-19-48 47-13m-26 64v4m-10 0h21" stroke-width="2.2"/>
  <circle cx="124" cy="31" r="5" fill="currentColor"/><circle cx="124" cy="31" r="1" stroke="var(--paper)"/>
  <g class="v-lamp">
   <path class="lamplight" d="M162 49l34-21 60 59-86 3z" fill="#d9a751" stroke="none" opacity=".16"/>
   <path d="M169 22q-1-10 8-10l11 15-11 7z" fill="currentColor"/>
   <circle cx="183" cy="39" r="7" fill="#eeba60"/>
   <path d="M161 52q-6-24 13-29 16-7 26 7z" fill="#d44b28" stroke="#a8371b"/>
   <path d="M161 48l36-20m-34 13q1-11 10-14" stroke="#ffe4b6"/>
   <path d="m194 48 4 5m5-13 6 2m-26 12v6" stroke="#bf4725"/>
  </g>
  <!-- Notebook, pen, steaming cup -->
  <path d="M164 90l21-19q20 2 34 12 12-12 26-14l21 17-44 7z" fill="var(--paper)"/>
  <path d="M167 89q28-5 53 2l-2-9m3 8q19-8 39-6m-83-1 11-8 19 6m-24 1 7-4 12 4m27 1q9-7 15-8m-6 6 8-3"/>
  <path d="M267 90h43l5-3h-53zM299 60q18-2 14 10-2 8-13 10m-1-16q12-3 10 5-2 6-10 6" fill="var(--paper)"/>
  <path d="M270 55h34l-3 28-4 4h-19l-5-4Z" fill="currentColor"/>
  <path d="M273 58h28m-25 4 2 18m2-18 1 9" stroke="var(--paper)"/>
  <g class="v-steam">
    <path d="M282 48c-12-11 10-16-1-28m9 32c-6-9 11-13 4-22m-3-5c0-7 6-8 6-14"/>
  </g>
  <path d="M247 76l-7 1 3-6 23-25 4 3z" fill="#c84b26"/>
  <path d="M243 71l4 5m10-25 9-9 3 2m-8 9 3 3" />
 </template>
</svg>
</template>
