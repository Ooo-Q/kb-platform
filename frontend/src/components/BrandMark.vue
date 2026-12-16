<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 28 })
</script>

<template>
  <span class="brand-mark" :style="{ width: size + 'px', height: size + 'px' }" aria-hidden="true">
    <svg viewBox="0 0 32 32" width="100%" height="100%" xmlns="http://www.w3.org/2000/svg">
      <rect x="1" y="1" width="30" height="30" rx="9" fill="#16181d" />
      <path d="M7.6 11.8c2.4-1 4.8-1.1 7-.3v11.1c-2.2-.9-4.6-.8-7 .2V11.8Z" fill="#fff" />
      <path d="M24.4 11.8c-2.4-1-4.8-1.1-7-.3v11.1c2.2-.9 4.6-.8 7 .2V11.8Z" fill="#fff" fill-opacity=".7" />
    </svg>
  </span>
</template>

<style scoped>
.brand-mark {
  display: inline-flex;
  flex: none;
  border-radius: 9px;
  overflow: hidden;
}
</style>
