<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { getMovie, getUserPreferences, updateFavoriteMovies, listMovieListItems, addMovieListItem, submitFeedback } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='200'><rect width='100%' height='100%' rx='10' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='16' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const movie = ref(null)
const loading = ref(true)
const error = ref('')
const favoriteLoading = ref(false)
const favoriteMessage = ref('')
const favoriteError = ref('')
const isFavorited = ref(false)

const showPlaylistPicker = ref(false)
const userMovieLists = ref([])
const playlistLoading = ref(false)
const playlistMessage = ref('')
const playlistError = ref('')
const playlistTimeout = ref(null)

const comments = ref([
  { user: 'FilmGeek', rating: 5, text: 'IMAX 体验震撼，配乐和场面全程高能。', time: '1 天前' },
  { user: 'Aria', rating: 4, text: '叙事更紧凑，想二刷。', time: '3 天前' },
])

const showFeedbackForm = ref(false)
const feedbackContent = ref('')
const feedbackLoading = ref(false)
const feedbackMessage = ref('')
const feedbackError = ref('')
const feedbackTimeout = ref(null)

const toggleFeedbackForm = () => {
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  showFeedbackForm.value = !showFeedbackForm.value
  feedbackContent.value = ''
  feedbackMessage.value = ''
  feedbackError.value = ''
}

