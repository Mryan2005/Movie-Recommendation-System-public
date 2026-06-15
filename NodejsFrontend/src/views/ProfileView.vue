<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, reactive } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/authStore'
import {
  getCurrentUser,
  updateUserSettings,
  listMovies,
  listActors,
  listAnimeCharacters,
  listMovieListItems,
  getUserPreferences,
  updateUserPreferences,
  deleteMovieListItem,
  getAnimeCharacterMovies,
  getMovie,
  getActor,
  createMovieComment,
  listMovieComments,
  deleteMovieComment,
  createCharacterComment,
  listCharacterComments,
  toggleCharacterCommentLike,
  deleteCharacterComment,
  submitFeedback,
  updateFavoriteMovies,
  updateFavoriteActors,
  updateFavoriteAnimeCharacters,
  addMovieListItem,
  toggleCommentLike,
} from '../services/authApi'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, parseTraits, proxyImage } from '../utils/profileMapping'

const auth = useAuthStore()
const router = useRouter()

const profile = reactive({
  id: null,
  username: '',
  nickname: '',
  email: '',
  sex: 0,
  age: 0,
  avatar: '',
  city: '',
  personalSignature: '',
  selfIntroduction: '',
  favoriteGenres: '',
  dislikedGenres: '',
})
const profileLoading = ref(false)
const profileError = ref('')
const profileSuccess = ref('')

const catalogMovies = ref([])
const catalogActors = ref([])
const catalogCharacters = ref([])
const catalogLoading = ref(false)
const catalogError = ref('')

const favoriteActors = ref([])
const favoriteRoles = ref([])
const favoriteLanguages = ref([])
const likedMovies = ref([])
const favorites = computed(() =>
  userMovieLists.value.map((list) => ({
    id: list.id,
    name: list.name,
    count: list.items.length,
    items: list.items,
  }))
)

const favoritesLoading = ref(false)
const favoritesError = ref('')
const favoritesSuccess = ref('')

const stats = computed(() => {
  const genreMap = new Map()
  const languageMap = new Map()
  const typeMap = new Map()
  likedMovies.value.forEach((movie) => {
    if (movie.genre) {
      movie.genre.split('/').forEach((g) => {
        const trimmed = g.trim()
        if (trimmed) {
          genreMap.set(trimmed, (genreMap.get(trimmed) || 0) + 1)
        }
      })
    }
    if (movie.language) {
      movie.language.split('/').forEach((lang) => {
        const trimmed = lang.trim()
        if (trimmed) {
          languageMap.set(trimmed, (languageMap.get(trimmed) || 0) + 1)
        }
      })
    }
    if (movie.type) {
      typeMap.set(movie.type, (typeMap.get(movie.type) || 0) + 1)
    }
  })
  return {
    genres: Array.from(genreMap.entries()).map(([label, count]) => ({ label, count })).sort((a, b) => b.count - a.count),
    languages: Array.from(languageMap.entries()).map(([label, count]) => ({ label, count })).sort((a, b) => b.count - a.count),
    types: Array.from(typeMap.entries()).map(([label, count]) => ({ label, count })).sort((a, b) => b.count - a.count),
  }
})
const roleStats = computed(() => {
  const traitMap = new Map()
  const sourceMap = new Map()
  favoriteRoles.value.forEach((role) => {
    if (role.from) {
      sourceMap.set(role.from, (sourceMap.get(role.from) || 0) + 1)
    }
    ;(role.traits || []).forEach((trait) => {
      traitMap.set(trait, (traitMap.get(trait) || 0) + 1)
    })
  })
  return {
    traits: Array.from(traitMap.entries()).map(([label, count]) => ({ label, count })).sort((a, b) => b.count - a.count),
    sources: Array.from(sourceMap.entries()).map(([label, count]) => ({ label, count })).sort((a, b) => b.count - a.count),
  }
})
const statsModal = ref(null)
const listModal = ref(null)
const listSearch = ref('')
const expandedStats = ref({})

const newActorId = ref(null)
const newRoleId = ref(null)
const roleSearchKeyword = ref('')
const roleSearchResults = ref([])
const roleSearchLoading = ref(false)
const selectedRoles = ref([])
let roleSearchTimer = null
const newMovieId = ref(null)
const movieSearchKeyword = ref('')
const movieSearchResults = ref([])
const movieSearchLoading = ref(false)
const selectedMovies = ref([])
let movieSearchTimer = null
const newLanguageName = ref('')
const newLanguageImage = ref('')
const newCustomRole = ref({ name: '', from: '', traits: '', summary: '', image: '' })
const newCustomMovie = ref({
  title: '',
  genre: '',
  language: '',
  type: '',
  director: '',
  year: '',
  summary: '',
  image: '',
})

const addModal = ref(null)
const DEFAULT_MODAL_SIZE = { width: 911, height: 568 }
const modalSize = ref({ ...DEFAULT_MODAL_SIZE })
const resizeState = ref({
  active: false,
  startX: 0,
  startY: 0,
  startW: DEFAULT_MODAL_SIZE.width,
  startH: DEFAULT_MODAL_SIZE.height,
})
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }
const showProfileEditor = ref(false)

const GENRE_OPTIONS = [
  '动作', '冒险', '奇幻', '科幻', '悬疑', '推理', '恐怖', '惊悚',
  '战争', '历史', '犯罪', '校园', '青春', '职场', '日常', '音乐',
  '体育', '浪漫', '喜剧', '治愈', '爱情', '剧情', '纪录片', '动漫',
  '二次元', '家庭', '武侠', '古装', '都市',
]

const profileGenres = ref(new Set())
const dislikedProfileGenres = ref(new Set())

const parseGenres = (str) => {
  if (!str) return new Set()
  return new Set(str.split(/[,，、]/).map((s) => s.trim()).filter(Boolean))
}

const syncGenresFromProfile = () => {
  profileGenres.value = parseGenres(profile.favoriteGenres)
  dislikedProfileGenres.value = parseGenres(profile.dislikedGenres)
}

const syncGenresToProfile = () => {
  profile.favoriteGenres = [...profileGenres.value].join('、')
  profile.dislikedGenres = [...dislikedProfileGenres.value].join('、')
}

const toggleProfileGenre = (genre) => {
  const next = new Set(profileGenres.value)
  if (next.has(genre)) {
    next.delete(genre)
  } else {
    next.add(genre)
  }
  // 不能同时喜欢和不喜欢
  if (dislikedProfileGenres.value.has(genre)) {
    const d = new Set(dislikedProfileGenres.value)
    d.delete(genre)
    dislikedProfileGenres.value = d
  }
  profileGenres.value = next
  syncGenresToProfile()
}

