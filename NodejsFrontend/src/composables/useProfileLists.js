import { computed, ref } from 'vue'

const searchableFields = {
  actor: (item) => [item.name, ...(item.highlights || []), item.bio],
  role: (item) => [item.name, item.from, ...(item.traits || []), item.summary],
  movieList: (item) => [item.name, ...(item.items || []).map((entry) => entry?.movie?.title)],
  movie: (item) => [item.title, item.genre, item.language, item.type, item.director, item.summary],
}

/** 返回原始条目，方便按对象身份跨搜索结果选择或删除。 */
export function filterProfileItems(type, items, search) {
  const query = search.trim().toLowerCase()
  if (!query) return items
  return items.filter((item) =>
    searchableFields[type](item).filter(Boolean).join(' ').toLowerCase().includes(query),
  )
}

/** 列表和详情可叠放，关闭详情时保留底层搜索与片单位置。 */
export function useProfileLists(collections) {
  const list = ref(null)
  const detailModal = ref(null)
  const listModal = computed(() => {
    if (!list.value) return null
    const { type, initialPlaylistId } = list.value
    return { type, initialPlaylistId, items: collections[type].value }
  })

  function openList(type, initialPlaylistId = null) {
    list.value = { type, initialPlaylistId }
  }

  function closeList() {
    list.value = null
  }

  function openDetail(type, item) {
    if (item) detailModal.value = { type, item }
  }

  return { listModal, openList, closeList, detailModal, openDetail }
}
