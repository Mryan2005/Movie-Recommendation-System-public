<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, reactive } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../stores/authStore'
import {
  getCurrentUser,
  updateUserSettings,
  listMovies,
  listActors,
  listAnimeCharacters,
  listMovieListItems,
  addMovieListItem,
  deleteMovieListItem,
  getUserPreferences,
  updateUserPreferences,
} from '../services/authApi'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, parseTraits, proxyImage } from '../utils/profileMapping'

const auth = useAuthStore()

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
const cosplayRoles = ref([])
const favoriteLanguages = ref([])
const likedMovies = ref([])
const favorites = computed(() =>
  userMovieLists.value.map((list) => ({
    id: list.id,
    name: list.name,
    count: list.items.length,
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
      genreMap.set(movie.genre, (genreMap.get(movie.genre) || 0) + 1)
    }
    if (movie.language) {
      languageMap.set(movie.language, (languageMap.get(movie.language) || 0) + 1)
    }
    if (movie.type) {
      typeMap.set(movie.type, (typeMap.get(movie.type) || 0) + 1)
    }
  })
  return {
    genres: Array.from(genreMap.entries()).map(([label, count]) => ({ label, count })),
    languages: Array.from(languageMap.entries()).map(([label, count]) => ({ label, count })),
    types: Array.from(typeMap.entries()).map(([label, count]) => ({ label, count })),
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
    traits: Array.from(traitMap.entries()).map(([label, count]) => ({ label, count })),
    sources: Array.from(sourceMap.entries()).map(([label, count]) => ({ label, count })),
  }
})
const statsModal = ref(null)
const listModal = ref(null)
const listSearch = ref('')
const expandedStats = ref({})

const newActorId = ref(null)
const newRoleId = ref(null)
const newMovieId = ref(null)
const movieSearchKeyword = ref('')
const movieSearchResults = ref([])
const movieSearchLoading = ref(false)
const selectedMovies = ref([])
let movieSearchTimer = null

const activeMovieList = ref(null)
const listMovieSearchKeyword = ref('')
const listMovieSearchResults = ref([])
const listMovieSearchLoading = ref(false)
const listMovieSelectedMovies = ref([])
const showListMovieSearch = ref(false)
let listMovieSearchTimer = null
const listMovieAddSaving = ref(false)