const toggleDislikedProfileGenre = (genre) => {
  const next = new Set(dislikedProfileGenres.value)
  if (next.has(genre)) {
    next.delete(genre)
  } else {
    next.add(genre)
  }
  // 不能同时喜欢和不喜欢
  if (profileGenres.value.has(genre)) {
    const s = new Set(profileGenres.value)
    s.delete(genre)
    profileGenres.value = s
  }
  dislikedProfileGenres.value = next
  syncGenresToProfile()
}

const showActorEditor = ref(false)
const showLanguageEditor = ref(false)
const showRoleEditor = ref(false)
const showMovieEditor = ref(false)
const batchRemoveSet = ref(new Set())
const detailModal = ref(null)
const detailRoleMovies = ref([])
const detailMovie = ref(null)
const detailActor = ref(null)
const detailActorLoading = ref(false)
const detailMovieLoading = ref(false)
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
  if (!auth.state.token) return
  if (!confirm('确定删除该评论吗？')) return
  try {
    await deleteMovieComment(auth.state.token, comment.id)
    comments.value = comments.value.filter((c) => c.id !== comment.id)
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
const detailUserMovieLists = ref([])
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
    detailUserMovieLists.value = response || []
  } catch { /* silently fail */ }
}

const togglePlaylistPicker = () => {
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  showPlaylistPicker.value = !showPlaylistPicker.value
  if (showPlaylistPicker.value && !detailUserMovieLists.value.length) {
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

const expandedPlaylistId = ref(null)
const listPlaylistLoading = ref(false)
const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))
const userMovieLists = ref([])
const visibleUserMovieLists = computed(() => favorites.value.slice(0, 3))

const profileDisplayName = computed(() => profile.nickname || profile.username || '用户')
const profileAvatar = computed(() => proxyImage(profile.avatar) || createThumb(profileDisplayName.value?.[0] || 'U'))
const genderLabel = computed(() => {
  if (profile.sex === 1) return '男'
  if (profile.sex === 2) return '女'
  return '保密'
})

const barWidth = (list, count) => {
  const max = Math.max(...(list?.map((i) => i.count) || [1]), 1)
  return `${Math.max((count / max) * 100, 8)}%`
}

const applyProfile = (data) => {
  if (!data) return
  profile.id = data.id ?? null
  profile.username = data.username ?? ''
  profile.nickname = data.nickname ?? ''
  profile.email = data.email ?? ''
  profile.sex = data.sex ?? 0
  profile.age = data.age ?? 0
  profile.avatar = data.avatar ?? ''
  profile.city = data.city ?? ''
  profile.personalSignature = data.personalSignature ?? ''
  profile.selfIntroduction = data.selfIntroduction ?? ''
  profile.favoriteGenres = data.favoriteGenres ?? ''
  profile.dislikedGenres = data.dislikedGenres ?? ''
  syncGenresFromProfile()
}

const findById = (list, id) => list.find((item) => item.id === id)

const addActor = () => {
  const selected = findById(catalogActors.value, newActorId.value)
  if (!selected) return false
  if (favoriteActors.value.some((item) => item.id === selected.id)) return false
  favoriteActors.value.push(mapActor(selected))
  newActorId.value = null
  return true
}

const removeActor = (index) => favoriteActors.value.splice(index, 1)

const addLanguage = () => {
  const name = newLanguageName.value.trim()
  if (!name) return false
  const image = newLanguageImage.value.trim() || createThumb(name)
  favoriteLanguages.value.push({ name, image })
  newLanguageName.value = ''
  newLanguageImage.value = ''
  return true
}

const removeLanguage = (index) => favoriteLanguages.value.splice(index, 1)

const onRoleSearchInput = () => {
  clearTimeout(roleSearchTimer)
  const keyword = roleSearchKeyword.value.trim()
  if (!keyword) {
    roleSearchResults.value = []
    return
  }
  roleSearchLoading.value = true
  roleSearchTimer = setTimeout(async () => {
    try {
      const resp = await listAnimeCharacters(1, 50, keyword)
      roleSearchResults.value = resp?.items || []
    } catch {
      roleSearchResults.value = []
    } finally {
      roleSearchLoading.value = false
    }
  }, 300)
}

const selectRole = (role) => {
  const idx = selectedRoles.value.findIndex((r) => r.id === role.id)
  if (idx >= 0) {
    selectedRoles.value.splice(idx, 1)
  } else {
    selectedRoles.value.push(role)
  }
}

const isRoleSelected = (role) => selectedRoles.value.some((r) => r.id === role.id)

const selectedRolesLabel = computed(() =>
  selectedRoles.value.map((r) => r.name).join('、') || '未选择角色'
)

const addRole = () => {
  if (!selectedRoles.value.length) return false
  let added = 0
  selectedRoles.value.forEach((role) => {
    if (!favoriteRoles.value.some((item) => item.id === role.id)) {
      favoriteRoles.value.push({ ...mapCharacter(role), sourceType: 'catalog' })
      added++
    }
  })
  selectedRoles.value = []
  roleSearchKeyword.value = ''
  roleSearchResults.value = []
  return added > 0
}

const removeRole = (index) => favoriteRoles.value.splice(index, 1)

const addCustomRole = () => {
  const name = newCustomRole.value.name.trim()
  const from = newCustomRole.value.from.trim()
  if (!name || !from) return false
  const traits = parseTraits(newCustomRole.value.traits)
  const image = newCustomRole.value.image.trim() || createThumb(name)
  favoriteRoles.value.push({
    ...mapCustomRole({
      id: null,
      name,
      source: from,
      traits,
      summary: newCustomRole.value.summary.trim(),
      imageUrl: image,
    }),
    sourceType: 'custom',
  })
  newCustomRole.value = { name: '', from: '', traits: '', summary: '', image: '' }
  return true
}

const isMovieSelected = (movie) => selectedMovies.value.some((m) => m.id === movie.id)

const selectedMoviesLabel = computed(() => {
  const count = selectedMovies.value.length
  if (!count) return ''
  if (count === 1) return `已选：${selectedMovies.value[0].title}`
  return `已选 ${count} 部：${selectedMovies.value.map((m) => m.title).join('、')}`
})

const onMovieSearchInput = () => {
  clearTimeout(movieSearchTimer)
  const keyword = movieSearchKeyword.value.trim()
  if (!keyword) {
    movieSearchResults.value = []
    return
  }
  movieSearchLoading.value = true
  movieSearchTimer = setTimeout(async () => {
    try {
      const resp = await listMovies(1, 20, keyword)
      movieSearchResults.value = resp?.items || []
    } catch {
      movieSearchResults.value = []
    } finally {
      movieSearchLoading.value = false
    }
  }, 300)
}

const selectMovie = (movie) => {
  const idx = selectedMovies.value.findIndex((m) => m.id === movie.id)
  if (idx >= 0) {
    selectedMovies.value.splice(idx, 1)
  } else {
    selectedMovies.value.push(movie)
  }
}

