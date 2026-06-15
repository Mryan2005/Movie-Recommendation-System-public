<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/authStore'
import {
  addMovieListItem,
  createMovieList,
  deleteMovieList,
  deleteMovieListItem,
  getMovie,
  createMovieComment,
  listMovieComments,
  listMovieListItems,
  listMovies,
  updateMovieListItem,
  submitFeedback,
  getUserPreferences,
  updateFavoriteMovies,
  toggleCommentLike,
  deleteMovieComment,
} from '../services/authApi'
import { mapMovie, proxyImage } from '../utils/profileMapping'

const auth = useAuthStore()
const router = useRouter()

const movieLists = ref([])
const listLoading = ref(false)
const listError = ref('')
const listSuccess = ref('')
const newListName = ref('')
const selectedListId = ref(null)

const catalogMovies = ref([])
const catalogLoading = ref(false)
const catalogError = ref('')
const newMovieId = ref(null)
const newNote = ref('')

const editItemId = ref(null)
const editNote = ref('')

// ── Movie detail modal ──
const detailModal = ref(null)
const detailMovie = ref(null)
const detailMovieLoading = ref(false)

const createMovieThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='200'><rect width='100%' height='100%' rx='10' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='16' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const buildMovieDetail = (data) => ({
  id: data.id,
  title: data.title,
  originalTitle: data.aka || '',
  year: data.releasePremiere?.slice(0, 4) || '',
  duration: data.runtime ? `${data.runtime} 分钟` : '',
  genres: [data.genre, data.mainType].filter(Boolean),
  director: data.director || '',
  summary: data.synopsis || '暂无简介。',
  cast: (data.castList && data.castList.length
    ? data.castList.map((c) => ({
        id: c.actorId,
        name: c.name,
        role: c.role || '',
        image: c.imageUrl ? proxyImage(c.imageUrl) : createMovieThumb(c.name, '#1e3a8a'),
      }))
    : (data.cast || '').split(/[、/,，]/).map((name) => {
        name = name.trim()
        return name ? { id: null, name, role: '', image: createMovieThumb(name, '#1e3a8a') } : null
      }).filter(Boolean)
  ),
  image: data.posterImageUrl ? proxyImage(data.posterImageUrl) : createMovieThumb(data.title),
  country: data.countryRegion || '',
  language: data.language || '',
  releaseDate: data.releasePremiere || '',
})

const DEFAULT_MODAL_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }
const modalSize = ref({ ...DEFAULT_MODAL_SIZE })
const resizeState = ref({ active: false, startX: 0, startY: 0, startW: DEFAULT_MODAL_SIZE.width, startH: DEFAULT_MODAL_SIZE.height })

const clampModalSize = (w, h) => {
  const maxW = Math.min(MAX_SIZE.width, window.innerWidth - 32)
  const maxH = Math.min(MAX_SIZE.height, window.innerHeight - 32)
  return {
    width: Math.min(Math.max(w, MIN_SIZE.width), Math.max(maxW, MIN_SIZE.width)),
    height: Math.min(Math.max(h, MIN_SIZE.height), Math.max(maxH, MIN_SIZE.height)),
  }
}

const resetModalSize = () => {
  modalSize.value = clampModalSize(DEFAULT_MODAL_SIZE.width, DEFAULT_MODAL_SIZE.height)
}

const handleResizeMove = (e) => {
  if (!resizeState.value.active) return
  const dx = e.clientX - resizeState.value.startX
  const dy = e.clientY - resizeState.value.startY
  modalSize.value = clampModalSize(resizeState.value.startW + dx, resizeState.value.startH + dy)
}

const stopResizeListeners = () => {
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
}

const stopResize = () => {
  resizeState.value.active = false
  stopResizeListeners()
}

const startResize = (e) => {
  e.preventDefault()
  resizeState.value = {
    active: true,
    startX: e.clientX,
    startY: e.clientY,
    startW: modalSize.value.width,
    startH: modalSize.value.height,
  }
  window.addEventListener('mousemove', handleResizeMove)
  window.addEventListener('mouseup', stopResize)
}

const detailModalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

const comments = ref([])
const commentsLoading = ref(false)
const newComment = ref({ rating: 5, text: '' })
const sortMode = ref('newest')

const loadComments = async (movieId) => {
  commentsLoading.value = true
  try {
    const data = await listMovieComments(movieId, sortMode.value, auth.state.token)
    comments.value = (data || []).map((c) => ({
      id: c.id,
      userId: c.userId, user: c.nickname || c.username || '匿名',
      rating: c.rating, text: c.content, time: formatTime(c.createdAt),
      likesCount: c.likesCount || 0,
      liked: c.likedByCurrentUser || false,
      emotionTag: c.emotionTag || '',
      sentiment: c.sentiment || '',
    }))
  } catch { comments.value = [] } finally { commentsLoading.value = false }
}

const formatTime = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(dateStr), now = new Date(), diff = now - d
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} 天前`
  return d.toLocaleDateString('zh-CN')
}

const setSort = (mode) => {
  sortMode.value = mode
  const movieId = detailMovie.value?.id || movie.value?.id
  if (movieId) loadComments(movieId)
}

const toggleLike = async (comment) => {
  if (!auth.state.token) return
  try {
    await toggleCommentLike(auth.state.token, comment.id)
    const movieId = detailMovie.value?.id || movie.value?.id
    if (movieId) await loadComments(movieId)
  } catch { /* silently fail */ }
}

const deleteComment = async (comment) => {
  const movieId = detailMovie.value?.id || movie.value?.id
  if (!auth.state.token || !movieId) return
  if (!confirm('确定删除该评论吗？')) return
  try {
    await deleteMovieComment(auth.state.token, comment.id)
    if (movieId) await loadComments(movieId)
  } catch { /* silently fail */ }
}

const currentUserId = computed(() => auth.state.user?.id)

// ── Favorites & playlist ──
const isFavorited = ref(false)
const favoriteLoading = ref(false)
const favoriteMessage = ref('')
const favoriteError = ref('')
const showPlaylistPicker = ref(false)
const userMovieLists = ref([])
const playlistLoading = ref(false)
const playlistMessage = ref('')
const playlistError = ref('')
const playlistTimeout = ref(null)

const checkFavoriteStatus = async (movieId) => {
  if (!movieId || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(movieId)
  } catch { /* silently fail */ }
}

const addMovieToFavorites = async () => {
  if (!detailMovie.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    const ids = Array.from(new Set([...existingIds, detailMovie.value.id]))
    await updateFavoriteMovies(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已标记为看过且喜欢'
  } catch (err) {
    favoriteError.value = err.message || '收藏失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const removeMovieFromFavorites = async () => {
  if (!detailMovie.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    const ids = existingIds.filter((id) => id !== detailMovie.value.id)
    await updateFavoriteMovies(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已取消喜欢'
  } catch (err) {
    favoriteError.value = err.message || '取消收藏失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const loadUserMovieLists = async () => {
  if (!auth.state.token) return
  try {
    const response = await listMovieListItems(auth.state.token, auth.state.tokenType)
    userMovieLists.value = response || []
  } catch { /* silently fail */ }
}

const togglePlaylistPicker = () => {
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  showPlaylistPicker.value = !showPlaylistPicker.value
  if (showPlaylistPicker.value && !userMovieLists.value.length) {
    loadUserMovieLists()
  }
}

const addToPlaylist = async (listId, listName) => {
  if (!auth.state.token || !detailMovie.value?.id) return
  playlistLoading.value = true
  playlistMessage.value = ''
  playlistError.value = ''
  try {
    await addMovieListItem(
      auth.state.token,
      { listId, movieId: detailMovie.value.id, note: '' },
      auth.state.tokenType
    )
    const targetList = userMovieLists.value.find((l) => l.id === listId)
    if (targetList) {
      if (!targetList.items) targetList.items = []
      targetList.items.push({ movieId: detailMovie.value.id })
    }
    playlistMessage.value = `已添加到「${listName}」`
    showPlaylistPicker.value = false
    if (playlistTimeout.value) clearTimeout(playlistTimeout.value)
    playlistTimeout.value = setTimeout(() => { playlistMessage.value = '' }, 3000)
  } catch (e) {
    playlistError.value = e.message || '添加失败'
  } finally {
    playlistLoading.value = false
  }
}

// ── Feedback ──
const showFeedbackForm = ref(false)
const feedbackContent = ref('')
const feedbackLoading = ref(false)
const feedbackMessage = ref('')
const feedbackError = ref('')
const feedbackTimeout = ref(null)

const toggleFeedbackForm = () => {
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  showFeedbackForm.value = !showFeedbackForm.value
  feedbackContent.value = ''
  feedbackMessage.value = ''
  feedbackError.value = ''
}

const submitFeedbackHandler = async () => {
  if (!feedbackContent.value.trim()) return
  if (!detailMovie.value?.id || !auth.state.token) return
  feedbackLoading.value = true
  feedbackMessage.value = ''
  feedbackError.value = ''
  try {
    await submitFeedback(auth.state.token, {
      targetId: detailMovie.value.id,
      targetType: 'movie',
      targetName: detailMovie.value.title,
      content: feedbackContent.value.trim(),
    })
    feedbackMessage.value = '感谢您的纠错反馈！'
    feedbackContent.value = ''
    if (feedbackTimeout.value) clearTimeout(feedbackTimeout.value)
    feedbackTimeout.value = setTimeout(() => {
      showFeedbackForm.value = false
      feedbackMessage.value = ''
    }, 2000)
  } catch (err) {
    feedbackError.value = err.message || '提交失败，请稍后重试'
  } finally {
    feedbackLoading.value = false
  }
}

const submitComment = async () => {
  if (!newComment.value.text || !auth.state.token || !detailMovie.value) return
  try {
    await createMovieComment(auth.state.token, detailMovie.value.id, {
      rating: newComment.value.rating, content: newComment.value.text,
    })
    newComment.value = { rating: 5, text: '' }
    await loadComments(detailMovie.value.id)
  } catch { /* silently fail */ }
}

const openDetail = (movie) => {
  if (!movie?.id) return
  resetModalSize()
  detailMovie.value = null
  detailMovieLoading.value = true
  detailModal.value = true
  // Reset state
  isFavorited.value = false
  showPlaylistPicker.value = false
  showFeedbackForm.value = false
  feedbackContent.value = ''
  favoriteMessage.value = ''
  playlistMessage.value = ''
  getMovie(movie.id).then((data) => {
    detailMovie.value = buildMovieDetail(data)
    loadComments(movie.id)
    checkFavoriteStatus(movie.id)
  }).catch(() => {
    detailMovie.value = null
  }).finally(() => {
    detailMovieLoading.value = false
  })
}

const closeDetail = () => {
  detailModal.value = false
  detailMovie.value = null
  detailMovieLoading.value = false
}

const movieOptions = computed(() => catalogMovies.value.map((movie) => mapMovie(movie)))

const loadCatalog = async () => {
  catalogError.value = ''
  catalogLoading.value = true
  try {
    const response = await listMovies(1, 100)
    catalogMovies.value = response?.items || []
  } catch (error) {
    catalogError.value = error.message || '加载影视清单失败'
  } finally {
    catalogLoading.value = false
  }
}

const loadList = async () => {
  if (!auth.state.token) return
  listError.value = ''
  listLoading.value = true
  try {
    const response = await listMovieListItems(auth.state.token, auth.state.tokenType)
    movieLists.value = (response || []).map((list) => ({
      id: list.id,
      name: list.name || '',
      items: (list.items || [])
        .filter((item) => item?.movie)
        .map((item) => ({
          id: item.id,
          listId: item.listId,
          note: item.note || '',
          movie: mapMovie(item.movie),
        })),
    }))
    if (!selectedListId.value || !movieLists.value.some((list) => list.id === selectedListId.value)) {
      selectedListId.value = movieLists.value[0]?.id || null
    }
  } catch (error) {
    listError.value = error.message || '加载片单失败'
  } finally {
    listLoading.value = false
  }
}

const resetForm = () => {
  newMovieId.value = null
  newNote.value = ''
}

const createList = async () => {
  if (!auth.state.token || !newListName.value.trim()) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    const created = await createMovieList(
      auth.state.token,
      { name: newListName.value.trim() },
      auth.state.tokenType
    )
    newListName.value = ''
    listSuccess.value = '片单已创建'
    await loadList()
    if (created?.id) {
      selectedListId.value = created.id
    }
  } catch (error) {
    listError.value = error.message || '创建片单失败'
  } finally {
    listLoading.value = false
  }
}

const addItem = async () => {
  if (!auth.state.token || !selectedListId.value || !newMovieId.value) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await addMovieListItem(
      auth.state.token,
      { listId: selectedListId.value, movieId: newMovieId.value, note: newNote.value.trim() },
      auth.state.tokenType
    )
    listSuccess.value = '已加入片单'
    resetForm()
    await loadList()
  } catch (error) {
    listError.value = error.message || '加入片单失败'
  } finally {
    listLoading.value = false
  }
}

const startEdit = (item) => {
  editItemId.value = item.id
  editNote.value = item.note || ''
}

const cancelEdit = () => {
  editItemId.value = null
  editNote.value = ''
}

const saveEdit = async (item) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await updateMovieListItem(
      auth.state.token,
      item.id,
      { note: editNote.value.trim() },
      auth.state.tokenType
    )
    listSuccess.value = '片单已更新'
    cancelEdit()
    await loadList()
  } catch (error) {
    listError.value = error.message || '更新片单失败'
  } finally {
    listLoading.value = false
  }
}

const removeItem = async (itemId) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    listSuccess.value = '已移除片单'
    await loadList()
  } catch (error) {
    listError.value = error.message || '移除片单失败'
  } finally {
    listLoading.value = false
  }
}

const removeList = async (listId) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await deleteMovieList(auth.state.token, listId, auth.state.tokenType)
    listSuccess.value = '片单已删除'
    await loadList()
  } catch (error) {
    listError.value = error.message || '删除片单失败'
  } finally {
    listLoading.value = false
  }
}

onMounted(() => {
  resetModalSize()
  loadCatalog()
  loadList()
})

onBeforeUnmount(() => {
  stopResizeListeners()
})
</script>

<template>
  <div class="page-stack">
    <div class="panel">
      <header>
        <div>创建片单</div>
        <span class="pill">支持多个片单</span>
      </header>
      <p class="muted">一个用户可创建多个片单，每个片单内电影不可重复。</p>
      <div class="form-grid" style="margin-top: 16px">
        <div class="field">
          <label>片单名称</label>
          <input v-model.trim="newListName" placeholder="例如：周末观影、科幻合集" />
        </div>
      </div>
      <div class="form-actions">
        <button class="primary-btn" type="button" :disabled="listLoading || !newListName" @click="createList">
          {{ listLoading ? '处理中...' : '创建片单' }}
        </button>
      </div>
      <p v-if="listError" class="alert error">{{ listError }}</p>
      <p v-if="listSuccess" class="alert success">{{ listSuccess }}</p>
    </div>

    <div class="panel">
      <header>
        <div>添加电影到片单</div>
        <span class="pill">可编辑</span>
      </header>
      <div class="form-grid" style="margin-top: 16px">
        <div class="field">
          <label>选择片单</label>
          <select v-model.number="selectedListId" :disabled="listLoading || !movieLists.length">
            <option value="">选择片单</option>
            <option v-for="list in movieLists" :key="list.id" :value="list.id">{{ list.name }}</option>
          </select>
        </div>
        <div class="field">
          <label>选择影视</label>
          <select v-model.number="newMovieId" :disabled="catalogLoading || !movieOptions.length">
            <option value="">选择影视</option>
            <option v-for="movie in movieOptions" :key="movie.id" :value="movie.id">{{ movie.title }}</option>
          </select>
          <p v-if="catalogError" class="alert error">{{ catalogError }}</p>
        </div>
        <div class="field">
          <label>备注</label>
          <input v-model="newNote" placeholder="想看的原因、标签或备注" />
        </div>
      </div>
      <div class="form-actions">
        <button
          class="primary-btn"
          type="button"
          :disabled="listLoading || !selectedListId || !newMovieId"
          @click="addItem"
        >
          {{ listLoading ? '处理中...' : '加入片单' }}
        </button>
        <button class="ghost-btn" type="button" :disabled="listLoading" @click="resetForm">清空</button>
      </div>
    </div>

    <div class="panel">
      <header>
        <div>片单列表</div>
        <span class="pill-blue">{{ movieLists.length }} 个片单</span>
      </header>
      <p v-if="listLoading" class="muted">片单加载中...</p>
      <div class="page-stack">
        <div v-for="list in movieLists" :key="list.id" class="mini-card">
          <div class="section-head">
            <h4>
              <RouterLink :to="`/playlist/${list.id}`" class="playlist-link">{{ list.name }}</RouterLink>
            </h4>
            <div class="section-actions">
              <span class="pill-blue">{{ list.items.length }} 项</span>
              <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="removeList(list.id)">
                删除片单
              </button>
            </div>
          </div>
          <ul class="list">
            <li v-for="item in list.items" :key="item.id" class="list-item">
              <div class="row" style="flex:1; min-width:0; cursor:pointer;" role="button" tabindex="0" @click="openDetail(item.movie)">
                <div class="thumb large" :style="{ backgroundImage: `url(${item.movie.image})` }"></div>
                <div>
                  <strong>{{ item.movie.title }}</strong>
                  <p class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</p>
                  <p v-if="item.note" class="muted">备注：{{ item.note }}</p>
                </div>
              </div>
              <div v-if="editItemId === item.id" class="inline-form" style="flex:1; min-width:0;">
                <input v-model="editNote" placeholder="更新备注" />
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="saveEdit(item)">保存</button>
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="cancelEdit">取消</button>
              </div>
              <div class="inline-actions">
                <button v-if="editItemId !== item.id" class="ghost-btn tiny" type="button" @click="startEdit(item)">编辑</button>
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="removeItem(item.id)">移除</button>
              </div>
            </li>
          </ul>
          <p v-if="!list.items.length" class="muted">该片单暂无影视</p>
        </div>
      </div>
      <p v-if="!movieLists.length && !listLoading" class="muted">还没有创建任何片单</p>
    </div>
  </div>

  <div v-if="detailModal" class="detail-backdrop" @click.self="closeDetail">
    <div class="detail-modal movie-detail-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeDetail">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="detailMovieLoading" class="md-loading">加载中...</div>
      <template v-else-if="detailMovie">
        <div class="md-inner">
          <div class="md-left">
            <div class="md-poster" :style="{ backgroundImage: `url(${detailMovie.image})` }"></div>
            <div class="md-genre-tags">
              <span v-for="g in detailMovie.genres" :key="g" class="md-tag">{{ g }}</span>
            </div>
            <div v-if="auth.isLoggedIn.value" class="detail-actions">
              <button
                v-if="isFavorited"
                class="ghost-btn tiny danger"
                type="button"
                :disabled="favoriteLoading"
                @click="removeMovieFromFavorites"
              >
                {{ favoriteLoading ? '处理中...' : '取消喜欢' }}
              </button>
              <button
                v-else
                class="ghost-btn tiny"
                type="button"
                :disabled="favoriteLoading"
                @click="addMovieToFavorites"
              >
                {{ favoriteLoading ? '处理中...' : '看过且喜欢' }}
              </button>
              <div class="playlist-picker-wrapper">
                <button class="ghost-btn tiny" type="button" :disabled="playlistLoading" @click="togglePlaylistPicker">
                  {{ playlistLoading ? '添加中...' : '添加到片单 ▾' }}
                </button>
                <div v-if="showPlaylistPicker" class="playlist-dropdown">
                  <div v-if="!userMovieLists.length" class="playlist-empty">
                    暂无片单，<RouterLink to="/movie-list">去创建</RouterLink>
                  </div>
                  <div
                    v-for="list in userMovieLists"
                    :key="list.id"
                    class="playlist-option"
                    @click="addToPlaylist(list.id, list.name)"
                  >
                    <span>{{ list.name }}</span>
                    <span class="playlist-count">{{ (list.items || []).length }} 部</span>
                  </div>
                  <div class="playlist-footer">
                    <RouterLink to="/movie-list">+ 创建新片单</RouterLink>
                  </div>
                </div>
              </div>
              <p v-if="favoriteMessage" class="alert success" style="font-size:12px;">{{ favoriteMessage }}</p>
              <p v-if="favoriteError" class="alert error" style="font-size:12px;">{{ favoriteError }}</p>
              <p v-if="playlistMessage" class="alert success" style="font-size:12px;">{{ playlistMessage }}</p>
              <p v-if="playlistError" class="alert error" style="font-size:12px;">{{ playlistError }}</p>
            </div>
          </div>
          <div class="md-right">
            <div class="md-title-block">
              <div class="md-title-row">
                <h2 class="md-title">{{ detailMovie.title }}</h2>
                <RouterLink :to="`/movie-detail/${detailMovie.id}`" class="md-fullpage-link" title="在独立页面查看">🔗</RouterLink>
              </div>
              <p v-if="detailMovie.originalTitle" class="md-original-title">{{ detailMovie.originalTitle }}</p>
              <div class="md-meta">
                <span v-if="detailMovie.year">{{ detailMovie.year }}</span>
                <span v-if="detailMovie.duration">{{ detailMovie.duration }}</span>
                <span v-if="detailMovie.country">{{ detailMovie.country }}</span>
                <span v-if="detailMovie.language">{{ detailMovie.language }}</span>
              </div>
            </div>
            <div class="md-info">
              <p v-if="detailMovie.director"><span class="info-label">导演</span>{{ detailMovie.director }}</p>
              <p v-if="detailMovie.releaseDate"><span class="info-label">上映</span>{{ detailMovie.releaseDate }}</p>
              <p class="md-synopsis">{{ detailMovie.summary }}</p>
            </div>

            <!-- Feedback -->
            <div class="md-feedback-section">
              <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
                {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
              </button>
              <div v-if="showFeedbackForm" class="md-feedback-form">
                <textarea
                  v-model="feedbackContent"
                  placeholder="请描述内容中的错误，例如：上映日期有误、导演信息不正确…"
                  class="md-feedback-textarea"
                  rows="3"
                ></textarea>
                <div class="md-feedback-actions">
                  <button
                    class="md-submit-btn"
                    type="button"
                    :disabled="feedbackLoading || !feedbackContent.trim()"
                    @click="submitFeedbackHandler"
                  >
                    {{ feedbackLoading ? '提交中...' : '提交' }}
                  </button>
                </div>
                <p v-if="feedbackMessage" class="alert success" style="margin-top:6px;">{{ feedbackMessage }}</p>
                <p v-if="feedbackError" class="alert error" style="margin-top:6px;">{{ feedbackError }}</p>
              </div>
            </div>

            <div v-if="detailMovie.cast?.length" class="md-cast">
              <h4 class="md-section-head">主演</h4>
              <div class="md-cast-list">
                <div v-for="actor in detailMovie.cast" :key="actor.name" class="md-cast-item">
                  <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></RouterLink>
                  <div v-else class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></div>
                  <div class="md-cast-name">{{ actor.name }}</div>
                  <div class="md-cast-role">{{ actor.role }}</div>
                </div>
              </div>
            </div>
            <div class="ad-comments">
              <h4 class="md-section-head">观众评论 <span class="ad-count-badge">{{ comments.length }}</span></h4>
              <span class="ad-sort-tabs">
                <button :class="['ad-sort-tab', { active: sortMode === 'newest' }]" @click="setSort('newest')">最新</button>
                <button :class="['ad-sort-tab', { active: sortMode === 'hottest' }]" @click="setSort('hottest')">最热</button>
              </span>
              <div v-if="auth.isLoggedIn.value" class="ad-comment-form">
                <input v-model.number="newComment.rating" type="number" min="1" max="5" placeholder="1-5" class="ad-input ad-input-sm" />
                <input v-model="newComment.text" placeholder="写下你的想法…" class="ad-input ad-input-flex" @keyup.enter="submitComment" />
                <button class="ad-submit-btn" type="button" @click="submitComment">发布</button>
              </div>
              <p v-else class="muted" style="margin-bottom:10px;"><RouterLink to="/login">登录</RouterLink> 后即可发表评论</p>
              <ul class="ad-comment-list">
                <li v-for="(c, i) in comments" :key="i" class="ad-comment-item">
                  <RouterLink v-if="c.userId" :to="`/users/${c.userId}`" class="ad-comment-user"><strong>{{ c.user }}</strong></RouterLink>
                <strong v-else>{{ c.user }}</strong>
                  <span class="ad-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                  <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
                  <span v-if="c.emotionTag" class="emotion-tags">
                <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
              </span>
                  <span class="ad-comment-text">{{ c.text }}</span>
                <button class="ad-like-btn" :class="{ liked: c.liked }" @click="toggleLike(c)" :title="c.liked ? '取消点赞' : '点赞'">
                  {{ c.liked ? '❤️' : '🤍' }} {{ c.likesCount || '' }}
                </button>
                <button v-if="currentUserId === c.userId" class="ad-delete-btn" @click="deleteComment(c)" title="删除评论">🗑</button>
                  <span class="ad-time">{{ c.time }}</span>
                </li>
              </ul>
            </div>
          </div>
        </div>
      </template>
      <p v-else class="md-loading">暂无电影详情</p>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.playlist-link {
  color: #0f172a;
  text-decoration: none;
}
.playlist-link:hover {
  color: #2563eb;
  text-decoration: underline;
}

/* ── Modal ── */
.movie-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* ── Movie detail in modal ── */
.md-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.md-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.md-left {
  width: 180px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-poster {
  width: 120px;
  height: 172px;
  border-radius: 10px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.md-genre-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.md-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.md-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.md-title {
  margin: 0 0 2px;
  font-size: 20px;
  font-weight: 800;
  color: #0f172a;
}

.md-fullpage-link {
  flex-shrink: 0;
  font-size: 15px;
  text-decoration: none;
  opacity: 0.5;
  transition: opacity 0.15s;
  line-height: 1;
  padding: 2px;
}

.md-fullpage-link:hover {
  opacity: 1;
}

.md-original-title {
  margin: 0 0 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.5);
}

.md-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.65);
}

.md-meta span::after {
  content: '·';
  margin-left: 8px;
  opacity: 0.5;
}

.md-meta span:last-child::after {
  content: '';
}

.md-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-info p {
  margin: 0;
}

.info-label {
  display: inline-block;
  width: 32px;
  color: rgba(15, 23, 42, 0.45);
  margin-right: 6px;
}

.md-synopsis {
  margin-top: 4px !important;
  line-height: 1.65;
  color: rgba(15, 23, 42, 0.70) !important;
  white-space: pre-wrap;
}

.md-section-head {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

/* ── Cast ── */
.md-cast {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-cast-list {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.md-cast-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 64px;
  text-align: center;
}

.md-cast-thumb {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  display: block;
}

.md-cast-name {
  font-size: 11px;
  font-weight: 600;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 64px;
}

.md-cast-role {
  font-size: 10px;
  color: rgba(15, 23, 42, 0.50);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 64px;
}

/* ── Comments ── */
.ad-comments { padding-top: 10px; }
.ad-count-badge {
  background: rgba(15, 23, 42, 0.08); border-radius: 999px; padding: 1px 7px;
  font-size: 12px; font-weight: 600; color: #334155;
}
.ad-comment-form { display: flex; gap: 6px; margin-bottom: 10px; flex-wrap: wrap; }
.ad-input {
  padding: 6px 10px; border-radius: 8px; border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04); color: #1e293b; font-size: 13px; outline: none; min-width: 0;
}
.ad-input::placeholder { color: rgba(15, 23, 42, 0.38); }
.ad-input-sm { width: 52px; }
.ad-input-flex { flex: 1; min-width: 120px; }
.ad-submit-btn {
  padding: 6px 14px; border-radius: 8px; border: 1px solid rgba(15, 23, 42, 0.14);
  background: rgba(15, 23, 42, 0.08); color: #1e293b; font-weight: 700; font-size: 13px;
  cursor: pointer; transition: background 0.15s ease;
}
.ad-submit-btn:hover { background: rgba(15, 23, 42, 0.14); }
.ad-comment-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 8px; }
.ad-comment-item {
  background: rgba(15, 23, 42, 0.04); border-radius: 8px; padding: 8px 10px;
  font-size: 13px; color: rgba(15, 23, 42, 0.80); display: flex; flex-wrap: wrap; gap: 6px; align-items: center;
}
.ad-star-rating { color: #f59e0b; font-size: 12px; }
.ad-comment-text { flex: 1; min-width: 0; }
.ad-time { font-size: 11px; color: rgba(15, 23, 42, 0.38); white-space: nowrap; }
.ad-sort-tabs { display: flex; gap: 2px; margin-left: auto; }
.ad-sort-tab {
  padding: 2px 10px; border-radius: 999px; border: 1px solid rgba(15, 23, 42, 0.12);
  background: transparent; color: rgba(15, 23, 42, 0.55); font-size: 12px; cursor: pointer;
  transition: all 0.15s;
}
.ad-sort-tab.active { background: rgba(15, 23, 42, 0.08); color: #0f172a; font-weight: 600;
  border-color: rgba(15, 23, 42, 0.2); }
.ad-sort-tab:hover:not(.active) { background: rgba(15, 23, 42, 0.04); }
.ad-like-btn {
  background: none; border: none; cursor: pointer; font-size: 13px; padding: 2px 4px;
  opacity: 0.7; transition: opacity 0.15s;
}
.ad-like-btn:hover { opacity: 1; }
.ad-like-btn.liked { opacity: 1; }
.ad-comment-user { color: inherit; text-decoration: none; }
.ad-comment-user:hover { color: #2563eb; text-decoration: underline; }
.ad-delete-btn { background: none; border: none; cursor: pointer; font-size: 12px; opacity: 0.4; transition: opacity 0.15s; padding: 2px; }
.ad-delete-btn:hover { opacity: 1; }

/* ── Actions (favorite / playlist) ── */
.detail-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}
.playlist-picker-wrapper {
  position: relative;
}
.playlist-dropdown {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: 6px;
  background: #fff;
  border: 1px solid var(--border, #e2e8f0);
  border-radius: 10px;
  box-shadow: 0 8px 24px rgba(0,0,0,0.12);
  min-width: 200px;
  max-height: 260px;
  overflow-y: auto;
  z-index: 100;
  padding: 6px;
}
.playlist-option {
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
}
.playlist-option:hover {
  background: #f1f5f9;
}
.playlist-count {
  font-size: 12px;
  color: var(--muted, #94a3b8);
}
.playlist-empty {
  padding: 8px 10px;
  font-size: 13px;
  color: var(--muted, #94a3b8);
}
.playlist-footer {
  padding: 8px 10px;
  border-top: 1px solid var(--border, #e2e8f0);
  font-size: 13px;
  margin-top: 4px;
}
.playlist-footer a {
  color: var(--primary, #3b82f6);
  text-decoration: none;
}

/* ── Feedback section ── */
.md-feedback-section {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}
.md-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.md-feedback-textarea {
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  resize: vertical;
  font-family: inherit;
}
.md-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.md-feedback-actions {
  display: flex;
  gap: 6px;
}
</style>
