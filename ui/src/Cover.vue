<script setup lang="ts">
import {computed} from 'vue'
import type {Item} from './model'
import {plates,modern} from './course'
import {groupLabel} from './model'
import Foil from './Foil.vue'
const props=defineProps<{g:Item,small?:boolean}>()
const styles=plates
const theme=computed(()=>styles.includes(props.g.color)?props.g.color:styles[parseInt(props.g.id[1],16)%6])
</script>
<template>
<div :class="['cover',theme,{mini:small,subject:modern(theme),folder:g.kind==='p',editions:g.kind==='v'}]">
 <template v-if="!small">
  <div class="cloth">
   <div class="imprint"><i/><b>{{groupLabel(g.kind)}}</b><i/></div>
   <strong :title="g.name" :class="{extended:g.name.length>=8}">{{g.name}}</strong>
  </div>
  <div class="plate" aria-hidden="true"><Foil :theme="theme"/></div>
  <em class="binding"></em>
 </template>
</div>
</template>