const addMovie = () => {
  if (!selectedMovies.value.length) return false
  let added = 0
  selectedMovies.value.forEach((movie) => {
    if (!likedMovies.value.some((item) => item.id === movie.id)) {
      likedMovies.value.push({ ...mapMovie(movie), sourceType: 'catalog' })
      added++
    }
  })
  selectedMovies.value = []
  movieSearchKeyword.value = ''
  movieSearchResults.value = []
  return added > 0
}

const removeMovie = (index) => likedMovies.value.splice(index, 1)

const toggleBatchMovie = (index) => {
  const s = new Set(batchRemoveSet.value)
  if (s.has(index)) {
    s.delete(index)
  } else {
    s.add(index)
  }
  batchRemoveSet.value = s
}

const batchRemoveMovies = () => {
  if (!batchRemoveSet.value.size) return
  const sorted = [...batchRemoveSet.value].sort((a, b) => b - a)
  sorted.forEach((idx) => likedMovies.value.splice(idx, 1))
  batchRemoveSet.value = new Set()
}

const addCustomMovie = () => {
  const title = newCustomMovie.value.title.trim()
  if (!title) return false
  const image = newCustomMovie.value.image.trim() || createThumb(title)
  likedMovies.value.push({
    ...mapCustomMovie({
      id: null,
      title,
      genre: newCustomMovie.value.genre.trim(),
      language: newCustomMovie.value.language.trim(),
      type: newCustomMovie.value.type.trim(),
      director: newCustomMovie.value.director.trim(),
      year: newCustomMovie.value.year.trim(),
      summary: newCustomMovie.value.summary.trim(),
      imageUrl: image,
    }),
    sourceType: 'custom',
  })
  newCustomMovie.value = {
    title: '',
    genre: '',
    language: '',
    type: '',
    director: '',
    year: '',
    summary: '',
    image: '',
  }
  return true
}

const loadProfile = async () => {
  if (!auth.state.token) return
  profileError.value = ''
  profileLoading.value = true
  try {
    const data = await getCurrentUser(auth.state.token, auth.state.tokenType)
    applyProfile(data)
    auth.updateUser(data)
  } catch (error) {
    profileError.value = error.message || '加载资料失败'
  } finally {
    profileLoading.value = false
  }
}

const submitProfile = async () => {
  if (!auth.state.token) return
  profileError.value = ''
  profileSuccess.value = ''
  profileLoading.value = true
  try {
    const payload = {
      nickname: profile.nickname,
      sex: profile.sex,
      age: profile.age,
      avatar: profile.avatar,
      city: profile.city,
      personalSignature: profile.personalSignature,
      selfIntroduction: profile.selfIntroduction,
      favoriteGenres: profile.favoriteGenres,
      dislikedGenres: profile.dislikedGenres,
    }
    const data = await updateUserSettings(auth.state.token, payload, auth.state.tokenType)
    applyProfile(data)
    auth.updateUser(data)
    profileSuccess.value = '资料已更新'
    showProfileEditor.value = false
  } catch (error) {
    profileError.value = error.message || '更新资料失败'
  } finally {
    profileLoading.value = false
  }
}

const loadCatalogs = async () => {
  catalogError.value = ''
  catalogLoading.value = true
  try {
    const [moviesResponse, actorsResponse, charactersResponse] = await Promise.all([
      listMovies(1, 100),
      listActors(1, 100),
      listAnimeCharacters(1, 100),
    ])
    catalogMovies.value = moviesResponse?.items || []
    catalogActors.value = actorsResponse?.items || []
    catalogCharacters.value = charactersResponse?.items || []
  } catch (error) {
    catalogError.value = error.message || '加载清单失败'
  } finally {
    catalogLoading.value = false
  }
}

const loadPreferences = async () => {
  if (!auth.state.token) return
  favoritesError.value = ''
  favoritesLoading.value = true
  try {
    const data = await getUserPreferences(auth.state.token, auth.state.tokenType)
    favoriteActors.value = (data?.favoriteActors || []).map(mapActor)
    favoriteRoles.value = [
      ...(data?.favoriteRoles || []).map((item) => ({ ...mapCharacter(item), sourceType: 'catalog' })),
      ...(data?.customRoles || []).map((item) => ({ ...mapCustomRole(item), sourceType: 'custom' })),
    ]
    likedMovies.value = [
      ...(data?.favoriteMovies || []).map((item) => ({ ...mapMovie(item), sourceType: 'catalog' })),
      ...(data?.customMovies || []).map((item) => ({ ...mapCustomMovie(item), sourceType: 'custom' })),
    ]
    favoriteLanguages.value = (data?.favoriteLanguages || []).map((lang) => ({
      id: lang.id,
      name: lang.name,
      image: lang.imageUrl ? proxyImage(lang.imageUrl) : createThumb(lang.name),
    }))
  } catch (error) {
    favoritesError.value = error.message || '加载偏好摘要失败'
  } finally {
    favoritesLoading.value = false
  }
}

const loadMovieLists = async () => {
  if (!auth.state.token) return
  try {
    const data = await listMovieListItems(auth.state.token, auth.state.tokenType)
    userMovieLists.value = (data || []).map((list) => ({
      id: list.id,
      name: list.name || '',
      items: list.items || [],
    }))
  } catch {
    userMovieLists.value = []
  }
}

const expandedPlaylist = computed(() => {
  if (!expandedPlaylistId.value) return null
  return userMovieLists.value.find((l) => l.id === expandedPlaylistId.value) || null
})

const togglePlaylistExpand = (listId) => {
  expandedPlaylistId.value = expandedPlaylistId.value === listId ? null : listId
}

const removePlaylistItem = async (itemId) => {
  if (!auth.state.token) return
  listPlaylistLoading.value = true
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    // 从本地数据中移除
    for (const list of userMovieLists.value) {
      const idx = list.items.findIndex((item) => item.id === itemId)
      if (idx >= 0) {
        list.items.splice(idx, 1)
        break
      }
    }
  } catch {
    // silently fail
  } finally {
    listPlaylistLoading.value = false
  }
}

const buildPreferencePayload = () => ({
  favoriteActorIds: favoriteActors.value.map((item) => item.id),
  favoriteRoleIds: favoriteRoles.value.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteMovieIds: likedMovies.value.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteLanguages: favoriteLanguages.value.map((item) => ({ name: item.name, imageUrl: item.image })),
  customRoles: favoriteRoles.value
    .filter((item) => item.sourceType === 'custom')
    .map((item) => ({
      name: item.name,
      source: item.from,
      summary: item.summary,
      traits: item.traits || [],
      imageUrl: item.image,
    })),
  customMovies: likedMovies.value
    .filter((item) => item.sourceType === 'custom')
    .map((item) => ({
      title: item.title,
      genre: item.genre,
      language: item.language,
      type: item.type,
      director: item.director,
      summary: item.summary,
      year: item.year,
      imageUrl: item.image,
    })),
})