const submitFeedbackHandler = async () => {
  if (!feedbackContent.value.trim()) return
  if (!movie.value?.id || !auth.state.token) return
  feedbackLoading.value = true
  feedbackMessage.value = ''
  feedbackError.value = ''
  try {
    await submitFeedback(auth.state.token, {
      targetId: movie.value.id,
      targetType: 'movie',
      targetName: movie.value.title,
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

const newComment = ref({ user: '', rating: 5, text: '' })

const submitComment = () => {
  if (!newComment.value.user || !newComment.value.text) return
  comments.value.unshift({
    user: newComment.value.user,
    rating: newComment.value.rating,
    text: newComment.value.text,
    time: '刚刚',
  })
  newComment.value = { user: '', rating: 5, text: '' }
}

const starsForRating = (rating) => {
  if (!rating) return ''
  const filled = Math.round(rating / 2)
  return '★'.repeat(filled) + '☆'.repeat(5 - filled)
}

const buildMovie = (data) => ({
  id: data.id,
  title: data.title,
  originalTitle: data.aka || '',
  year: data.releasePremiere?.slice(0, 4) || '',
  duration: data.runtime ? `${data.runtime} 分钟` : '',
  genres: [data.genre, data.mainType].filter(Boolean),
  director: data.director || '',
  rating: null,
  ratingCount: '',
  summary: data.synopsis || '暂无简介。',
  movieTags: data.movieTags || data.movie_tags || '',
  cast: (data.castList && data.castList.length
    ? data.castList.map((c) => ({
        id: c.actorId,
        name: c.name,
        role: c.role || '',
        image: c.imageUrl ? proxyImage(c.imageUrl) : createThumb(c.name, '#1e3a8a'),
      }))
    : (data.cast || '').split(/[、/,，]/).map((name) => {
        name = name.trim()
        return name ? { id: null, name, role: '', image: createThumb(name, '#1e3a8a') } : null
      }).filter(Boolean)
  ),
  image: data.posterImageUrl ? proxyImage(data.posterImageUrl) : createThumb(data.title),
  country: data.countryRegion || '',
  language: data.language || '',
  releaseDate: data.releasePremiere || '',
})

const fetchMovie = async () => {
  const id = Number(route.params.id)
  movie.value = null
  if (!id) {
    error.value = '无效的电影编号'
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const data = await getMovie(id)
    movie.value = buildMovie(data)
  } catch (err) {
    error.value = err.message || '加载电影详情失败'
  } finally {
    loading.value = false
  }
}

const checkFavoriteStatus = async () => {
  if (!movie.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(movie.value.id)
  } catch (e) {
    // silently fail — button defaults to "add" state
  }
}

const addMovieToFavorites = async () => {
  if (!movie.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    const ids = Array.from(new Set([...existingIds, movie.value.id]))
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
  if (!movie.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteMovies || []).map((item) => item.id).filter(Boolean)
    const ids = existingIds.filter((id) => id !== movie.value.id)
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
  } catch (e) {
    // silently fail — user can still see the button
  }
}

const togglePlaylistPicker = () => {
  showPlaylistPicker.value = !showPlaylistPicker.value
  if (showPlaylistPicker.value && !userMovieLists.value.length) {
    loadUserMovieLists()
  }
}

const addToPlaylist = async (listId, listName) => {
  if (!auth.state.token || !movie.value?.id) return
  playlistLoading.value = true
  playlistMessage.value = ''
  playlistError.value = ''
  try {
    await addMovieListItem(
      auth.state.token,
      { listId, movieId: movie.value.id, note: '' },
      auth.state.tokenType
    )
    const targetList = userMovieLists.value.find((l) => l.id === listId)
    if (targetList) {
      if (!targetList.items) targetList.items = []
      targetList.items.push({ movieId: movie.value.id })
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

const DEFAULT_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }

const modalSize = ref({ ...DEFAULT_SIZE })
const resizeState = ref({ active: false, startX: 0, startY: 0, startW: 0, startH: 0 })

const clampSize = (w, h) => {
  const maxW = typeof window !== 'undefined' ? Math.min(MAX_SIZE.width, window.innerWidth - 32) : MAX_SIZE.width
  const maxH = typeof window !== 'undefined' ? Math.min(MAX_SIZE.height, window.innerHeight - 32) : MAX_SIZE.height
  return {
    width: Math.min(Math.max(w, MIN_SIZE.width), Math.max(maxW, MIN_SIZE.width)),
    height: Math.min(Math.max(h, MIN_SIZE.height), Math.max(maxH, MIN_SIZE.height)),
  }
}

const handleResizeMove = (e) => {
  if (!resizeState.value.active) return
  const dx = e.clientX - resizeState.value.startX
  const dy = e.clientY - resizeState.value.startY
  modalSize.value = clampSize(resizeState.value.startW + dx, resizeState.value.startH + dy)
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

const startResize = (e) => {
  e.preventDefault()
  resizeState.value = {
    active: true,
    startX: e.clientX,
    startY: e.clientY,
    startW: modalSize.value.width,
    startH: modalSize.value.height,
  }
  if (typeof window !== 'undefined') {
    window.addEventListener('mousemove', handleResizeMove)
    window.addEventListener('mouseup', stopResize)
  }
}

const modalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

onMounted(async () => {
  modalSize.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  await fetchMovie()
  loadUserMovieLists()
  checkFavoriteStatus()
})

onBeforeUnmount(() => {
  stopResizeListeners()
  if (playlistTimeout.value) clearTimeout(playlistTimeout.value)
  if (feedbackTimeout.value) clearTimeout(feedbackTimeout.value)
})

const close = () => {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/')
}
</script>


<template>
  <div class="detail-backdrop">
    <div class="detail-modal movie-detail-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="md-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="movie" class="md-inner">
        <!-- Left: poster + score -->
        <div class="md-left">
          <div class="md-poster" :style="{ backgroundImage: `url(${movie.image})` }"></div>
          <div class="md-score-block">
            <template v-if="movie.rating">
              <span class="md-score">{{ movie.rating }}</span>
              <div class="md-stars">{{ starsForRating(movie.rating) }}</div>
              <span v-if="movie.ratingCount" class="md-score-count">{{ movie.ratingCount }}</span>
            </template>
            <template v-else>
              <span class="md-score">--</span>
              <div class="md-stars">暂无评分</div>
            </template>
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
          </div>
          <p v-if="favoriteMessage" class="alert success" style="margin-top:8px;">{{ favoriteMessage }}</p>
          <p v-if="favoriteError" class="alert error" style="margin-top:8px;">{{ favoriteError }}</p>
          <p v-if="playlistMessage" class="alert success" style="margin-top:8px;">{{ playlistMessage }}</p>
          <p v-if="playlistError" class="alert error" style="margin-top:8px;">{{ playlistError }}</p>
          <div class="md-genre-tags">
            <span v-for="g in movie.genres" :key="g" class="md-tag">{{ g }}</span>
          </div>
        </div>

        <!-- Right: details + cast + comments -->
        <div class="md-right">
          <div class="md-title-block">
            <div class="md-title-row">
              <h2 class="md-title">{{ movie.title }}</h2>
              <RouterLink :to="`/movie-detail/${movie.id}`" class="md-fullpage-link" title="在独立页面查看">🔗</RouterLink>
            </div>
            <p class="md-original-title">{{ movie.originalTitle }}</p>
            <div class="md-meta">
              <span>{{ movie.year }}</span>
              <span>{{ movie.duration }}</span>
              <span>{{ movie.country }}</span>
              <span>{{ movie.language }}</span>
            </div>
          </div>

          <div class="md-info">
            <p><span class="info-label">导演</span>{{ movie.director }}</p>
            <p><span class="info-label">上映</span>{{ movie.releaseDate }}</p>
            <p v-if="movie.movieTags"><span class="info-label">AI推断</span>{{ movie.movieTags }}</p>
            <p class="md-synopsis">{{ movie.summary }}</p>
          </div>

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

          <div v-if="movie.cast?.length" class="md-cast">
            <h4 class="md-section-head">主演</h4>
            <div class="md-cast-list">
              <div v-for="actor in movie.cast" :key="actor.name" class="md-cast-item">
                <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></RouterLink>
                <div v-else class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></div>
                <div class="md-cast-name">{{ actor.name }}</div>
                <div class="md-cast-role">{{ actor.role }}</div>
              </div>
            </div>
          </div>

          <div class="md-comments">
            <h4 class="md-section-head">
              观众评论
              <span class="md-count-badge">{{ comments.length }}</span>
            </h4>
            <div class="md-comment-form">
              <input v-model="newComment.user" placeholder="昵称" class="md-input" />
              <input
                v-model.number="newComment.rating"
                type="number"
                min="1"
                max="5"
                placeholder="1-5"
                class="md-input md-input-sm"
              />
              <input
                v-model="newComment.text"
                placeholder="写下你的想法…"
                class="md-input md-input-flex"
                @keyup.enter="submitComment"
              />
              <button class="md-submit-btn" type="button" @click="submitComment">发布</button>
            </div>
            <ul class="md-comment-list">
              <li v-for="(c, i) in comments" :key="i" class="md-comment-item">
                <strong>{{ c.user }}</strong>
                <span class="md-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
                <span v-if="c.emotionTag" class="emotion-tags">
                <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
              </span>
                <span class="md-comment-text">{{ c.text }}</span>
                <span class="md-time">{{ c.time }}</span>
              </li>
            </ul>
          </div>
        </div>
      </div>
      <p v-else class="muted">暂无电影详情</p>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.detail-backdrop {
  cursor: default;
}

.movie-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.md-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.md-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* ── Left column ── */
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

.md-score-block {
  text-align: center;
}

.md-score {
  font-size: 36px;
  font-weight: 800;
  color: #1e293b;
  line-height: 1;
}

.md-stars {
  font-size: 16px;
  color: #f59e0b;
  letter-spacing: 2px;
  margin: 2px 0;
}

.md-score-count {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.5);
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

/* ── Right column ── */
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

.md-original-title {
  margin: 0 0 6px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.5);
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
  width: 48px;
  color: rgba(15, 23, 42, 0.45);
  margin-right: 6px;
}

.md-synopsis {
  margin-top: 4px !important;
  line-height: 1.6;
  color: rgba(15, 23, 42, 0.70) !important;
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

.md-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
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
.md-comments {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.md-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.md-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.md-input-sm {
  width: 52px;
}

.md-input-flex {
  flex: 1;
  min-width: 120px;
}

.md-submit-btn {
  padding: 6px 14px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.14);
  background: rgba(15, 23, 42, 0.08);
  color: #1e293b;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.15s ease;
}

.md-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.md-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.md-comment-item {
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.md-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.md-comment-text {
  flex: 1;
  min-width: 0;
}

.md-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}

.detail-actions {
  display: flex;
  gap: 8px;
  align-items: center;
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
