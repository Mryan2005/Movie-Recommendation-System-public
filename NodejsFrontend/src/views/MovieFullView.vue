<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getMovie, getMovieCharacters, getUserPreferences, updateFavoriteMovies, listMovieListItems, addMovieListItem, createMovieComment, listMovieComments, toggleCommentLike, deleteMovieComment, submitFeedback } from '../services/authApi'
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

const showFeedbackForm = ref(false)
const feedbackContent = ref('')
const feedbackLoading = ref(false)
const feedbackMessage = ref('')
const feedbackError = ref('')
const feedbackTimeout = ref(null)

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
      userId: c.userId,
      user: c.nickname || c.username || '匿名',
      rating: c.rating,
      text: c.content,
      time: formatTime(c.createdAt),
      likesCount: c.likesCount || 0,
      liked: c.likedByCurrentUser || false,
      emotionTag: c.emotionTag || '',
      sentiment: c.sentiment || '',
    }))
  } catch {
    comments.value = []
  } finally {
    commentsLoading.value = false
  }
}

const setSort = (mode) => {
  sortMode.value = mode
  if (movie.value) loadComments(movie.value.id)
}

const toggleLike = async (comment) => {
  if (!auth.state.token || !movie.value) return
  try {
    await toggleCommentLike(auth.state.token, comment.id)
    await loadComments(movie.value.id)
  } catch { /* silently fail */ }
}

const deleteComment = async (comment) => {
  if (!auth.state.token || !movie.value) return
  if (!confirm('确定删除该评论吗？')) return
  try {
    await deleteMovieComment(auth.state.token, comment.id)
    await loadComments(movie.value.id)
  } catch { /* silently fail */ }
}

const animeCharacters = ref([])
const isAnime = (data) => {
  const t = (data.genre + ' ' + data.mainType).toLowerCase()
  return t.includes('动画') || t.includes('动漫')
}
const loadAnimeCharacters = async (movieId) => {
  try { animeCharacters.value = (await getMovieCharacters(movieId)) || [] }
  catch { animeCharacters.value = [] }
}

const currentUserId = computed(() => auth.state.user?.id)

// ── Actor detail modal ──
const actorModal = ref(null)
const actorModalLoading = ref(false)

const openActorDetail = async (actor) => {
  if (!actor.id) return
  actorModalLoading.value = true
  actorModal.value = null
  try {
    const data = await getActor(actor.id)
    actorModal.value = {
      id: data.id,
      name: data.name,
      image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
      bio: data.introduction || '暂无简介。',
      films: (data.filmList || []).map((f) => ({
        movieId: f.movieId,
        title: f.title,
        year: f.year || '',
        role: f.role || '',
        poster: f.posterImageUrl ? proxyImage(f.posterImageUrl) : createThumb(f.title, '#1e3a8a'),
      })),
    }
  } catch { actorModal.value = null }
  finally { actorModalLoading.value = false }
}

const actorModalStyle = { width: '911px', height: '568px' }

const closeActorModal = () => { actorModal.value = null }

const goToMovie = (movieId) => {
  if (!movieId) return
  actorModal.value = null
  router.push(`/movie/${movieId}`)
}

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

