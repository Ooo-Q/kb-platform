<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { NTooltip } from 'naive-ui'

const props = defineProps<{ text?: string | null; lines?: number }>()

const el = ref<HTMLElement | null>(null)
const truncated = ref(false)
let observer: ResizeObserver | null = null

function measure() {
  const node = el.value
  if (!node) {
    return
  }
  truncated.value = node.scrollHeight > node.clientHeight + 1
}

onMounted(() => {
  measure()
  if (el.value && typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(measure)
    observer.observe(el.value)
  }
})

watch(
  () => props.text,
  () => nextTick(measure)
)

onBeforeUnmount(() => observer?.disconnect())
</script>

<template>
  <n-tooltip
    :disabled="!truncated"
    :delay="500"
    :duration="100"
    placement="top-start"
    :style="{ maxWidth: '420px' }"
  >
    <template #trigger>
      <div ref="el" class="cell-clamp" :style="{ WebkitLineClamp: String(props.lines ?? 2) }">
        {{ text || '—' }}
      </div>
    </template>
    {{ text }}
  </n-tooltip>
</template>
