<script setup lang="ts">
import {FileText,Image,FileSpreadsheet,Presentation,Link,File,AlignLeft} from 'lucide-vue-next'
import {Item} from './model'
import {computed} from 'vue'
import {FileCode2,FileArchive,FileAudio,PenTool} from 'lucide-vue-next'
import {specialty} from './study'
const icons:any={code:FileCode2,zip:FileArchive,media:FileAudio,design:PenTool,image:Image,word:FileText,pdf:FileText,text:AlignLeft,sheet:FileSpreadsheet,slide:Presentation,link:Link,other:File}
const props=defineProps<{doc:Item}>()
const styleKey=computed(()=>specialty(props.doc.ext)||props.doc.kind)
</script>
<template>
 <span :class="['file-icon',styleKey]">
   <component :is="icons[styleKey]||File" :size="21"/>
   <i v-if="doc.ext&&['pdf','word','sheet','slide','design','media','code','zip'].includes(styleKey)">{{doc.ext.toUpperCase().slice(0,5)}}</i>
 </span>
</template>
