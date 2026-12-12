import { onScopeDispose, ref, toValue } from 'vue'
import { addMovieListItem, listMovieListItems } from '../services/authApi'
import { useDetailSession } from './useDetailSession'

/** 片单选择器按需加载，添加成功后同步列表计数并通知调用方。 */
export function useMoviePlaylists(movie) {
  const { state, requireLogin } = useDetailSession()
  const showPlaylistPicker = ref(false)
  const userMovieLists = ref([])
  const playlistLoading = ref(false)
  const playlistMessage = ref('')
  const playlistError = ref('')
  let messageTimer
  let disposed = false

  async function loadUserMovieLists() {
    if (!state.token) return
    try {
      userMovieLists.value = await listMovieListItems(state.token, state.tokenType) || []
    } catch {
      // 首次加载失败仍可重新打开片单选择器重试。
    }
  }

  function togglePlaylistPicker() {
    if (!requireLogin()) return
    showPlaylistPicker.value = !showPlaylistPicker.value
    if (showPlaylistPicker.value && !userMovieLists.value.length) loadUserMovieLists()
  }

  async function addToPlaylist(listId, listName) {
    const movieId = toValue(movie)?.id
    if (!state.token || !movieId || playlistLoading.value) return false
    playlistLoading.value = true
    playlistMessage.value = ''
    playlistError.value = ''
    try {
      await addMovieListItem(state.token, { listId, movieId, note: '' }, state.tokenType)
      if (disposed) return true
      const list = userMovieLists.value.find((entry) => entry.id === listId)
      if (list) {
        list.items ??= []
        list.items.push({ movieId })
      }
      playlistMessage.value = `已添加到「${listName}」`
      showPlaylistPicker.value = false
      clearTimeout(messageTimer)
      messageTimer = setTimeout(() => { playlistMessage.value = '' }, 3000)
      return true
    } catch (err) {
      playlistError.value = err.message || '添加失败'
      return false
    } finally {
      playlistLoading.value = false
    }
  }

  onScopeDispose(() => {
    disposed = true
    clearTimeout(messageTimer)
  })

  return {
    showPlaylistPicker, userMovieLists, playlistLoading, playlistMessage, playlistError,
    loadUserMovieLists, togglePlaylistPicker, addToPlaylist,
  }
}
