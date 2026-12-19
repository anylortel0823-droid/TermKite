<script setup lang="ts">
import {computed} from 'vue'
import {ArrowLeft,X} from 'lucide-vue-next'
import {state as s,close,groupLabel} from './model'
import HandIn from './HandIn.vue'
import Manage from './Manage.vue'
import Bundle from './Bundle.vue'
import DocView from './DocView.vue'
import Tools from './Tools.vue'
const titles:any={bundle:'合成提交包',handin:'交前核对',add:'收资料',paste:'文字或链接',pickDocs:'添加到集合',organize:'整理资料',doc:'资料详情',preview:'原文预览',
 drafts:'找回修改稿',integrity:'检查资料完整性',settings:'设置与备份',sync:'传资料与备份',scope:'同步范围',roots:'监看目录',more:'资料操作',groupMenu:'集合操作',
 export:'导出副本',edit:'编辑集合',conflict:'核对不同修改',credits:'开源声明',versions:'版本对照',transcript:'提取文字',entry:'授权与说明'}
function title(p:any){return p.kind==='create'?'新建'+groupLabel(p.preset||'b'):titles[p.kind]}
</script>
<template>
<div class="shade" @click.self="close">
 <template v-for="(p,i) in s.panels" :key="i+'-'+p.kind+'-'+p.id">
   <section v-show="i===s.panels.length-1" role="dialog" aria-modal="true" :aria-label="title(p)" :class="['panel','panel-'+p.kind,{drawer:['bundle','handin','doc','sync','settings','integrity','drafts','roots','scope','preview','transcript','credits','pickDocs','versions'].includes(p.kind)}]">
    <div class="panel-head"><button v-if="i" class="icon" aria-label="返回上一层" @click="close"><ArrowLeft/></button><h2>{{title(p)}}</h2><button class="icon" aria-label="关闭" @click="close"><X/></button></div>
    <DocView v-if="['doc','preview','transcript','versions'].includes(p.kind)" :p="p"/>
    <Tools v-else-if="['settings','sync','roots','scope','credits','integrity','drafts'].includes(p.kind)" :p="p"/>
    <Bundle v-else-if="p.kind==='bundle'" :p="p"/>
    <HandIn v-else-if="p.kind==='handin'" :p="p"/>
    <Manage v-else :p="p"/>
   </section>
 </template>
</div>
</template>
