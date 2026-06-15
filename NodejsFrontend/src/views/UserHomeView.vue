<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getUserPublicProfile, getAnimeCharacterMovies, getMovie, getActor, createMovieComment, listMovieComments, toggleCommentLike, deleteMovieComment, createCharacterComment, listCharacterComments, toggleCharacterCommentLike, deleteCharacterComment, submitFeedback, getUserPreferences, updateFavoriteMovies, updateFavoriteActors, updateFavoriteAnimeCharacters, listMovieListItems, addMovieListItem } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, proxyImage } from '../utils/profileMapping'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const profile = ref(null)
const favoriteActors = ref([])
const favoriteRoles = ref([])
const cosplayRoles = ref([])
const favoriteLanguages = ref([])
const likedMovies = ref([])
const movieLists = ref([])

const loading = ref(false)
const error = ref('')

const displayName = computed(() => profile.value?.nickname || profile.value?.username || '用户')
const avatar = computed(() => proxyImage(profile.value?.avatar) || createThumb(displayName.value?.[0] || 'U'))
const genderLabel = computed(() => {
  if (profile.value?.sex === 1) return '男'
  if (profile.value?.sex === 2) return '女'
  return '保密'
})

const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleCos = computed(() => cosplayRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))
const visibleMovieLists = computed(() => movieLists.value.slice(0, 3))

const listModal = ref(null)
const listSearch = ref('')
const detailModal = ref(null)
const detailRoleMovies = ref([])
const detailMovie = ref(null)
const detailMovieLoading = ref(false)
const detailActor = ref(null)
const detailActorLoading = ref(false)
const selectedPlaylistId = ref(null)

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
  movieTags: data.movieTags || data.movie_tags || '',
})

const buildActorDetail = (data) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name?.[0] || 'A'),
  bio: data.introduction || '暂无简介。',
  enName: data.enName || '',
  nationality: data.nationality || '',
  birthdate: data.birthdate || '',
  birthplace: data.birthplace || '',
  occupation: data.occupation || '',
  highlights: data.highlights || [],
  films: (data.filmList || []).map((f) => ({
    movieId: f.movieId,
    title: f.title,
    year: f.year || '',
    role: f.role || '',
  })),
})

const openList = (type) => {
  resetModalSize()
  listModal.value = type
}

const openPlaylistDetail = (listId) => {
  resetModalSize()
  selectedPlaylistId.value = listId
  listModal.value = 'movieList'
}

const closeList = () => {
  listModal.value = null
  selectedPlaylistId.value = null
}

const DEFAULT_MODAL_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }
const modalSize = ref({ ...DEFAULT_MODAL_SIZE })
const resizeState = ref({ active: false, startX: 0, startY: 0, startW: DEFAULT_MODAL_SIZE.width, startH: DEFAULT_MODAL_SIZE.height })

const clampModalSize = (width, height) => {
  const maxWidth = Math.min(MAX_SIZE.width, window.innerWidth - 32)
  const maxHeight = Math.min(MAX_SIZE.height, window.innerHeight - 32)
  return {
    width: Math.min(Math.max(width, MIN_SIZE.width), Math.max(maxWidth, MIN_SIZE.width)),
    height: Math.min(Math.max(height, MIN_SIZE.height), Math.max(maxHeight, MIN_SIZE.height)),
  }
}

const resetModalSize = () => {
  modalSize.value = clampModalSize(DEFAULT_MODAL_SIZE.width, DEFAULT_MODAL_SIZE.height)
}

const detailModalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

const handleResizeMove = (event) => {
  if (!resizeState.value.active) return
  const deltaX = event.clientX - resizeState.value.startX
  const deltaY = event.clientY - resizeState.value.startY
  modalSize.value = clampModalSize(resizeState.value.startW + deltaX, resizeState.value.startH + deltaY)
}

const stopResize = () => {
  resizeState.value.active = false
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
}

const startResize = (event) => {
  event.preventDefault()
  resizeState.value = {
    active: true,
    startX: event.clientX,
    startY: event.clientY,
    startW: modalSize.value.width,
    startH: modalSize.value.height,
  }
  window.addEventListener('mousemove', handleResizeMove)
  window.addEventListener('mouseup', stopResize)
}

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

