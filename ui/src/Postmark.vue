<script setup lang="ts">
defineProps<{when:string, fresh:boolean}>()
</script>
<template>
<svg viewBox="0 0 82 82" class="postmark" :class="{fresh}" aria-hidden="true" fill="none" stroke="currentColor">
 <circle cx="41" cy="41" r="38" stroke-width="2.4" stroke-dasharray="70 1 16 1 150"/>
 <circle cx="41" cy="41" r="33.5"/>
 <path d="M9 31h64M9 52h64" stroke-width="1.5"/>
 <path d="m27 19 24-5-12 12zM27 21l10 6-7 2zm25-6-4 10-8 2z" fill="currentColor" stroke="none"/>
 <path d="M17 24q4-4 12-2m39 1h11m-15 4h17M4 59h15M1 64h22m28 1 7 0 0 2-7-2Z"/>
 <text x="42" y="47.5" fill="currentColor" stroke="none" text-anchor="middle" font-size="17" font-weight="700" letter-spacing="2">已交</text>
 <text x="41" y="65" fill="currentColor" stroke="none" text-anchor="middle" font-size="10" font-weight="700" letter-spacing=".6">{{when}}</text>
</svg>
</template>