const formatTime = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const now = new Date()
  const diff = now - d
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} 天前`
  return d.toLocaleDateString('zh-CN')
}

const submitComment = async () => {
  if (!newComment.value.text) return
  if (!auth.state.token) return
  try {
    await createMovieComment(auth.state.token, movie.value.id, {
      rating: newComment.value.rating,
      content: newComment.value.text,
    })
    newComment.value = { rating: 5, text: '' }
    await loadComments(movie.value.id)
  } catch {
    // silently fail
  }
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
    loadComments(id)
    if (isAnime(data)) loadAnimeCharacters(id)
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
    // silently fail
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
    // silently fail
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

const goBack = () => {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/')
  }
}

onMounted(async () => {
  await fetchMovie()
  loadUserMovieLists()
  checkFavoriteStatus()
})

onBeforeUnmount(() => {
  if (playlistTimeout.value) clearTimeout(playlistTimeout.value)
  if (feedbackTimeout.value) clearTimeout(feedbackTimeout.value)
})
</script>


<template>
  <div class="mf-page">
    <div class="mf-container">
      <button class="mf-back" type="button" @click="goBack">← 返回</button>

      <div v-if="loading" class="mf-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>

      <div v-else-if="movie" class="mf-inner">
        <!-- Left: poster + score -->
        <div class="mf-left">
          <div class="mf-poster" :style="{ backgroundImage: `url(${movie.image})` }"></div>
          <div class="mf-score-block">
            <template v-if="movie.rating">
              <span class="mf-score">{{ movie.rating }}</span>
              <div class="mf-stars">{{ starsForRating(movie.rating) }}</div>
              <span v-if="movie.ratingCount" class="mf-score-count">{{ movie.ratingCount }}</span>
            </template>
            <template v-else>
              <span class="mf-score">--</span>
              <div class="mf-stars">暂无评分</div>
            </template>
          </div>
          <div v-if="auth.isLoggedIn.value" class="mf-actions">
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
            <div class="mf-playlist-wrapper">
              <button class="ghost-btn tiny" type="button" :disabled="playlistLoading" @click="togglePlaylistPicker">
                {{ playlistLoading ? '添加中...' : '添加到片单 ▾' }}
              </button>
              <div v-if="showPlaylistPicker" class="mf-playlist-dropdown">
                <div v-if="!userMovieLists.length" class="mf-playlist-empty">
                  暂无片单，<RouterLink to="/movie-list">去创建</RouterLink>
                </div>
                <div
                  v-for="list in userMovieLists"
                  :key="list.id"
                  class="mf-playlist-option"
                  @click="addToPlaylist(list.id, list.name)"
                >
                  <span>{{ list.name }}</span>
                  <span class="mf-playlist-count">{{ (list.items || []).length }} 部</span>
                </div>
                <div class="mf-playlist-footer">
                  <RouterLink to="/movie-list">+ 创建新片单</RouterLink>
                </div>
              </div>
            </div>
          </div>
          <p v-if="favoriteMessage" class="alert success" style="margin-top:8px;">{{ favoriteMessage }}</p>
          <p v-if="favoriteError" class="alert error" style="margin-top:8px;">{{ favoriteError }}</p>
          <p v-if="playlistMessage" class="alert success" style="margin-top:8px;">{{ playlistMessage }}</p>
          <p v-if="playlistError" class="alert error" style="margin-top:8px;">{{ playlistError }}</p>
          <div class="mf-genre-tags">
            <span v-for="g in movie.genres" :key="g" class="mf-tag">{{ g }}</span>
          </div>
        </div>

        <!-- Right: details + cast + comments -->
        <div class="mf-right">
          <div class="mf-title-block">
            <h2 class="mf-title">{{ movie.title }}</h2>
            <p class="mf-original-title">{{ movie.originalTitle }}</p>
            <div class="mf-meta">
              <span>{{ movie.year }}</span>
              <span>{{ movie.duration }}</span>
              <span>{{ movie.country }}</span>
              <span>{{ movie.language }}</span>
            </div>
          </div>

          <div class="mf-info">
            <p><span class="mf-info-label">导演</span>{{ movie.director }}</p>
            <p><span class="mf-info-label">上映</span>{{ movie.releaseDate }}</p>
            <p v-if="movie.movieTags"><span class="mf-info-label">AI推断</span>{{ movie.movieTags }}</p>
            <p class="mf-synopsis">{{ movie.summary }}</p>
          </div>

          <div class="mf-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="mf-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：上映日期有误、导演信息不正确…"
                class="mf-feedback-textarea"
                rows="3"
              ></textarea>
              <div class="mf-feedback-actions">
                <button
                  class="ad-submit-btn"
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

          <div v-if="movie.cast?.length" class="mf-cast">
            <h4 class="mf-section-head">主演</h4>
            <div class="mf-cast-list">
              <div v-for="actor in movie.cast" :key="actor.name" class="mf-cast-item">
                <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="mf-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></RouterLink>
                <div v-else class="mf-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></div>
                <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="mf-cast-name">{{ actor.name }}</RouterLink>
                <span v-else class="mf-cast-name">{{ actor.name }}</span>
              </div>
            </div>
          </div>
          <div v-if="animeCharacters.length" class="mf-cast">
            <h4 class="mf-section-head">动漫角色</h4>
            <div class="mf-cast-list">
              <div v-for="c in animeCharacters" :key="c.id" class="mf-cast-item">
                <RouterLink :to="`/role/${c.id}`" class="mf-cast-thumb" :style="{ backgroundImage: `url(${proxyImage(c.imageUrl) || createThumb(c.name, '#1e3a8a')})` }"></RouterLink>
                <RouterLink :to="`/role/${c.id}`" class="mf-cast-name">{{ c.name }}</RouterLink>
              </div>
            </div>
          </div>

          <div class="ad-comments">
            <h4 class="mf-section-head">
              观众评论
              <span class="ad-count-badge">{{ comments.length }}</span>
              <span class="ad-sort-tabs">
                <button :class="['ad-sort-tab', { active: sortMode === 'newest' }]" @click="setSort('newest')">最新</button>
                <button :class="['ad-sort-tab', { active: sortMode === 'hottest' }]" @click="setSort('hottest')">最热</button>
              </span>
            </h4>
            <div v-if="auth.isLoggedIn.value" class="ad-comment-form">
              <input v-model.number="newComment.rating" type="number" min="1" max="5" placeholder="1-5" class="ad-input ad-input-sm" />
              <input v-model="newComment.text" placeholder="写下你的想法…" class="ad-input ad-input-flex" @keyup.enter="submitComment" />
              <button class="ad-submit-btn" type="button" @click="submitComment">发布</button>
            </div>
            <p v-else class="muted" style="margin-bottom:10px;">
              <RouterLink to="/login">登录</RouterLink> 后即可发表评论
            </p>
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

      <p v-else class="muted">暂无电影详情</p>
    </div>
  </div>

  <!-- Actor detail modal -->
  <div v-if="actorModal || actorModalLoading" class="detail-backdrop" @click.self="closeActorModal">
    <div class="detail-modal movie-detail-modal" :style="actorModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeActorModal"><span aria-hidden="true">×</span></button>
      <div v-if="actorModalLoading" class="md-loading">加载中...</div>
      <template v-else-if="actorModal">
        <div class="md-inner">
          <div class="md-left">
            <div class="md-poster" :style="{ backgroundImage: `url(${actorModal.image})` }"></div>
          </div>
          <div class="md-right">
            <div class="md-title-block">
              <div class="md-title-row">
                <h2 class="md-title">{{ actorModal.name }}</h2>
                <RouterLink :to="`/actor-detail/${actorModal.id}`" class="md-fullpage-link" title="在独立页面查看">🔗</RouterLink>
              </div>
              <div class="md-meta">
                <span v-if="actorModal.films?.length">{{ actorModal.films.length }} 部作品</span>
              </div>
            </div>
            <div class="md-info">
              <p class="md-synopsis">{{ actorModal.bio }}</p>
            </div>
            <div v-if="actorModal.films?.length" class="md-cast">
              <h4 class="md-section-head">主要作品</h4>
              <div class="md-cast-list">
                <div v-for="film in actorModal.films" :key="film.title" class="md-cast-item" role="button" tabindex="0" @click="goToMovie(film.movieId)">
                  <div class="md-cast-thumb" :style="{ backgroundImage: `url(${film.poster})` }"></div>
                  <div class="md-cast-name">{{ film.title }}</div>
                  <div v-if="film.role" class="md-cast-role">{{ film.role === '演员' || film.role === '配音' || film.role === '导演' ? film.role : `饰 ${film.role}` }}</div>
                  <div v-else class="md-cast-role">{{ film.year }}</div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.mf-page {
  min-height: 100vh;
  background: var(--bg, #f8fafc);
  padding: 24px 32px;
}

.mf-container {
  max-width: 960px;
  margin: 0 auto;
}

.mf-back {
  background: none;
  border: none;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.55);
  cursor: pointer;
  padding: 0;
  margin-bottom: 20px;
  transition: color 0.15s;
}

.mf-back:hover {
  color: #0f172a;
}

.mf-loading {
  padding: 16px 0;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.mf-inner {
  display: flex;
  gap: 24px;
}

/* ── Left column ── */
.mf-left {
  width: 200px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

.mf-poster {
  width: 160px;
  height: 228px;
  border-radius: 12px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.mf-score-block {
  text-align: center;
}

.mf-score {
  font-size: 36px;
  font-weight: 800;
  color: #1e293b;
  line-height: 1;
}

.mf-stars {
  font-size: 16px;
  color: #f59e0b;
  letter-spacing: 2px;
  margin: 2px 0;
}

.mf-score-count {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.5);
}

.mf-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.mf-genre-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.mf-tag {
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 12px;
  color: #334155;
}

/* ── Right column ── */
.mf-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.mf-title {
  margin: 0 0 4px;
  font-size: 26px;
  font-weight: 800;
  color: #0f172a;
}

.mf-original-title {
  margin: 0 0 8px;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.5);
}

.mf-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.65);
}

.mf-meta span::after {
  content: '·';
  margin-left: 10px;
  opacity: 0.5;
}

.mf-meta span:last-child::after {
  content: '';
}

.mf-info {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.80);
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 12px;
}

.mf-info p {
  margin: 0;
}

.mf-info-label {
  display: inline-block;
  width: 48px;
  color: rgba(15, 23, 42, 0.45);
  margin-right: 8px;
}

.mf-synopsis {
  margin-top: 6px !important;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.70) !important;
}

.mf-section-head {
  margin: 0 0 10px;
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 8px;
}

.mf-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 8px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

/* ── Cast ── */
.mf-cast {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 12px;
}

.mf-cast-list {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.mf-cast-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 72px;
  text-align: center;
}

.mf-cast-thumb {
  width: 56px;
  height: 56px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  display: block;
}

.mf-cast-thumb[role="button"], .mf-cast-name[role="button"] { cursor: pointer; }

.mf-cast-name {
  font-size: 11px;
  font-weight: 600;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 72px;
}

/* ── Comments ── */
.ad-comments {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 12px;
}

.ad-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.ad-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.ad-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.ad-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.ad-input-sm {
  width: 52px;
}

.ad-input-flex {
  flex: 1;
  min-width: 120px;
}

.ad-submit-btn {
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

.ad-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.ad-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.ad-comment-item {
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

.ad-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.ad-comment-text {
  flex: 1;
  min-width: 0;
}

.ad-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}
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

/* ── Movie/actor detail modal (matching HomeView movie-detail-modal) ── */
.movie-detail-modal { overflow: hidden; display: flex; flex-direction: column; }
.md-loading { padding: 16px; font-weight: 600; color: rgba(15,23,42,0.7); }
.md-inner { display: flex; gap: 16px; height: 100%; padding-top: 8px; overflow: hidden; }
.md-left { width: 190px; flex-shrink: 0; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.md-poster { width: 130px; height: 185px; border-radius: 10px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); border: 2px solid rgba(15,23,42,0.12); flex-shrink: 0; }
.md-right { flex: 1; min-width: 0; overflow-y: auto; display: flex; flex-direction: column; gap: 12px; padding-right: 4px; scrollbar-width: thin; scrollbar-color: rgba(15,23,42,0.2) transparent; }
.md-title-block { }
.md-title-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.md-title { margin: 0 0 2px; font-size: 22px; font-weight: 800; color: #0f172a; }
.md-fullpage-link { flex-shrink: 0; font-size: 16px; text-decoration: none; opacity: 0.5; transition: opacity 0.15s; line-height: 1; padding: 2px; }
.md-fullpage-link:hover { opacity: 1; }
.md-meta { display: flex; flex-wrap: wrap; gap: 8px; font-size: 13px; color: rgba(15,23,42,0.65); }
.md-meta span::after { content: '·'; margin-left: 8px; opacity: 0.5; }
.md-meta span:last-child::after { content: ''; }
.md-info { display: flex; flex-direction: column; gap: 4px; font-size: 13px; color: rgba(15,23,42,0.80); border-top: 1px solid rgba(15,23,42,0.10); padding-top: 10px; }
.md-info p { margin: 0; }
.info-label { display: inline-block; width: 32px; color: rgba(15,23,42,0.45); margin-right: 6px; }
.md-synopsis { margin-top: 4px !important; line-height: 1.6; color: rgba(15,23,42,0.70) !important; }
.md-section-head { margin: 0 0 8px; font-size: 14px; font-weight: 700; color: #0f172a; display: flex; align-items: center; gap: 6px; }
.md-cast { border-top: 1px solid rgba(15,23,42,0.10); padding-top: 10px; }
.md-cast-list { display: flex; gap: 10px; flex-wrap: wrap; }
.md-cast-item { display: flex; flex-direction: column; align-items: center; gap: 4px; width: 68px; text-align: center; }
.md-cast-item[role="button"] { cursor: pointer; }
.md-cast-thumb { width: 52px; height: 52px; border-radius: 8px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); border: 1px solid rgba(15,23,42,0.10); display: block; }
.md-cast-name { font-size: 11px; font-weight: 600; color: #1e293b; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 68px; }
a.md-cast-name { text-decoration: none; }
a.md-cast-name:hover { color: #2563eb; }
.md-cast-role { font-size: 10px; color: rgba(15,23,42,0.50); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 68px; }

/* ── Playlist picker ── */
.mf-playlist-wrapper {
  position: relative;
}

.mf-playlist-dropdown {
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

.mf-playlist-option {
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
}

.mf-playlist-option:hover {
  background: #f1f5f9;
}

.mf-playlist-count {
  font-size: 12px;
  color: var(--muted, #94a3b8);
}

.mf-playlist-empty {
  padding: 8px 10px;
  font-size: 13px;
  color: var(--muted, #94a3b8);
}

.mf-playlist-footer {
  padding: 8px 10px;
  border-top: 1px solid var(--border, #e2e8f0);
  font-size: 13px;
  margin-top: 4px;
}

.mf-playlist-footer a {
  color: var(--primary, #3b82f6);
  text-decoration: none;
}

/* ── Feedback section ── */
.mf-feedback-section {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 12px;
}
.mf-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.mf-feedback-textarea {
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
.mf-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.mf-feedback-actions {
  display: flex;
  gap: 6px;
}
</style>
