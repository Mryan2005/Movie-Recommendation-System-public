import { computed, onMounted, onScopeDispose, ref } from 'vue'

const DEFAULT_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }
const WINDOW_MARGIN = 32

// 小屏幕也保留面板最小尺寸，避免挤压内部控件。
function clampSize(width, height) {
  const maxWidth = Math.min(MAX_SIZE.width, window.innerWidth - WINDOW_MARGIN)
  const maxHeight = Math.min(MAX_SIZE.height, window.innerHeight - WINDOW_MARGIN)
  return {
    width: Math.max(MIN_SIZE.width, Math.min(width, maxWidth)),
    height: Math.max(MIN_SIZE.height, Math.min(height, maxHeight)),
  }
}

/** 控制一个详情弹窗的拖拽尺寸。只在拖拽期间监听窗口事件。 */
export function useDetailResize() {
  const size = ref({ ...DEFAULT_SIZE })
  let drag = null

  const modalStyle = computed(() => ({
    width: `${size.value.width}px`,
    height: `${size.value.height}px`,
  }))

  function resetModalSize() {
    size.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  }

  function move(event) {
    if (!drag) return
    size.value = clampSize(
      drag.width + event.clientX - drag.x,
      drag.height + event.clientY - drag.y,
    )
  }

  function stopResize() {
    if (!drag) return
    drag = null
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', stopResize)
  }

  function startResize(event) {
    event.preventDefault()
    drag = { x: event.clientX, y: event.clientY, ...size.value }
    window.addEventListener('mousemove', move)
    window.addEventListener('mouseup', stopResize)
  }

  onMounted(resetModalSize)
  onScopeDispose(stopResize)
  return { modalStyle, startResize, stopResize, resetModalSize }
}