const savePreferences = async (successMessage, fallbackMessage) => {
  if (!auth.state.token) return
  favoritesError.value = ''
  favoritesSuccess.value = ''
  favoritesLoading.value = true
  try {
    await updateUserPreferences(auth.state.token, buildPreferencePayload(), auth.state.tokenType)
    favoritesSuccess.value = successMessage
  } catch (error) {
    favoritesError.value = error.message || fallbackMessage
  } finally {
    favoritesLoading.value = false
  }
}


const closePopovers = () => {
  statsModal.value = null
}

const openStats = (type) => {
  closePopovers()
  statsModal.value = type
}

const closeStats = () => {
  statsModal.value = null
}

const statsModalData = computed(() => {
  if (statsModal.value === 'movie') {
    return { title: '影视数据统计', data: stats.value, type: 'movie' }
  }
  if (statsModal.value === 'role') {
    return { title: '角色数据统计', data: roleStats.value, type: 'role' }
  }
  return null
})

const statsSections = computed(() => {
  if (!statsModalData.value) return []
  if (statsModalData.value.type === 'movie') {
    return [
      { key: 'genres', label: '题材', items: statsModalData.value.data.genres, empty: '暂无数据' },
      { key: 'languages', label: '语种', items: statsModalData.value.data.languages, empty: '暂无数据' },
      { key: 'types', label: '类型', items: statsModalData.value.data.types, empty: '暂无数据' },
    ]
  }
  return [
    { key: 'traits', label: '角色特征', items: statsModalData.value.data.traits, empty: '暂无特征统计' },
    { key: 'sources', label: '出处', items: statsModalData.value.data.sources, empty: '暂无出处统计' },
  ]
})

const defaultExpanded = (type) => {
  if (type === 'movie') return { genres: true, languages: true, types: true }
  if (type === 'role') return { traits: true, sources: true }
  return {}
}

const toggleStatsSection = (key) => {
  expandedStats.value = { ...expandedStats.value, [key]: !expandedStats.value?.[key] }
}

const isSectionExpanded = (key) => expandedStats.value?.[key] !== false

