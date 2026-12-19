<script setup lang="ts">
import {LibraryBig,ArrowUpRight,Share,ChevronRight} from 'lucide-vue-next'
import {action,go,panel,reload} from './model'
import {memoryOnly} from './web/store'
import {working} from './web/engine'
async function tour(){
 const result=await action('sample',{campus:true})
 if(result){await reload();go('shelves')}
}
</script>
<template>
 <button class="field-trip" :disabled="!!working" @click="tour">
  <span class="mini-books" aria-hidden="true"><i class="bookplate subject botany"/><i class="bookplate subject sonata"/><i class="bookplate subject arcade"/></span>
  <span><b>{{working||'逛逛六门课的书架'}}</b><small>载入 16 份虚构资料 · {{memoryOnly?'仅本次试用':'可离线查看'}}</small></span>
  <ArrowUpRight :size="19"/>
 </button>

</template>