const newLanguageName = ref('')
const newLanguageImage = ref('')
const newCos = ref({ name: '', from: '', image: '' })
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
const showActorEditor = ref(false)
const showLanguageEditor = ref(false)
const showRoleEditor = ref(false)
const showCosEditor = ref(false)
const showMovieEditor = ref(false)
const batchRemoveSet = ref(new Set())
const detailModal = ref(null)
const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleCos = computed(() => cosplayRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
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

const addRole = () => {
  const selected = findById(catalogCharacters.value, newRoleId.value)
  if (!selected) return false
  if (favoriteRoles.value.some((item) => item.id === selected.id)) return false
  favoriteRoles.value.push({ ...mapCharacter(selected), sourceType: 'catalog' })
  newRoleId.value = null
  return true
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

const addCos = () => {
  const name = newCos.value.name.trim()
  const from = newCos.value.from.trim()
  if (!name || !from) return false
  const image = newCos.value.image.trim() || createThumb(name)
  cosplayRoles.value.push({ name, from, image })
  newCos.value = { name: '', from: '', image: '' }
  return true
}

const removeCos = (index) => cosplayRoles.value.splice(index, 1)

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

const openMovieListDetail = (list) => {
  activeMovieList.value = {
    ...list,
    items: (list.items || []).map((item) => ({
      ...item,
      movie: item.movie ? mapMovie(item.movie) : item.movie,
    })),
  }
  showListMovieSearch.value = false
  listMovieSearchKeyword.value = ''
  listMovieSearchResults.value = []
  listMovieSelectedMovies.value = []
}

const closeMovieListDetail = () => {
  activeMovieList.value = null
  showListMovieSearch.value = false
}

const isListMovieSelected = (movie) => listMovieSelectedMovies.value.some((m) => m.id === movie.id)

const selectedListMoviesLabel = computed(() => {
  const count = listMovieSelectedMovies.value.length
  if (!count) return ''
  if (count === 1) return `已选：${listMovieSelectedMovies.value[0].title}`
  return `已选 ${count} 部：${listMovieSelectedMovies.value.map((m) => m.title).join('、')}`
})

const onListMovieSearchInput = () => {
  clearTimeout(listMovieSearchTimer)
  const keyword = listMovieSearchKeyword.value.trim()
  if (!keyword) {
    listMovieSearchResults.value = []
    return
  }
  listMovieSearchLoading.value = true
  listMovieSearchTimer = setTimeout(async () => {
    try {
      const resp = await listMovies(1, 20, listMovieSearchKeyword.value.trim())
      listMovieSearchResults.value = resp?.items || []
    } catch {
      listMovieSearchResults.value = []
    } finally {
      listMovieSearchLoading.value = false
    }
  }, 300)
}

const selectListMovie = (movie) => {
  const idx = listMovieSelectedMovies.value.findIndex((m) => m.id === movie.id)
  if (idx >= 0) {
    listMovieSelectedMovies.value.splice(idx, 1)
  } else {
    listMovieSelectedMovies.value.push(movie)
  }
}

const addToListMovies = async () => {
  if (!listMovieSelectedMovies.value.length || !activeMovieList.value) return
  listMovieAddSaving.value = true
  try {
    let added = 0
    for (const movie of listMovieSelectedMovies.value) {
      const exists = activeMovieList.value.items.some(
        (item) => item?.movie?.id === movie.id
      )
      if (exists) continue
      await addMovieListItem(auth.state.token, {
        movieListId: activeMovieList.value.id,
        movieId: movie.id,
        note: '',
      }, auth.state.tokenType)
      activeMovieList.value.items.push({ movie: mapMovie(movie) })
      added++
    }
    if (added) listMovieSelectedMovies.value = []
    listMovieSearchKeyword.value = ''
    listMovieSearchResults.value = []
    showListMovieSearch.value = false
  } catch (err) {
    console.error('添加影视到片单失败:', err)
  } finally {
    listMovieAddSaving.value = false
  }
}

const removeFromListMovie = async (index) => {
  const list = activeMovieList.value
  if (!list) return
  const item = list.items[index]
  const itemId = item?.id
  if (itemId) {
    try {
      await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    } catch (err) {
      console.error('移除片单影视失败:', err)
      return
    }
  }
  list.items.splice(index, 1)
}

const visibleListMovies = computed(() => {
  if (!activeMovieList.value) return []
  return activeMovieList.value.items.map((item, idx) => ({ item, idx }))
})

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
    }
    const data = await updateUserSettings(auth.state.token, payload, auth.state.tokenType)
    applyProfile(data)
    auth.updateUser(data)
    profileSuccess.value = '资料已更新'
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
    cosplayRoles.value = (data?.cosplayRoles || []).map((role) => ({
      id: role.id,
      name: role.name,
      from: role.source || '',
      image: role.imageUrl ? proxyImage(role.imageUrl) : createThumb(role.name),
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

const buildPreferencePayload = () => ({
  favoriteActorIds: favoriteActors.value.map((item) => item.id),
  favoriteRoleIds: favoriteRoles.value.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteMovieIds: likedMovies.value.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteLanguages: favoriteLanguages.value.map((item) => ({ name: item.name, imageUrl: item.image })),
  cosplayRoles: cosplayRoles.value.map((item) => ({ name: item.name, source: item.from, imageUrl: item.image })),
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
  detailModal.value = { type, item }
}

const closeDetail = () => {
  detailModal.value = null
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
  } else if (type === 'customRole') {
    newCustomRole.value = { name: '', from: '', traits: '', summary: '', image: '' }
  } else if (type === 'cos') {
    newCos.value = { name: '', from: '', image: '' }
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
    cos: '添加想 cos 的角色',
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
    cos: addCos,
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

const closeList = () => {
  listModal.value = null
}

const listModalData = computed(() => {
  if (!listModal.value) return null
  const map = {
    actor: { title: '全部喜欢的演员', items: favoriteActors.value, type: 'actor' },
    role: { title: '全部喜欢的角色', items: favoriteRoles.value, type: 'role' },
    cos: { title: '全部想 cos 的角色', items: cosplayRoles.value, type: 'cos' },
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
    return
  }
  listSearch.value = ''
  batchRemoveSet.value = new Set()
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
  clearTimeout(listMovieSearchTimer)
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
            <p class="muted">{{ profile.email }}</p>
            <p class="muted">性别：{{ genderLabel }}</p>
            <p class="muted">个性签名：{{ profile.personalSignature || '暂无' }}</p>
            <RouterLink v-if="profile.id" class="link" :to="`/users/${profile.id}`">查看公开主页</RouterLink>
          </div>
        </div>        
      </header>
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
      </div>
      <div class="form-actions">
        <button class="primary-btn" type="button" :disabled="profileLoading" @click="submitProfile">
          {{ profileLoading ? '保存中...' : '保存资料' }}
        </button>
      </div>
      <p v-if="profileError" class="alert error">{{ profileError }}</p>
      <p v-if="profileSuccess" class="alert success">{{ profileSuccess }}</p>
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
              <p class="muted">{{ role.item.from }}</p>
            </div>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click.stop="removeRole(role.idx)">移除</button>
          </div>
        </div>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>想 cos 的角色</h4>
          <div class="section-actions">
            <button v-if="cosplayRoles.length > 10" class="ghost-btn tiny" type="button" @click="openList('cos')">
              显示全部
            </button>
            <button v-if="showCosEditor" class="ghost-btn tiny" type="button" @click="openAdd('cos')">添加</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新想 cos 的角色', '更新 cos 偏好失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showCosEditor = !showCosEditor">
              {{ showCosEditor ? '取消编辑' : '编辑' }}
            </button>
          </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="role in visibleCos"
            :key="role.item.name"
            class="pill-card"
            :title="`角色：${role.item.name} · 来自：${role.item.from}`"
            role="button"
            tabindex="0"
            @click="openDetail('cos', role.item)"
          >
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
              <p class="muted">{{ role.item.from }}</p>
            </div>
            <button v-if="showCosEditor" class="ghost-btn tiny" type="button" @click.stop="removeCos(role.idx)">移除</button>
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
          <button v-if="favorites.length > 3" class="ghost-btn tiny" type="button" @click="openList('movieList')">
            查看全部
          </button>
        </div>
      </div>
      <ul class="list">
        <li v-for="list in visibleUserMovieLists" :key="list.id" class="list-item" role="button" tabindex="0" @click="openMovieListDetail(list)">
          <div>
            <strong>{{ list.name }}</strong>
            <p class="muted">{{ list.count }} 部影视</p>
            <p class="muted">
              {{ (list.items || []).map((row) => row?.movie?.title).filter(Boolean).slice(0, 3).join('、') || '暂无影视' }}
            </p>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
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
            <label>角色</label>
            <select v-model.number="newRoleId" :disabled="catalogLoading || !catalogCharacters.length">
              <option value="">选择角色</option>
              <option v-for="role in catalogCharacters" :key="role.id" :value="role.id">{{ role.name }}</option>
            </select>
          </div>
          <p v-if="!catalogLoading && !catalogCharacters.length" class="muted">暂无角色数据</p>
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
        <template v-else-if="addModal === 'cos'">
          <div class="field">
            <label>角色名</label>
            <input v-model="newCos.name" placeholder="角色名" />
          </div>
          <div class="field">
            <label>来源/作品</label>
            <input v-model="newCos.from" placeholder="来源/作品" />
          </div>
          <div class="field">
            <label>图片链接（可选）</label>
            <input v-model="newCos.image" placeholder="图片链接（可选）" />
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
      <div v-if="detailModal.type === 'actor'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.name }}</h3>
        </div>
        <div class="pd-right">
          <div class="pd-section pd-section-sep">
            <h4 class="pd-section-head">关于演员</h4>
            <p class="pd-body-text">{{ detailModal.item.bio || '暂无介绍。' }}</p>
          </div>
          <div v-if="detailModal.item.highlights?.length" class="pd-section pd-section-sep">
            <h4 class="pd-section-head">特点</h4>
            <div class="pd-tags">
              <span v-for="tag in detailModal.item.highlights" :key="tag" class="pd-tag">{{ tag }}</span>
            </div>
          </div>
          <div v-if="detailModal.item.films?.length" class="pd-section">
            <h4 class="pd-section-head">代表作品</h4>
            <ul class="pd-film-list">
              <li v-for="film in detailModal.item.films" :key="film.title" class="pd-film-item">
                <span class="pd-film-year">{{ film.year }}</span>
                <span class="pd-film-title">{{ film.title }}</span>
                <span v-if="film.role" class="pd-film-role">饰 {{ film.role }}</span>
              </li>
            </ul>
          </div>
        </div>
      </div>

      <!-- ── Role / Cos ── -->
      <div v-else-if="detailModal.type === 'role' || detailModal.type === 'cos'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.name }}</h3>
          <div class="pd-identity">
            <div class="pd-id-row">
              <span class="pd-id-label">来源</span>
              <span>{{ detailModal.item.from }}</span>
            </div>
          </div>
        </div>
        <div class="pd-right">
          <div class="pd-section pd-section-sep">
            <h4 class="pd-section-head">角色简介</h4>
            <p class="pd-body-text">{{ detailModal.item.summary || '暂无简介。' }}</p>
          </div>
          <div v-if="detailModal.item.traits?.length" class="pd-section">
            <h4 class="pd-section-head">性格特点</h4>
            <div class="pd-tags">
              <span v-for="trait in detailModal.item.traits" :key="trait" class="pd-tag">{{ trait }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- ── Movie ── -->
      <div v-else-if="detailModal.type === 'movie'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-poster" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <div class="pd-tags">
            <span
              v-for="tag in [detailModal.item.genre, detailModal.item.language, detailModal.item.type].filter(Boolean)"
              :key="tag"
              class="pd-tag"
            >{{ tag }}</span>
          </div>
        </div>
        <div class="pd-right">
          <div class="pd-section pd-section-sep">
            <h2 class="pd-title">{{ detailModal.item.title }}</h2>
            <p class="pd-meta">{{ [detailModal.item.genre, detailModal.item.language, detailModal.item.type].filter(Boolean).join(' · ') }}</p>
            <div class="pd-movie-meta-row">
              <span v-if="detailModal.item.year" class="pd-meta-tag">{{ detailModal.item.year }}</span>
              <span v-if="detailModal.item.director" class="pd-meta-tag">导演：{{ detailModal.item.director }}</span>
            </div>
          </div>
          <div class="pd-section">
            <h4 class="pd-section-head">剧情简介</h4>
            <p class="pd-body-text">{{ detailModal.item.summary || '暂无简介。' }}</p>
          </div>
        </div>
      </div>

      <!-- ── Language / fallback ── -->
      <div v-else class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.name }}</h3>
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
        <h3>{{ listModalData.title }}</h3>
        <p class="muted">共 {{ listModalData.items.length }} 项</p>
      </div>
      <div class="list-search">
        <input
          v-model="listSearch"
          type="search"
          placeholder="搜索名字、出处或标签"
          aria-label="搜索列表"
        />
      </div>
      <div class="list-modal-body">
        <template v-if="['actor', 'role', 'cos'].includes(listModalData.type)">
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
              <button
                v-else-if="listModalData.type === 'cos' && showCosEditor"
                class="ghost-btn tiny"
                type="button"
                @click.stop="removeCos(entry.idx)"
              >
                移除
              </button>
            </div>
          </div>
          <p v-if="!filteredListItems.length" class="muted">没有匹配的项目</p>
        </template>
        <template v-else-if="listModalData.type === 'movieList'">
          <ul class="list">
            <li
              v-for="entry in filteredListItems"
              :key="entry.item.id"
              class="list-item"
              role="button"
              tabindex="0"
              @click="closeList(); openMovieListDetail(entry.item)"
            >
              <div>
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
          <p v-if="!filteredListItems.length" class="muted">没有匹配的片单</p>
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

  <div v-if="activeMovieList" class="detail-backdrop detail-layer" @click.self="closeMovieListDetail">
    <div class="detail-modal pd-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeMovieListDetail">
        <span aria-hidden="true">×</span>
      </button>
      <div class="pd-inner" style="flex-direction: column; overflow: auto; flex: 1">
        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px">
          <div>
            <h2 style="margin: 0">{{ activeMovieList.name }}</h2>
            <p class="muted" style="margin: 4px 0 0">{{ activeMovieList.items.length }} 部影视</p>
          </div>
          <button class="primary-btn" type="button" @click="showListMovieSearch = !showListMovieSearch">
            {{ showListMovieSearch ? '取消添加' : '添加影视' }}
          </button>
        </div>

        <div v-if="showListMovieSearch" class="list-add-search">
          <div class="search-wrapper" style="margin-bottom: 8px">
            <input
              v-model="listMovieSearchKeyword"
              type="search"
              placeholder="输入关键词搜索影视..."
              autocomplete="off"
              @input="onListMovieSearchInput"
            />
            <div v-if="listMovieSearchLoading" class="search-hint">搜索中...</div>
            <ul v-else-if="listMovieSearchResults.length" class="search-results">
              <li
                v-for="movie in listMovieSearchResults"
                :key="movie.id"
                :class="{ selected: isListMovieSelected(movie) }"
                @click="selectListMovie(movie)"
              >
                <span class="search-check">{{ isListMovieSelected(movie) ? '✓' : '' }}</span>
                <div class="search-result-info">
                  <span class="search-result-title">{{ movie.title }}</span>
                  <span class="search-result-meta">{{ [movie.genre, movie.language, movie.type, movie.year].filter(Boolean).join(' · ') }}</span>
                </div>
              </li>
            </ul>
            <p v-else-if="listMovieSearchKeyword && !listMovieSearchLoading" class="search-hint">未找到匹配的影视</p>
          </div>
          <div v-if="listMovieSelectedMovies.length" style="margin-bottom: 8px">
            <span class="search-selected">{{ selectedListMoviesLabel }}</span>
          </div>
          <button
            class="primary-btn"
            type="button"
            :disabled="!listMovieSelectedMovies.length || listMovieAddSaving"
            @click="addToListMovies"
          >
            {{ listMovieAddSaving ? '添加中...' : '确认添加到片单' }}
          </button>
        </div>

        <ul v-if="activeMovieList.items.length" class="list" style="flex: 1; overflow: auto">
          <li
            v-for="(entry, index) in visibleListMovies"
            :key="entry.item?.movie?.id || index"
            class="list-item"
          >
            <div class="row">
              <img
                v-if="entry.item?.movie?.image"
                class="thumb large"
                :src="entry.item.movie.image"
                referrerpolicy="never"
              />
              <div>
                <strong>{{ entry.item?.movie?.title || '未知' }}</strong>
                <p class="muted">{{ [entry.item?.movie?.genre, entry.item?.movie?.language, entry.item?.movie?.type].filter(Boolean).join(' · ') }}</p>
                <p v-if="entry.item?.note" class="muted">备注：{{ entry.item.note }}</p>
              </div>
            </div>
            <button class="ghost-btn tiny" type="button" @click="removeFromListMovie(index)">移除</button>
          </li>
        </ul>
        <p v-else-if="!showListMovieSearch" class="muted">该片单暂无影视</p>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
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
</style>
