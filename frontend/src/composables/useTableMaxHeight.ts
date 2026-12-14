import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 计算表格最大高度：窗口高度减去顶栏 / 页头 / 分页 / 页脚的占用。
 * 用于让表格内部滚动、表头吸顶、分页靠近卡片底部。
 */
export function useTableMaxHeight(offset = 330, min = 280, max = 900) {
  const height = ref(Math.max(min, 520))

  function update() {
    height.value = Math.min(max, Math.max(min, window.innerHeight - offset))
  }

  onMounted(() => {
    update()
    window.addEventListener('resize', update)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', update)
  })

  return height
}
