import { createDiscreteApi } from 'naive-ui'

// 非组件环境（axios 拦截器等）也能用的全局提示
const { message, dialog } = createDiscreteApi(['message', 'dialog'])

export { message, dialog }