// ── Character comments ──
const charComments = ref([])
const charCommentsLoading = ref(false)
const newCharComment = ref({ rating: 5, text: '' })
const charSortMode = ref('newest')

const loadCharComments = async (characterId) => {
  charCommentsLoading.value = true
  try {
    const data = await listCharacterComments(characterId, charSortMode.value, auth.state.token)
    charComments.value = (data || []).map((c) => ({
      id: c.id,
      userId: c.userId, user: c.nickname || c.username || '匿名',
      rating: c.rating, text: c.content, time: formatTime(c.createdAt),
      likesCount: c.likesCount || 0,
      liked: c.likedByCurrentUser || false,
    }))
  } catch { charComments.value = [] } finally { charCommentsLoading.value = false }
}

const setCharSort = (mode) => {
  charSortMode.value = mode
  if (detailModal.value?.item?.id) loadCharComments(detailModal.value.item.id)
}

const toggleCharLike = async (comment) => {
  if (!auth.state.token) return
  try {
    await toggleCharacterCommentLike(auth.state.token, comment.id)
    if (detailModal.value?.item?.id) await loadCharComments(detailModal.value.item.id)
  } catch { /* silently fail */ }
}

const deleteCharComment = async (comment) => {
  if (!auth.state.token) return
  if (!confirm('确定删除该评论吗？')) return
  try {
    await deleteCharacterComment(auth.state.token, comment.id)
    if (detailModal.value?.item?.id) await loadCharComments(detailModal.value.item.id)
  } catch { /* silently fail */ }
}

const submitCharComment = async () => {
  if (!newCharComment.value.text || !auth.state.token || !detailModal.value?.item?.id) return
  try {
    await createCharacterComment(auth.state.token, detailModal.value.item.id, {
      rating: newCharComment.value.rating, content: newCharComment.value.text,
    })
    newCharComment.value = { rating: 5, text: '' }
    await loadCharComments(detailModal.value.item.id)
  } catch { /* silently fail */ }
}

const currentUserId = computed(() => auth.state.user?.id)

// ── Favorites & playlist (for detail modal) ──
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

const checkFavoriteStatus = async (type, itemId) => {
  if (!itemId || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    let existingIds = []
    if (type === 'movie') existingIds = (prefs?.favoriteMovies || []).map((i) => i.id).filter(Boolean)
    else if (type === 'actor') existingIds = (prefs?.favoriteActors || []).map((i) => i.id).filter(Boolean)
    else existingIds = (prefs?.favoriteCharacters || []).map((i) => i.id).filter(Boolean)
    isFavorited.value = existingIds.includes(itemId)
  } catch { /* silently fail */ }
}

const addToFavorites = async () => {
  const { type, item } = detailModal.value || {}
  if (!type || !item?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    if (type === 'movie') {
      const existingIds = (prefs?.favoriteMovies || []).map((i) => i.id).filter(Boolean)
      const ids = Array.from(new Set([...existingIds, item.id]))
      await updateFavoriteMovies(auth.state.token, ids, auth.state.tokenType)
      favoriteMessage.value = '已标记为看过且喜欢'
    } else {
      const key = type === 'actor' ? 'favoriteActors' : 'favoriteCharacters'
      const existingIds = (prefs?.[key] || []).map((i) => i.id).filter(Boolean)
      const ids = Array.from(new Set([...existingIds, item.id]))
      if (type === 'actor') await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
      else await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
      favoriteMessage.value = '已添加到喜欢'
    }
    isFavorited.value = true
  } catch (err) {
    favoriteError.value = err.message || '收藏失败'
  } finally {
    favoriteLoading.value = false
  }
}

