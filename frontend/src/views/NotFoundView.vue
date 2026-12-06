<script setup lang="ts">
import { NButton, NResult } from 'naive-ui'
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  void router.push('/')
}
</script>

<template>
  <n-result description="你访问的地址不存在，检查一下链接吧" status="404" title="页面不存在">
    <template #footer>
      <n-button type="primary" @click="goHome">回到首页</n-button>
    </template>
  </n-result>
</template>
