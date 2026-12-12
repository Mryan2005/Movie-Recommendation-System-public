import { ref, watch } from 'vue'

/**
 * Search the catalog after typing stops. Selection survives changes of query.
 * Invalidate both the timer and any pending response on a new query or unmount.
 * @param {Function} list paginated catalog endpoint
 * @param {number} pageSize
 */
export function useCatalogSelection(list, pageSize) {
  const keyword = ref('')
  const results = ref([])
  const loading = ref(false)
  const selected = ref([])

  watch(keyword, (input, previous, onCleanup) => {
    const query = input.trim()
    results.value = []
    loading.value = Boolean(query)
    if (!query) return

    let active = true
    const timer = setTimeout(async () => {
      try {
        const response = await list(1, pageSize, query)
        if (active) results.value = response?.items || []
      } catch {
        if (active) results.value = []
      } finally {
        if (active) loading.value = false
      }
    }, 300)
    onCleanup(() => {
      active = false
      clearTimeout(timer)
    })
  })

  function toggle(item) {
    const index = selected.value.findIndex(({ id }) => id === item.id)
    if (index < 0) selected.value.push(item)
    else selected.value.splice(index, 1)
  }

  const isSelected = (item) => selected.value.some(({ id }) => id === item.id)
  return { keyword, results, loading, selected, toggle, isSelected }
}