const removeFromFavorites = async () => {
  const { type, item } = detailModal.value || {}
  if (!type || !item?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    if (type === 'movie') {
      const ids = (prefs?.favoriteMovies || []).map((i) => i.id).filter(Boolean).filter((id) => id !== item.id)
      await updateFavoriteMovies(auth.state.token, ids, auth.state.tokenType)
    } else {
      const key = type === 'actor' ? 'favoriteActors' : 'favoriteCharacters'
      const ids = (prefs?.[key] || []).map((i) => i.id).filter(Boolean).filter((id) => id !== item.id)
      if (type === 'actor') await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
      else await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    }
    isFavorited.value = false
    favoriteMessage.value = '已取消喜欢'
  } catch (err) {
    favoriteError.value = err.message || '操作失败'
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
  const movieId = detailMovie.value?.id
  if (!auth.state.token || !movieId) return
  playlistLoading.value = true
  playlistMessage.value = ''
  playlistError.value = ''
  try {
    await addMovieListItem(
      auth.state.token,
      { listId, movieId, note: '' },
      auth.state.tokenType
    )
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
  if (!auth.state.token) return
  const { type, item } = detailModal.value || {}
  let targetId, targetType, targetName
  if (type === 'movie') {
    targetId = detailMovie.value?.id
    targetType = 'movie'
    targetName = detailMovie.value?.title
  } else if (type === 'actor') {
    targetId = detailActor.value?.id || item?.id
    targetType = 'actor'
    targetName = detailActor.value?.name || item?.name
  } else {
    targetId = item?.id
    targetType = 'character'
    targetName = item?.name
  }
  if (!targetId) return
  feedbackLoading.value = true
  feedbackMessage.value = ''
  feedbackError.value = ''
  try {
    await submitFeedback(auth.state.token, {
      targetId,
      targetType,
      targetName,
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

const openDetail = (type, item) => {
  resetModalSize()
  detailRoleMovies.value = []
  detailMovie.value = null
  detailMovieLoading.value = false
  detailModal.value = { type, item }
  // Reset state
  isFavorited.value = false
  showPlaylistPicker.value = false
  showFeedbackForm.value = false
  feedbackContent.value = ''
  favoriteMessage.value = ''
  playlistMessage.value = ''
  checkFavoriteStatus(type, item.id)
  if ((type === 'role' || type === 'cos') && item.id) {
    getAnimeCharacterMovies(item.id).then((movies) => {
      detailRoleMovies.value = movies || []
    }).catch(() => {
      detailRoleMovies.value = []
    })
    loadCharComments(item.id)
  }
  if (type === 'movie' && item.id) {
    detailMovieLoading.value = true
    getMovie(item.id).then((data) => {
      detailMovie.value = buildMovieDetail(data)
      loadComments(item.id)
    }).catch(() => {
      detailMovie.value = null
    }).finally(() => {
      detailMovieLoading.value = false
    })
  }
  if (type === 'actor' && item.id) {
    detailActorLoading.value = true
    detailActor.value = null
    getActor(item.id).then((data) => {
      detailActor.value = buildActorDetail(data)
    }).catch(() => {
      detailActor.value = null
    }).finally(() => {
      detailActorLoading.value = false
    })
  }
}

const closeDetail = () => {
  detailModal.value = null
  detailRoleMovies.value = []
  detailMovie.value = null
  detailMovieLoading.value = false
  detailActor.value = null
  detailActorLoading.value = false
  charComments.value = []
  if (playlistTimeout.value) clearTimeout(playlistTimeout.value)
  if (feedbackTimeout.value) clearTimeout(feedbackTimeout.value)
}

const listModalData = computed(() => {
  if (!listModal.value) return null
  if (listModal.value === 'movie') {
    return {
      title: '全部看过且喜欢的影视',
      items: likedMovies.value.map((item, idx) => ({ item, idx })),
      type: 'movie',
    }
  }
  if (listModal.value === 'movieList') {
    return {
      title: '全部我的片单',
      items: movieLists.value.map((item, idx) => ({ item, idx })),
      type: 'movieList',
    }
  }
  return null
})

const selectedPlaylist = computed(() => {
  if (!selectedPlaylistId.value) return null
  return movieLists.value.find((list) => list.id === selectedPlaylistId.value) || null
})

const filteredListItems = computed(() => {
  if (!listModalData.value) return []
  const keyword = listSearch.value.trim().toLowerCase()
  if (!keyword) return listModalData.value.items
  return listModalData.value.items.filter(({ item }) => {
    if (listModalData.value.type === 'movieList') {
      const textLower = [item.name, ...(item.items || []).map((entry) => entry?.movie?.title)]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
      return textLower.includes(keyword)
    }
    const textLower = [item.title, item.genre, item.language, item.type, item.director, item.summary]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
    return textLower.includes(keyword)
  })
})

watch(listModal, (val) => {
  listSearch.value = ''
  if (!val) selectedPlaylistId.value = null
})

const loadProfile = async () => {
  const userId = route.params.id
  if (!userId) return
  error.value = ''
  loading.value = true
  try {
    const data = await getUserPublicProfile(userId)
    profile.value = data?.profile || null
    favoriteActors.value = (data?.preferences?.favoriteActors || []).map(mapActor)
    favoriteRoles.value = [
      ...(data?.preferences?.favoriteRoles || []).map(mapCharacter),
      ...(data?.preferences?.customRoles || []).map(mapCustomRole),
    ]
    likedMovies.value = [
      ...(data?.preferences?.favoriteMovies || []).map(mapMovie),
      ...(data?.preferences?.customMovies || []).map(mapCustomMovie),
    ]
    movieLists.value = (data?.movieLists || []).map((list) => ({
      id: list.id,
      name: list.name || '',
      items: list.items || [],
    }))
    favoriteLanguages.value = (data?.preferences?.favoriteLanguages || []).map((lang) => ({
      name: lang.name,
      image: lang.imageUrl ? proxyImage(lang.imageUrl) : createThumb(lang.name),
    }))
    cosplayRoles.value = (data?.preferences?.cosplayRoles || []).map((role) => ({
      name: role.name,
      from: role.source || '',
      image: role.imageUrl ? proxyImage(role.imageUrl) : createThumb(role.name),
    }))
  } catch (err) {
    error.value = err.message || '加载用户主页失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => route.params.id,
  () => {
    closeList()
    loadProfile()
  }
)

onMounted(() => {
  resetModalSize()
  loadProfile()
})

onBeforeUnmount(() => {
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
})
</script>

<template>
  <div class="two-column">
    <div class="panel">
      <header>
        <div class="row">
          <div class="avatar" :style="avatar ? { backgroundImage: `url(${avatar})`, color: '#fff', backgroundSize: 'cover' } : {}"></div>
          <div>
            <strong>{{ displayName }}</strong>
            <p class="muted">性别：{{ genderLabel }}</p>
            <p class="muted">城市：{{ profile?.city || '未填写' }}</p>
            <p class="muted">个性签名：{{ profile?.personalSignature || '暂无' }}</p>
          </div>
        </div>
      </header>
      <p v-if="profile?.selfIntroduction" class="muted">{{ profile.selfIntroduction }}</p>
      <p v-if="loading" class="muted">主页加载中...</p>
      <p v-if="error" class="alert error">{{ error }}</p>
    </div>

    <div class="panel">
      <header>
        <div>偏好摘要</div>
      </header>
      <p v-if="loading" class="muted">偏好加载中...</p>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的演员</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="actor in visibleActors" :key="actor.item.name" class="pill-card" role="button" tabindex="0" @click="openDetail('actor', actor.item)">
            <div class="thumb small" :style="{ backgroundImage: `url(${actor.item.image})` }"></div>
            <span>{{ actor.item.name }}</span>
          </div>
        </div>
        <p v-if="!favoriteActors.length" class="muted">暂无偏好</p>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的语种</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="lang in favoriteLanguages" :key="lang.name" class="pill-card">
            <span>{{ lang.name }}</span>
          </div>
        </div>
        <p v-if="!favoriteLanguages.length" class="muted">暂无偏好</p>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的角色</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="role in visibleRoles" :key="role.item.name" class="pill-card" role="button" tabindex="0" @click="openDetail('role', role.item)">
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
            </div>
          </div>
        </div>
        <p v-if="!favoriteRoles.length" class="muted">暂无偏好</p>
      </div>
      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>看过且喜欢的影视</h2>
          <p>共 {{ likedMovies.length }} 部</p>
        </div>
        <div class="section-actions">
          <button v-if="likedMovies.length > 5" class="ghost-btn tiny" type="button" @click="openList('movie')">
            查看所有
          </button>
        </div>
      </div>
      <ul class="list">
        <li v-for="movie in visibleMovies" :key="movie.item.title" class="list-item" role="button" tabindex="0" @click="openDetail('movie', movie.item)">
          <div class="row">
            <div class="thumb large" :style="{ backgroundImage: `url(${movie.item.image})` }"></div>
            <div>
              <strong>{{ movie.item.title }}</strong>
              <p class="muted">{{ movie.item.genre }} · {{ movie.item.language }} · {{ movie.item.type }}</p>
            </div>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
      <p v-if="!likedMovies.length" class="muted">暂无偏好</p>

      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>我的片单</h2>
          <p>默认显示前 3 个片单</p>
        </div>
        <div class="section-actions">
          <button class="ghost-btn tiny" type="button" @click="openList('movieList')">
            查看全部
          </button>
        </div>
      </div>
      <ul class="list">
        <li v-for="list in visibleMovieLists" :key="list.id" class="list-item" role="button" tabindex="0" @click="openPlaylistDetail(list.id)">
          <div style="flex:1;">
            <strong>{{ list.name }}</strong>
            <p class="muted">{{ (list.items || []).length }} 部影视</p>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
      <p v-if="!movieLists.length" class="muted">暂无片单</p>
    </div>
  </div>

  <div v-if="listModalData" class="detail-backdrop list-layer" @click.self="closeList">
    <div class="detail-modal list-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeList">
        <span aria-hidden="true">×</span>
      </button>
      <div class="list-modal-head">
        <template v-if="selectedPlaylist">
          <button class="ghost-btn tiny" type="button" @click="selectedPlaylistId = null">← 返回片单列表</button>
        </template>
        <template v-else>
          <h3>{{ listModalData.title }}</h3>
          <p class="muted">共 {{ listModalData.items.length }} 部</p>
        </template>
      </div>
      <div v-if="!selectedPlaylist" class="list-search">
        <input
          v-model="listSearch"
          type="search"
          placeholder="搜索影视名称、题材、语种..."
          aria-label="搜索列表"
        />
      </div>
      <div class="list-modal-body">
        <ul v-if="listModalData.type === 'movie'" class="list">
          <li
            v-for="entry in filteredListItems"
            :key="entry.item.title"
            class="list-item"
            role="button"
            tabindex="0"
            @click="openDetail('movie', entry.item)"
          >
            <div class="row">
              <div class="thumb large" :style="{ backgroundImage: `url(${entry.item.image})` }"></div>
              <div>
                <strong>{{ entry.item.title }}</strong>
                <p class="muted">{{ entry.item.genre }} · {{ entry.item.language }} · {{ entry.item.type }}</p>
              </div>
            </div>
            <span class="status-dot success"></span>
          </li>
        </ul>
        <!-- 我的片单 → 片单列表 -->
        <ul v-else-if="!selectedPlaylistId" class="list">
          <li
            v-for="entry in filteredListItems"
            :key="entry.item.id"
            class="list-item"
            role="button"
            tabindex="0"
            @click="selectedPlaylistId = entry.item.id"
          >
            <div>
              <strong>{{ entry.item.name }}</strong>
              <p class="muted">{{ (entry.item.items || []).length }} 部影视</p>
              <p class="muted">
                {{
                  (entry.item.items || [])
                    .map((row) => row?.movie?.title)
                    .filter(Boolean)
                    .slice(0, 3)
                    .join('、') || '暂无影视'
                }}
              </p>
            </div>
            <span class="status-dot success"></span>
          </li>
        </ul>

        <!-- 我的片单 → 选中片单的影视列表 -->
        <template v-else-if="selectedPlaylist">
          <div class="list-modal-head">
            <h3>{{ selectedPlaylist.name }}</h3>
            <p class="muted">共 {{ (selectedPlaylist.items || []).length }} 部</p>
          </div>
          <ul class="list">
            <li
              v-for="(entry, idx) in selectedPlaylist.items"
              :key="idx"
              class="list-item"
              role="button"
              tabindex="0"
              @click="openDetail('movie', mapMovie(entry.movie))"
            >
              <div class="row">
                <div class="thumb large" :style="{ backgroundImage: `url(${mapMovie(entry.movie).image})` }"></div>
                <div>
                  <strong>{{ entry.movie?.title || '未知影视' }}</strong>
                  <p class="muted">{{ entry.movie?.genre || '' }} · {{ entry.movie?.language || '' }} · {{ entry.movie?.mainType || '' }}</p>
                  <p v-if="entry.note" class="muted">📝 {{ entry.note }}</p>
                </div>
              </div>
              <span class="status-dot success"></span>
            </li>
          </ul>
          <p v-if="!(selectedPlaylist.items || []).length" class="muted">该片单暂无影视</p>
        </template>

        <p v-if="!filteredListItems.length && !selectedPlaylistId" class="muted">
          没有匹配的片单
        </p>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>

  <div v-if="detailModal" class="detail-backdrop detail-layer" @click.self="closeDetail">
    <div class="detail-modal pd-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeDetail">
        <span aria-hidden="true">×</span>
      </button>

      <!-- ── Movie ── -->
      <div v-if="detailModal.type === 'movie'" class="md-inner">
        <div v-if="detailMovieLoading" class="md-loading">加载中...</div>
        <template v-else-if="detailMovie">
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
                @click="removeFromFavorites"
              >
                {{ favoriteLoading ? '处理中...' : '取消喜欢' }}
              </button>
              <button
                v-else
                class="ghost-btn tiny"
                type="button"
                :disabled="favoriteLoading"
                @click="addToFavorites"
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
                <a :href="`/movie-detail/${detailMovie.id}`" target="_blank" class="md-fullpage-link" title="在独立页面查看">🔗</a>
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
              <p v-if="detailMovie.movieTags"><span class="info-label">AI推断</span>{{ detailMovie.movieTags }}</p>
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
        </template>
        <p v-else class="md-loading">暂无电影详情</p>
      </div>

      <!-- ── Actor ── -->
      <div v-else-if="detailModal.type === 'actor'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailActor?.image || detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailActor?.name || detailModal.item.name }}</h3>
          <div v-if="auth.isLoggedIn.value" class="pd-actions">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : '添加到喜欢的演员' }}
            </button>
            <p v-if="favoriteMessage" class="alert success" style="font-size:12px;">{{ favoriteMessage }}</p>
            <p v-if="favoriteError" class="alert error" style="font-size:12px;">{{ favoriteError }}</p>
          </div>
        </div>
        <div class="pd-right">
          <div v-if="detailActorLoading" class="md-loading">加载中...</div>
          <template v-else-if="detailActor">
            <p v-if="detailActor.enName" class="pd-en-name">{{ detailActor.enName }}</p>
            <div v-if="detailActor.nationality || detailActor.birthdate || detailActor.birthplace || detailActor.occupation" class="pd-info-list">
              <div v-if="detailActor.nationality" class="pd-info-row">
                <span class="pd-info-label">国籍</span>
                <span>{{ detailActor.nationality }}</span>
              </div>
              <div v-if="detailActor.birthdate" class="pd-info-row">
                <span class="pd-info-label">生日</span>
                <span>{{ detailActor.birthdate }}</span>
              </div>
              <div v-if="detailActor.birthplace" class="pd-info-row">
                <span class="pd-info-label">出生地</span>
                <span>{{ detailActor.birthplace }}</span>
              </div>
              <div v-if="detailActor.occupation" class="pd-info-row">
                <span class="pd-info-label">职业</span>
                <span>{{ detailActor.occupation }}</span>
              </div>
            </div>
            <div v-if="detailActor.highlights?.length" class="pd-section">
              <div class="pd-tags">
                <span v-for="tag in detailActor.highlights" :key="tag" class="pd-tag">{{ tag }}</span>
              </div>
            </div>
            <div class="pd-section pd-section-sep">
              <h4 class="pd-section-head">简介</h4>
              <p class="pd-body-text">{{ detailActor.bio }}</p>
            </div>
            <div v-if="detailActor.films?.length" class="pd-section">
              <h4 class="pd-section-head">代表作品</h4>
              <ul class="pd-film-list">
                <li v-for="film in detailActor.films" :key="film.title" class="pd-film-item">
                  <RouterLink v-if="film.movieId" :to="`/movie-detail/${film.movieId}`" class="pd-film-link">
                    <span class="pd-film-year">{{ film.year }}</span>
                    <span class="pd-film-title">{{ film.title }}</span>
                  </RouterLink>
                  <template v-else>
                    <span class="pd-film-year">{{ film.year }}</span>
                    <span class="pd-film-title">{{ film.title }}</span>
                  </template>
                  <span v-if="film.role" class="pd-film-role">{{ ['配音','导演','演员','编剧','自己','制片人','摄影','剪辑','音乐','作曲','监制','摄影指导','原著作者','联合执导','总导演','联合导演','演出','Co-director'].includes(film.role) ? film.role : `饰 ${film.role}` }}</span>
                </li>
              </ul>
            </div>
          </template>
          <p v-else class="md-loading">暂无演员详情</p>

          <!-- Feedback -->
          <div class="md-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="md-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：姓名有误、信息不正确…"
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
        </div>
      </div>

      <!-- ── Role / Cos ── -->
      <div v-else-if="detailModal.type === 'role' || detailModal.type === 'cos'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.name }}</h3>
          <div class="pd-identity">
            <div v-if="detailRoleMovies.length" class="pd-id-row">
              <span class="pd-id-label">来源</span>
              <span>
                <template v-for="(m, i) in detailRoleMovies" :key="m.id">
                  <RouterLink :to="`/movie/${m.id}`" class="pd-link">{{ m.title }}</RouterLink
                   >
                </template>
              </span>
            </div>
          </div>
          <div v-if="auth.isLoggedIn.value" class="pd-actions">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : '添加到喜欢的角色' }}
            </button>
            <p v-if="favoriteMessage" class="alert success" style="font-size:12px;">{{ favoriteMessage }}</p>
            <p v-if="favoriteError" class="alert error" style="font-size:12px;">{{ favoriteError }}</p>
          </div>
        </div>
        <div class="pd-right">
          <div v-if="detailModal.item.attributes" class="pd-section pd-section-sep">
            <h4 class="pd-section-head">角色属性</h4>
            <p class="pd-body-text">{{ detailModal.item.attributes }}</p>
          </div>
          <div class="pd-section pd-section-sep">
            <h4 class="pd-section-head">角色简介</h4>
            <p class="pd-body-text">{{ detailModal.item.summary || '暂无简介。' }}</p>
          </div>

          <!-- Character comments -->
          <div class="pd-comments">
            <h4 class="pd-section-head">角色评论 <span class="ad-count-badge">{{ charComments.length }}</span></h4>
            <span class="ad-sort-tabs">
              <button :class="['ad-sort-tab', { active: charSortMode === 'newest' }]" @click="setCharSort('newest')">最新</button>
              <button :class="['ad-sort-tab', { active: charSortMode === 'hottest' }]" @click="setCharSort('hottest')">最热</button>
            </span>
            <div v-if="auth.isLoggedIn.value" class="ad-comment-form">
              <input v-model.number="newCharComment.rating" type="number" min="1" max="5" placeholder="1-5" class="ad-input ad-input-sm" />
              <input v-model="newCharComment.text" placeholder="写下你的想法…" class="ad-input ad-input-flex" @keyup.enter="submitCharComment" />
              <button class="ad-submit-btn" type="button" @click="submitCharComment">发布</button>
            </div>
            <p v-else class="muted" style="margin-bottom:10px;"><RouterLink to="/login">登录</RouterLink> 后即可发表评论</p>
            <p v-if="charCommentsLoading" class="muted">加载中...</p>
            <ul v-else class="ad-comment-list">
              <li v-for="c in charComments" :key="c.id" class="ad-comment-item">
                <RouterLink v-if="c.userId" :to="`/users/${c.userId}`" class="ad-comment-user"><strong>{{ c.user }}</strong></RouterLink>
                <strong v-else>{{ c.user }}</strong>
                <span class="ad-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                <span class="ad-comment-text">{{ c.text }}</span>
                <button class="ad-like-btn" :class="{ liked: c.liked }" @click="toggleCharLike(c)" :title="c.liked ? '取消点赞' : '点赞'">
                  {{ c.liked ? '❤️' : '🤍' }} {{ c.likesCount || '' }}
                </button>
                <button v-if="currentUserId === c.userId" class="ad-delete-btn" @click="deleteCharComment(c)" title="删除评论">🗑</button>
                <span class="ad-time">{{ c.time }}</span>
              </li>
            </ul>
          </div>

          <!-- Feedback -->
          <div class="md-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="md-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误…"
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
        </div>
      </div>

      <!-- ── Fallback ── -->
      <div v-else class="pd-inner">
        <div class="pd-left">
          <div class="pd-poster" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.title || detailModal.item.name }}</h3>
          <div v-if="auth.isLoggedIn.value" class="pd-actions">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : '添加到喜欢' }}
            </button>
            <p v-if="favoriteMessage" class="alert success" style="font-size:12px;">{{ favoriteMessage }}</p>
            <p v-if="favoriteError" class="alert error" style="font-size:12px;">{{ favoriteError }}</p>
          </div>
        </div>
        <div class="pd-right">
          <p class="pd-body-text">{{ detailModal.item.summary || detailModal.item.description || '暂无介绍。' }}</p>

          <!-- Feedback -->
          <div class="md-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="md-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误…"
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
        </div>
      </div>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
