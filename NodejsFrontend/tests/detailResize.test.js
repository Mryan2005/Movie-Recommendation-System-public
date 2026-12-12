import { afterEach, expect, it, vi } from 'vitest'
import { createRenderer } from 'vue'
import { useDetailResize } from '../src/composables/useDetailResize'

afterEach(() => vi.unstubAllGlobals())

it('clamps size to the viewport and releases listeners on mouseup or unmount', () => {
  const viewport = Object.assign(new EventTarget(), { innerWidth: 900, innerHeight: 600 })
  vi.stubGlobal('window', viewport)
  const remove = vi.spyOn(viewport, 'removeEventListener')
  const renderer = createRenderer({ createComment: () => ({}), insert: vi.fn(), remove: vi.fn() })
  let modal
  const app = renderer.createApp({
    setup() {
      modal = useDetailResize()
      return () => null
    },
  })
  app.mount({})
  const start = { clientX: 0, clientY: 0, preventDefault: vi.fn() }
  const move = (clientX, clientY) =>
    viewport.dispatchEvent(Object.assign(new Event('mousemove'), { clientX, clientY }))

  expect(modal.modalStyle.value).toEqual({ width: '868px', height: '568px' })
  modal.startResize(start)
  move(-500, -500)
  expect(modal.modalStyle.value).toEqual({ width: '620px', height: '360px' })
  viewport.dispatchEvent(new Event('mouseup'))
  move(800, 800)
  expect(modal.modalStyle.value.width).toBe('620px')
  viewport.innerWidth = 1600
  viewport.innerHeight = 1200
  modal.startResize(start)
  move(800, 800)
  expect(modal.modalStyle.value).toEqual({ width: '1200px', height: '800px' })
  app.unmount()
  expect(remove.mock.calls.map(([name]) => name)).toEqual(['mousemove', 'mouseup', 'mousemove', 'mouseup'])
})