const openDetail = (type, item) => {
  if (!item) return
  closePopovers()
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
  if (type === 'role' && item.id) {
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

const clampModalSize = (width, height) => {
  const maxWidth = typeof window !== 'undefined' ? Math.min(MAX_SIZE.width, window.innerWidth - 32) : MAX_SIZE.width
  const maxHeight = typeof window !== 'undefined' ? Math.min(MAX_SIZE.height, window.innerHeight - 32) : MAX_SIZE.height
  return {
    width: Math.min(Math.max(width, MIN_SIZE.width), Math.max(maxWidth, MIN_SIZE.width)),
    height: Math.min(Math.max(height, MIN_SIZE.height), Math.max(maxHeight, MIN_SIZE.height)),
  }
}

const resetModalSize = () => {
  modalSize.value = clampModalSize(DEFAULT_MODAL_SIZE.width, DEFAULT_MODAL_SIZE.height)
}

const handleResizeMove = (event) => {
  if (!resizeState.value.active) return
  const deltaX = event.clientX - resizeState.value.startX
  const deltaY = event.clientY - resizeState.value.startY
  modalSize.value = clampModalSize(resizeState.value.startW + deltaX, resizeState.value.startH + deltaY)
}

const stopResizeListeners = () => {
  if (typeof window === 'undefined') return
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
}

const stopResize = () => {
  resizeState.value.active = false
  stopResizeListeners()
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
  if (typeof window !== 'undefined') {
    window.addEventListener('mousemove', handleResizeMove)
    window.addEventListener('mouseup', stopResize)
  }
}

const detailModalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

const resetAddForm = (type) => {
  if (type === 'actor') {
    newActorId.value = null
  } else if (type === 'language') {
    newLanguageName.value = ''
    newLanguageImage.value = ''
  } else if (type === 'role') {
    newRoleId.value = null
    selectedRoles.value = []
    roleSearchKeyword.value = ''
    roleSearchResults.value = []
    roleSearchLoading.value = false
    clearTimeout(roleSearchTimer)
  } else if (type === 'customRole') {
    newCustomRole.value = { name: '', from: '', traits: '', summary: '', image: '' }
  } else if (type === 'movie') {
    selectedMovies.value = []
    movieSearchKeyword.value = ''
    movieSearchResults.value = []
    movieSearchLoading.value = false
    clearTimeout(movieSearchTimer)
  } else if (type === 'customMovie') {
    newCustomMovie.value = {
      title: '',
      genre: '',
      language: '',
      type: '',
      director: '',
      year: '',
      summary: '',
      image: '',
    }
  }
}

const openAdd = (type) => {
  closePopovers()
  resetAddForm(type)
  resetModalSize()
  addModal.value = type
}

const closeAdd = () => {
  addModal.value = null
}

const addModalTitle = computed(() => {
  if (!addModal.value) return ''
  const map = {
    actor: '添加演员',
    language: '添加语种',
    role: '添加角色',
    customRole: '添加自定义角色',
    movie: '添加影视',
    customMovie: '添加自定义影视',
  }
  return map[addModal.value] || ''
})

const handleAddConfirm = () => {
  const type = addModal.value
  if (!type) return
  const map = {
    actor: addActor,
    language: addLanguage,
    role: addRole,
    customRole: addCustomRole,
    movie: addMovie,
    customMovie: addCustomMovie,
  }
  const fn = map[type]
  const success = fn?.()
  if (success) closeAdd()
}

const openList = (type) => {
  closePopovers()
  resetModalSize()
  listModal.value = type
}

const selectedPlaylistId = ref(null)

const closeList = () => {
  listModal.value = null
  selectedPlaylistId.value = null
}

const listModalData = computed(() => {
  if (!listModal.value) return null
  const map = {
    actor: { title: '全部喜欢的演员', items: favoriteActors.value, type: 'actor' },
    role: { title: '全部喜欢的角色', items: favoriteRoles.value, type: 'role' },
    movie: { title: '全部看过且喜欢的影视', items: likedMovies.value, type: 'movie' },
    movieList: { title: '全部我的片单', items: favorites.value, type: 'movieList' },
  }
  const result = map[listModal.value]
  if (!result) return null
  return {
    ...result,
    items: result.items.map((item, idx) => ({ item, idx })),
  }
})

const selectedPlaylist = computed(() => {
  if (!selectedPlaylistId.value) return null
  return userMovieLists.value.find((list) => list.id === selectedPlaylistId.value) || null
})

const filteredListItems = computed(() => {
  if (!listModalData.value) return []
  const keyword = listSearch.value.trim().toLowerCase()
  if (!keyword) return listModalData.value.items
  return listModalData.value.items.filter(({ item }) => {
    if (listModalData.value.type === 'actor') {
      const textLower = [item.name, ...(item.highlights || []), item.bio].filter(Boolean).join(' ').toLowerCase()
      return textLower.includes(keyword)
    }
    if (listModalData.value.type === 'role' || listModalData.value.type === 'cos') {
      const textLower = [item.name, item.from, ...(item.traits || []), item.summary].filter(Boolean).join(' ').toLowerCase()
      return textLower.includes(keyword)
    }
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

watch(
  () => auth.state.user,
  (val) => {
    if (val) applyProfile(val)
  },
  { immediate: true }
)

watch(listModal, () => {
  if (!listModal.value) {
    listSearch.value = ''
    batchRemoveSet.value = new Set()
    selectedPlaylistId.value = null
    return
  }
  listSearch.value = ''
  batchRemoveSet.value = new Set()
  selectedPlaylistId.value = null
})

watch(
  () => statsModal.value,
  (val) => {
    if (!val) {
      expandedStats.value = {}
      return
    }
    expandedStats.value = defaultExpanded(val)
  }
)

onMounted(() => {
  resetModalSize()
  loadProfile()
  loadCatalogs()
  loadPreferences()
  loadMovieLists()
})

onBeforeUnmount(() => {
  stopResizeListeners()
  clearTimeout(movieSearchTimer)
})
</script>


<template>
  <div class="two-column">
    <div class="panel">
      <header>
        <div class="row">
          <div
            class="avatar"
            :style="profileAvatar ? { backgroundImage: `url(${profileAvatar})`, color: '#fff', backgroundSize: 'cover' } : {}"
          >
          </div>
          <div>
            <strong>{{ profileDisplayName }}</strong>
            <p class="muted">{{ profile.email || '—' }}</p>
            <RouterLink v-if="profile.id" class="link" :to="`/users/${profile.id}`">查看公开主页</RouterLink>
          </div>
        </div>
        <button class="ghost-btn" type="button" @click="showProfileEditor = !showProfileEditor">
          {{ showProfileEditor ? '取消编辑' : '修改资料' }}
        </button>
      </header>
      <template v-if="showProfileEditor">
        <div class="form-grid">
          <div class="field">
            <label>昵称</label>
            <input v-model="profile.nickname" />
          </div>
          <div class="field">
            <label>城市</label>
            <input v-model="profile.city" />
          </div>
          <div class="field">
            <label>性别</label>
            <select v-model.number="profile.sex">
              <option :value="0">保密</option>
              <option :value="1">男</option>
              <option :value="2">女</option>
            </select>
          </div>
          <div class="field">
            <label>年龄</label>
            <input v-model.number="profile.age" type="number" min="0" max="150" />
          </div>
          <div class="field">
            <label>头像链接</label>
            <input v-model="profile.avatar" />
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>个性签名</label>
            <input v-model="profile.personalSignature" />
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>自我介绍</label>
            <textarea v-model="profile.selfIntroduction"></textarea>
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>喜欢的电影题材（可多选）</label>
            <div class="genre-chips">
              <button
                v-for="genre in GENRE_OPTIONS"
                :key="genre"
                type="button"
                class="genre-chip"
                :class="{ active: profileGenres.has(genre) }"
                @click="toggleProfileGenre(genre)"
              >
                {{ genre }}
              </button>
            </div>
            <p class="muted">已选：{{ [...profileGenres].join('、') || '未选择' }}</p>
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>不喜欢的电影题材（可多选）</label>
            <div class="genre-chips">
              <button
                v-for="genre in GENRE_OPTIONS"
                :key="genre"
                type="button"
                class="genre-chip dislike-chip"
                :class="{ active: dislikedProfileGenres.has(genre), liked: profileGenres.has(genre) }"
                @click="toggleDislikedProfileGenre(genre)"
              >
                {{ genre }}
              </button>
            </div>
            <p class="muted">已选：{{ [...dislikedProfileGenres].join('、') || '未选择' }}</p>
          </div>
        </div>
        <div class="form-actions">
          <button class="primary-btn" type="button" :disabled="profileLoading" @click="submitProfile">
            {{ profileLoading ? '保存中...' : '保存资料' }}
          </button>
        </div>
        <p v-if="profileError" class="alert error">{{ profileError }}</p>
        <p v-if="profileSuccess" class="alert success">{{ profileSuccess }}</p>
      </template>
      <div v-else class="profile-display">
        <div class="display-row"><span class="display-label">用户名</span><span>{{ profile.username || '—' }}</span></div>
        <div class="display-row"><span class="display-label">性别</span><span>{{ genderLabel }}</span></div>
        <div class="display-row"><span class="display-label">年龄</span><span>{{ profile.age || '—' }}</span></div>
        <div class="display-row"><span class="display-label">城市</span><span>{{ profile.city || '—' }}</span></div>
        <div class="display-row"><span class="display-label">个性签名</span><span>{{ profile.personalSignature || '—' }}</span></div>
        <div class="display-row"><span class="display-label">头像</span><span class="display-ellipsis">{{ profile.avatar || '—' }}</span></div>
        <div class="display-row"><span class="display-label">自我介绍</span><span>{{ profile.selfIntroduction || '—' }}</span></div>
        <div class="display-row"><span class="display-label">喜欢的电影题材</span><span>{{ profile.favoriteGenres || '—' }}</span></div>
        <div class="display-row"><span class="display-label">不喜欢的电影题材</span><span>{{ profile.dislikedGenres || '—' }}</span></div>
      </div>
    </div>

    <div class="panel">
      <header>
        <div>偏好摘要</div>
      </header>
      <p v-if="catalogLoading" class="muted">偏好清单加载中...</p>
      <p v-if="catalogError" class="alert error">{{ catalogError }}</p>
      <p v-if="favoritesError" class="alert error">{{ favoritesError }}</p>
      <p v-if="favoritesSuccess" class="alert success">{{ favoritesSuccess }}</p>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的演员</h4>
          <div class="section-actions">
            <button v-if="favoriteActors.length > 10" class="ghost-btn tiny" type="button" @click="openList('actor')">显示全部</button>
            <button v-if="showActorEditor" class="ghost-btn tiny" type="button" @click="openAdd('actor')">添加</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的演员', '更新演员收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showActorEditor = !showActorEditor">
              {{ showActorEditor ? '取消编辑' : '编辑' }}
            </button>
          </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="actor in visibleActors"
            :key="actor.item.name"
            class="pill-card"
            :title="`演员：${actor.item.name}`"
            role="button"
            tabindex="0"
            @click="openDetail('actor', actor.item)"
          >
            <div class="thumb small" :style="{ backgroundImage: `url(${actor.item.image})` }"></div>
            <span>{{ actor.item.name }}</span>
            <button v-if="showActorEditor" class="ghost-btn tiny" type="button" @click.stop="removeActor(actor.idx)">移除</button>
          </div>
        </div>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的语种</h4>
          <div class="section-actions">
            <button v-if="showLanguageEditor" class="ghost-btn tiny" type="button" @click="openAdd('language')">添加</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的语种', '更新语种收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showLanguageEditor = !showLanguageEditor">
              {{ showLanguageEditor ? '取消编辑' : '编辑' }}
            </button>
          </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="(lang, index) in favoriteLanguages"
            :key="lang.name"
            class="pill-card"
            :title="`语种：${lang.name}`"
          >
            <span>{{ lang.name }}</span>
            <button v-if="showLanguageEditor" class="ghost-btn tiny" type="button" @click.stop="removeLanguage(index)">移除</button>
          </div>
        </div>
      </div>
      <div class="mini-card">
        <div class="section-head stats-anchor">
          <h4>喜欢的角色</h4>
          <div class="section-actions">
            <button v-if="favoriteRoles.length > 10" class="ghost-btn tiny" type="button" @click="openList('role')">
              显示全部
            </button>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click="openAdd('role')">添加</button>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click="openAdd('customRole')">自定义</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的角色', '更新角色收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showRoleEditor = !showRoleEditor">
              {{ showRoleEditor ? '取消编辑' : '编辑' }}
            </button>
          <button class="ghost-btn tiny" type="button" @click="openStats('role')">
            查看统计
          </button>
        </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="role in visibleRoles"
            :key="role.item.name"
            class="pill-card"
            :title="`角色：${role.item.name} · 来自：${role.item.from}`"
            role="button"
            tabindex="0"
            @click="openDetail('role', role.item)"
          >
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
            </div>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click.stop="removeRole(role.idx)">移除</button>
          </div>
        </div>
      </div>
      <div class="section-title stats-anchor" style="margin-top: 16px">
        <div>
          <h2>看过且喜欢的影视</h2>
          <p>影视列表 & 数据统计</p>
        </div>
        <div class="section-actions">
          <button v-if="likedMovies.length > 5" class="ghost-btn tiny" type="button" @click="openList('movie')">
            显示全部
          </button>
          <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click="openAdd('movie')">添加</button>
          <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click="openAdd('customMovie')">自定义</button>
          <button
            class="ghost-btn tiny"
            type="button"
            :disabled="favoritesLoading"
            @click="savePreferences('已更新喜欢的影视', '更新影视收藏失败')"
          >
            保存
          </button>
          <button class="ghost-btn tiny" type="button" @click="showMovieEditor = !showMovieEditor">
            {{ showMovieEditor ? '取消编辑' : '编辑' }}
          </button>
          <button class="ghost-btn tiny" type="button" @click="openStats('movie')">
            查看统计
          </button>
        </div>
      </div>
      <ul class="list">
        <li
          v-for="movie in visibleMovies"
          :key="movie.item.title"
          class="list-item"
          :title="`${movie.item.title} · ${movie.item.genre} · ${movie.item.language} · ${movie.item.type}`"
          role="button"
          tabindex="0"
          @click="openDetail('movie', movie.item)"
        >
          <div class="row">
            <div class="thumb large" :style="{ backgroundImage: `url(${movie.item.image})` }"></div>
            <div>
              <strong>{{ movie.item.title }}</strong>
              <p class="muted">{{ movie.item.genre }} · {{ movie.item.language }} · {{ movie.item.type }}</p>
            </div>
          </div>
          <div class="inline-actions">
            <span class="status-dot success"></span>
            <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click.stop="removeMovie(movie.idx)">移除</button>
          </div>
        </li>
      </ul>

      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>我的片单</h2>
          <p>默认显示前 3 个片单</p>
        </div>
        <div class="section-actions">
          <RouterLink v-if="favorites.length" class="ghost-btn tiny" to="/movie-list">
            查看全部
          </RouterLink>
        </div>
      </div>
      <div class="list">
        <div v-for="list in visibleUserMovieLists" :key="list.id">
          <div class="list-item" role="button" tabindex="0" @click="togglePlaylistExpand(list.id)">
            <div style="flex:1;">
              <strong>{{ list.name }}</strong>
              <p class="muted">{{ list.count }} 部影视</p>
            </div>
            <span class="status-dot success"></span>
          </div>

          <!-- 展开的影视列表 -->
          <div v-if="expandedPlaylistId === list.id" class="playlist-expand">
            <div v-if="expandedPlaylist && expandedPlaylist.items.length" class="playlist-movies">
              <div
                v-for="item in expandedPlaylist.items"
                :key="item.id"
                class="playlist-movie-item"
              >
                <div class="playlist-movie-link" role="button" tabindex="0" @click="openDetail('movie', item.movie)">
                  <div
                    class="playlist-movie-poster"
                    :style="{ backgroundImage: `url(${mapMovie(item.movie).image})` }"
                  ></div>
                  <div class="playlist-movie-info">
                    <strong>{{ item.movie?.title || '未知' }}</strong>
                    <span class="muted">{{ item.movie?.genre || '' }} · {{ item.movie?.mainType || '' }}</span>
                    <span v-if="item.note" class="muted">📝 {{ item.note }}</span>
                  </div>
                </div>
                <button
                  class="ghost-btn tiny danger"
                  type="button"
                  :disabled="listPlaylistLoading"
                  @click.stop="removePlaylistItem(item.id)"
                >
                  移除
                </button>
              </div>
            </div>
            <p v-if="expandedPlaylist && !expandedPlaylist.items.length" class="muted" style="padding:8px 0 8px 12px;">
              该片单暂无影视
            </p>
          </div>
        </div>
      </div>
      <p v-if="!favorites.length" class="muted">暂无片单</p>
    </div>
  </div>

  <div v-if="addModal" class="detail-backdrop add-layer" @click.self="closeAdd">
    <div class="detail-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeAdd">
        <span aria-hidden="true">×</span>
      </button>
      <h3 style="margin-top: 0">{{ addModalTitle }}</h3>
      <div class="form-grid">
        <template v-if="addModal === 'actor'">
          <div class="field">
            <label>演员</label>
            <select v-model.number="newActorId" :disabled="catalogLoading || !catalogActors.length">
              <option value="">选择演员</option>
              <option v-for="actor in catalogActors" :key="actor.id" :value="actor.id">{{ actor.name }}</option>
            </select>
          </div>
          <p v-if="!catalogLoading && !catalogActors.length" class="muted">暂无演员数据</p>
        </template>
        <template v-else-if="addModal === 'language'">
          <div class="field">
            <label>语种</label>
            <input v-model="newLanguageName" placeholder="添加语种，如 英语/国语" />
          </div>
          <div class="field">
            <label>图片链接（可选）</label>
            <input v-model="newLanguageImage" placeholder="图片链接（可选）" />
          </div>
        </template>
        <template v-else-if="addModal === 'role'">
          <div class="field">
            <label>搜索角色</label>
            <div class="search-box">
              <input
                v-model="roleSearchKeyword"
                type="search"
                placeholder="输入关键词搜索角色..."
                autocomplete="off"
                @input="onRoleSearchInput"
              />
              <div v-if="roleSearchLoading" class="search-hint">搜索中...</div>
              <ul v-else-if="roleSearchResults.length" class="search-results">
                <li
                  v-for="role in roleSearchResults"
                  :key="role.id"
                  :class="{ selected: isRoleSelected(role) }"
                  @click="selectRole(role)"
                >
                  <span class="search-check">{{ isRoleSelected(role) ? '✓' : '' }}</span>
                  <div class="search-result-info">
                    <span class="search-result-title">{{ role.name }}</span>
                    <span class="search-result-meta">{{ role.from || '' }}</span>
                  </div>
                </li>
              </ul>
              <p v-else-if="roleSearchKeyword && !roleSearchLoading" class="search-hint">未找到匹配的角色</p>
            </div>
          </div>
          <div v-if="selectedRoles.length" class="field">
            <span class="search-selected">已选：{{ selectedRolesLabel }}</span>
          </div>
        </template>
        <template v-else-if="addModal === 'customRole'">
          <div class="field">
            <label>角色名</label>
            <input v-model="newCustomRole.name" placeholder="角色名" />
          </div>
          <div class="field">
            <label>来源/作品</label>
            <input v-model="newCustomRole.from" placeholder="来源/作品" />
          </div>
          <div class="field">
            <label>性格特点</label>
            <input v-model="newCustomRole.traits" placeholder="逗号分隔的性格标签" />
          </div>
          <div class="field">
            <label>简介</label>
            <textarea v-model="newCustomRole.summary" placeholder="角色简介"></textarea>
          </div>
          <div class="field">
            <label>图片链接（可选）</label>
            <input v-model="newCustomRole.image" placeholder="图片链接（可选）" />
          </div>
        </template>
        <template v-else-if="addModal === 'movie'">
          <div class="field">
            <label>影视</label>
            <div class="search-wrapper">
              <input
                v-model="movieSearchKeyword"
                type="search"
                placeholder="输入关键词搜索影视..."
                autocomplete="off"
                @input="onMovieSearchInput"
              />
              <div v-if="movieSearchLoading" class="search-hint">搜索中...</div>
              <ul v-else-if="movieSearchResults.length" class="search-results">
                <li
                  v-for="movie in movieSearchResults"
                  :key="movie.id"
                  :class="{ selected: isMovieSelected(movie) }"
                  @click="selectMovie(movie)"
                >
                  <span class="search-check">{{ isMovieSelected(movie) ? '✓' : '' }}</span>
                  <div class="search-result-info">
                    <span class="search-result-title">{{ movie.title }}</span>
                    <span class="search-result-meta">{{ [movie.genre, movie.language, movie.type, movie.year].filter(Boolean).join(' · ') }}</span>
                  </div>
                </li>
              </ul>
              <p v-else-if="movieSearchKeyword && !movieSearchLoading" class="search-hint">未找到匹配的影视</p>
            </div>
          </div>
          <div v-if="selectedMovies.length" class="field">
            <span class="search-selected">{{ selectedMoviesLabel }}</span>
          </div>
        </template>
        <template v-else-if="addModal === 'customMovie'">
          <div class="field">
            <label>片名</label>
            <input v-model="newCustomMovie.title" placeholder="影视名称" />
          </div>
          <div class="field">
            <label>题材</label>
            <input v-model="newCustomMovie.genre" placeholder="题材/类型" />
          </div>
          <div class="field">
            <label>语种</label>
            <input v-model="newCustomMovie.language" placeholder="语种" />
          </div>
          <div class="field">
            <label>类别</label>
            <input v-model="newCustomMovie.type" placeholder="电影/电视剧/动漫等" />
          </div>
          <div class="field">
            <label>导演</label>
            <input v-model="newCustomMovie.director" placeholder="导演" />
          </div>
          <div class="field">
            <label>年份</label>
            <input v-model="newCustomMovie.year" placeholder="年份" />
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>简介</label>
            <textarea v-model="newCustomMovie.summary" placeholder="剧情简介"></textarea>
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>图片链接（可选）</label>
            <input v-model="newCustomMovie.image" placeholder="图片链接（可选）" />
          </div>
        </template>
      </div>
      <div class="form-actions">
        <button class="primary-btn" type="button" @click="handleAddConfirm">添加</button>
        <button class="ghost-btn" type="button" @click="closeAdd">取消</button>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>

  <div v-if="detailModal" class="detail-backdrop detail-layer" @click.self="closeDetail">
    <div class="detail-modal pd-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeDetail">
        <span aria-hidden="true">×</span>
      </button>

      <!-- ── Actor ── -->
      <!-- ── Actor ── -->
      <div v-if="detailModal.type === 'actor'" class="pd-inner">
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

      <!-- ── Movie ── -->
      <div v-else-if="detailModal.type === 'movie'" class="md-inner">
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
                  <div v-if="!detailUserMovieLists.length" class="playlist-empty">
                    暂无片单，<RouterLink to="/movie-list">去创建</RouterLink>
                  </div>
                  <div
                    v-for="list in detailUserMovieLists"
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

      <!-- ── Language / fallback ── -->
      <div v-else class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.name }}</h3>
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
          <div class="pd-section pd-section-sep">
            <h4 class="pd-section-head">关于{{ detailModal.item.name }}</h4>
            <p class="pd-body-text">{{ detailModal.item.description || '暂无介绍。' }}</p>
          </div>
          <div v-if="detailModal.item.examples?.length" class="pd-section">
            <h4 class="pd-section-head">代表作品</h4>
            <ul class="pd-example-list">
              <li v-for="ex in detailModal.item.examples" :key="ex" class="pd-example-item">{{ ex }}</li>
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

      <div class="resize-handle" @mousedown="startResize"></div>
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
          <p class="muted">共 {{ listModalData.items.length }} 项</p>
        </template>
      </div>
      <div v-if="!selectedPlaylist" class="list-search">
        <input
          v-model="listSearch"
          type="search"
          placeholder="搜索名字、出处或标签"
          aria-label="搜索列表"
        />
      </div>
      <div class="list-modal-body">
        <template v-if="['actor', 'role'].includes(listModalData.type)">
          <div class="avatar-grid">
            <div
              v-for="entry in filteredListItems"
              :key="entry.item.name"
              class="pill-card"
              :title="listModalData.type === 'actor' ? `演员：${entry.item.name}` : `角色：${entry.item.name} · 来自：${entry.item.from}`"
              role="button"
              tabindex="0"
              @click="openDetail(listModalData.type, entry.item)"
            >
              <div class="thumb small" :style="{ backgroundImage: `url(${entry.item.image})` }"></div>
              <div>
                <div>{{ entry.item.name }}</div>
                <p v-if="listModalData.type !== 'actor'" class="muted">{{ entry.item.from }}</p>
              </div>
              <button
                v-if="listModalData.type === 'actor' && showActorEditor"
                class="ghost-btn tiny"
                type="button"
                @click.stop="removeActor(entry.idx)"
              >
                移除
              </button>
              <button
                v-else-if="listModalData.type === 'role' && showRoleEditor"
                class="ghost-btn tiny"
                type="button"
                @click.stop="removeRole(entry.idx)"
              >
                移除
              </button>
            </div>
          </div>
          <p v-if="!filteredListItems.length" class="muted">没有匹配的项目</p>
        </template>
        <template v-else-if="listModalData.type === 'movieList'">
          <!-- 片单列表 -->
          <ul v-if="!selectedPlaylistId" class="list">
            <li
              v-for="entry in filteredListItems"
              :key="entry.item.id"
              class="list-item"
              role="button"
              tabindex="0"
              @click="selectedPlaylistId = entry.item.id"
            >
              <div style="flex:1;">
                <strong>{{ entry.item.name }}</strong>
                <p class="muted">{{ entry.item.count }} 部影视</p>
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

          <!-- 选中片单的影视列表 -->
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

          <p v-if="!filteredListItems.length && !selectedPlaylistId" class="muted">没有匹配的片单</p>
        </template>
        <template v-else>
          <div v-if="showMovieEditor" class="batch-actions">
            <button
              class="ghost-btn"
              type="button"
              :disabled="!batchRemoveSet.size"
              @click="batchRemoveMovies"
            >
              批量移除{{ batchRemoveSet.size ? ` (${batchRemoveSet.size})` : '' }}
            </button>
          </div>
          <ul class="list">
            <li
              v-for="entry in filteredListItems"
              :key="entry.item.title"
              class="list-item"
              :title="`${entry.item.title} · ${entry.item.genre} · ${entry.item.language} · ${entry.item.type}`"
              role="button"
              tabindex="0"
              @click="showMovieEditor ? toggleBatchMovie(entry.idx) : openDetail('movie', entry.item)"
            >
              <div class="row">
                <span v-if="showMovieEditor" class="batch-check" :class="{ checked: batchRemoveSet.has(entry.idx) }">
                  {{ batchRemoveSet.has(entry.idx) ? '✓' : '' }}
                </span>
                <div class="thumb large" :style="{ backgroundImage: `url(${entry.item.image})` }"></div>
                <div>
                  <strong>{{ entry.item.title }}</strong>
                  <p class="muted">{{ entry.item.genre }} · {{ entry.item.language }} · {{ entry.item.type }}</p>
                </div>
              </div>
              <div class="inline-actions">
                <span class="status-dot success"></span>
                <button v-if="!showMovieEditor" class="ghost-btn tiny" type="button" @click.stop="openDetail('movie', entry.item)">
                  详情
                </button>
                <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click.stop="removeMovie(entry.idx)">
                  移除
                </button>
              </div>
            </li>
          </ul>
          <p v-if="!filteredListItems.length" class="muted">没有匹配的项目</p>
        </template>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>

  <div v-if="statsModalData" class="detail-backdrop stats-layer" @click.self="closeStats">
    <div class="detail-modal stats-modal">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeStats">
        <span aria-hidden="true">×</span>
      </button>
      <h3 style="margin-top: 0">{{ statsModalData.title }}</h3>
      <div class="stats-grid">
        <div v-for="section in statsSections" :key="section.key" class="field collapsible-field">
          <button class="collapse-head" type="button" @click="toggleStatsSection(section.key)">
            <span>{{ section.label }}</span>
            <span class="caret" :class="{ open: isSectionExpanded(section.key) }">⌄</span>
          </button>
          <div v-show="isSectionExpanded(section.key)" class="bar-chart">
            <div v-for="item in section.items" :key="item.label" class="bar">
              <span class="bar-label">{{ item.label }} · {{ item.count }}</span>
              <div class="bar-track">
                <div class="bar-fill" :style="{ width: barWidth(section.items, item.count) }"></div>
              </div>
            </div>
            <p v-if="!section.items.length" class="muted">{{ section.empty }}</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ── Profile detail modal — two-column layout ── */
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

/* ── Left column ── */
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

.pd-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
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

/* ── Right column ── */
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

.collapsible-field {
  margin-top: 8px;
  margin-bottom: 8px;
}

.bar-chart {
  padding: 8px;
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

/* ── Film list (actor detail) ── */
.pd-film-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pd-film-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}

.pd-film-year {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.40);
  flex-shrink: 0;
  min-width: 32px;
}

.pd-film-title {
  font-weight: 600;
  color: #0f172a;
}

.pd-film-role {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
}

/* ── Movie meta row ── */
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

/* ── Language example list ── */
.pd-example-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pd-example-item {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.05);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 12px;
  color: #334155;
}

.stats-anchor {
  position: relative;
}

/* ── Batch remove in list modal ── */
.batch-actions {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border);
}

.batch-check {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  border-radius: 4px;
  border: 2px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: transparent;
  transition: all 0.15s;
  margin-right: 4px;
}

.batch-check.checked {
  background: #0f172a;
  border-color: #0f172a;
}

/* ── Search input & results dropdown ── */
.search-wrapper {
  position: relative;
}

.search-results {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  z-index: 100;
  max-height: 240px;
  overflow-y: auto;
  margin: 4px 0 0;
  padding: 0;
  list-style: none;
  background: var(--panel-2, #fff);
  border: 1px solid var(--border);
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12);
}

.search-results li {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 14px;
  cursor: pointer;
  transition: background 0.15s;
}

.search-results li:first-child {
  border-radius: 11px 11px 0 0;
}

.search-results li:last-child {
  border-radius: 0 0 11px 11px;
}

.search-results li:hover,
.search-results li.selected {
  background: rgba(15, 23, 42, 0.06);
}

.search-check {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-top: 1px;
  border-radius: 4px;
  border: 2px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: transparent;
  transition: all 0.15s;
}

.search-results li.selected .search-check {
  background: #0f172a;
  border-color: #0f172a;
}

.search-result-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.search-result-title {
  font-weight: 600;
  color: var(--text);
  font-size: 14px;
}

.search-result-meta {
  font-size: 12px;
  color: var(--muted);
}

.search-hint {
  margin-top: 6px;
  font-size: 13px;
  color: var(--muted);
}

.search-selected {
  display: block;
  padding: 8px 14px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.05);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
  word-break: break-all;
}

/* ── Inline expanded playlist ── */
.playlist-expand {
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.02);
  margin: 4px 0 8px;
}

.playlist-movies {
  display: flex;
  flex-direction: column;
}

.playlist-movie-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.05);
  transition: background 0.15s;
}

.playlist-movie-item:last-child {
  border-bottom: none;
}

.playlist-movie-item:hover {
  background: rgba(15, 23, 42, 0.04);
}

.playlist-movie-link {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
  text-decoration: none;
  color: inherit;
  cursor: pointer;
}

.playlist-movie-poster {
  width: 44px;
  height: 62px;
  border-radius: 6px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.playlist-movie-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  font-size: 13px;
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
