<script setup lang="ts">
import mark from './brand/kite.svg'
import word from './brand/wordmark.svg'
import symbolSvg from './brand/kite.svg?raw'
import titleSvg from './brand/wordmark.svg?raw'
defineProps<{inverse?:boolean}>()
const reverse=(svg:string)=>'data:image/svg+xml;charset=utf-8,'+encodeURIComponent(
 svg.replace(/#18364e|#173348|#15354a/g,'#fff9e7').replace(/#d14121|#d7411f|#cd4828/g,'#ff7142'))
const whiteMark=reverse(symbolSvg),whiteWord=reverse(titleSvg)
</script>
<template>
  <span class="brand" role="img" aria-label="TermKite">
    <img class="kite-symbol" :src="inverse?whiteMark:mark" alt="" draggable="false">
    <img class="kite-type" :src="inverse?whiteWord:word" alt="" draggable="false">
  </span>
</template>