/* ── Movie detail modal ── */
.pd-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.pd-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.pd-left {
  width: 200px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.pd-photo {
  width: 130px;
  height: 170px;
  border-radius: 12px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.pd-poster {
  width: 130px;
  height: 185px;
  border-radius: 10px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.pd-identity {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
}

.pd-id-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
  align-items: flex-start;
}

.pd-id-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

.pd-link {
  color: #2563eb;
  text-decoration: underline;
  text-underline-offset: 2px;
  font-size: 12px;
}

.pd-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.pd-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.pd-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.pd-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.pd-section {
  padding-bottom: 12px;
}

.pd-section-sep {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
}

.pd-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.pd-title {
  margin: 0 0 4px;
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
}

.pd-meta {
  margin: 0;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.55);
}

.pd-body-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.60);
  white-space: pre-wrap;
}

.pd-movie-meta-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
}

.pd-meta-tag {
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 12px;
  color: #334155;
}

/* ── Movie-detail layout (matching /movie/{id}) ── */
.md-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.md-left {
  width: 190px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.md-poster {
  width: 130px;
  height: 185px;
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
  font-size: 12px;
  color: #334155;
}

.md-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-title-block {
  /* spacer */
}

.md-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.md-title {
  margin: 0 0 2px;
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
}

.md-fullpage-link {
  flex-shrink: 0;
  font-size: 16px;
  text-decoration: none;
  opacity: 0.5;
  transition: opacity 0.15s;
  line-height: 1;
  padding: 2px;
}

.md-fullpage-link:hover {
  opacity: 1;
}

.md-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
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
  line-height: 1.6;
  color: rgba(15, 23, 42, 0.70) !important;
}

.md-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.md-original-title {
  margin: 0 0 6px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.5);
}

.md-section-head {
  margin: 0 0 8px;
  font-size: 14px;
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
  width: 68px;
  text-align: center;
}

.md-cast-thumb {
  width: 52px;
  height: 52px;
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
  max-width: 68px;
}

.md-cast-role {
  font-size: 10px;
  color: rgba(15, 23, 42, 0.50);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 68px;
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
.pd-right .md-feedback-section {
  border-top: none;
  padding-top: 6px;
}
.pd-comments {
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

/* ── PD actions ── */
.pd-actions {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
}
.pd-actions > .ghost-btn.tiny {
  width: 100%;
  text-align: center;
}

/* ── Actor detail ── */
.pd-en-name {
  font-size: 14px;
  color: rgba(15, 23, 42, 0.5);
  margin: 0 0 4px;
}
.pd-info-list {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}
.pd-info-row {
  display: flex;
  gap: 6px;
}
.pd-info-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
  min-width: 40px;
}
.pd-film-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.pd-film-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}
.pd-film-year {
  color: rgba(15, 23, 42, 0.40);
  font-size: 11px;
  flex-shrink: 0;
}
.pd-film-title {
  color: #1e293b;
  font-weight: 500;
}
.pd-film-link {
  display: flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
  color: inherit;
}
.pd-film-link:hover .pd-film-title {
  color: #2563eb;
  text-decoration: underline;
}
.pd-film-role {
  color: rgba(15, 23, 42, 0.45);
  font-size: 12px;
  white-space: nowrap;
}
</style>
