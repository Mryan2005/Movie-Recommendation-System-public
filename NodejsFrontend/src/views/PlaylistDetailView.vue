<script setup>
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { listMovieListItems, deleteMovieList, deleteMovieListItem, getMovie, createMovieComment, listMovieComments, toggleCommentLike, deleteMovieComment } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { mapMovie, proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const playlist = ref(null)
const loading = ref(false)
const error = ref('')
const actionLoading = ref(false)
const actionMessage = ref('')
const searchQuery = ref('')

// ── Movie detail modal ──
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

const openMovieDetail = (movie) => {
  if (!movie?.id) return
  detailMovie.value = null
  detailMovieLoading.value = true
  getMovie(movie.id).then((data) => {
    detailMovie.value = buildMovieDetail(data)
    loadComments(movie.id)
  }).catch(() => {
    detailMovie.value = null
  }).finally(() => {
    detailMovieLoading.value = false
  })
}

const closeMovieDetail = () => {
  detailMovie.value = null
  detailMovieLoading.value = false
}

// ── Comments ──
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
  if (detailMovie.value) loadComments(detailMovie.value.id)
}

const toggleLike = async (comment) => {
  if (!auth.state.token || !detailMovie.value) return
  try {
    await toggleCommentLike(auth.state.token, comment.id)
    await loadComments(detailMovie.value.id)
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
    await createMovieComment(auth.state.token, detailMovie.value.id, {
      rating: newComment.value.rating,
      content: newComment.value.text,
    })
    newComment.value = { rating: 5, text: '' }
    await loadComments(detailMovie.value.id)
  } catch {
    // silently fail
  }
}

const loadPlaylist = async () => {
  const id = Number(route.params.id)
  if (!id || !auth.state.token) {
    error.value = '无效的片单编号'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const response = await listMovieListItems(auth.state.token, auth.state.tokenType)
    const found = (response || []).find((list) => list.id === id)
    if (!found) {
      error.value = '片单不存在'
      return
    }
    playlist.value = {
      id: found.id,
      name: found.name || '',
      items: (found.items || [])
        .filter((item) => item?.movie)
        .map((item) => ({
          id: item.id,
          listId: item.listId,
          note: item.note || '',
          movie: mapMovie(item.movie),
        })),
    }
  } catch (e) {
    error.value = e.message || '加载片单失败'
  } finally {
    loading.value = false
  }
}

const removeItem = async (itemId) => {
  if (!auth.state.token) return
  actionLoading.value = true
  actionMessage.value = ''
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    if (playlist.value) {
      playlist.value.items = playlist.value.items.filter((item) => item.id !== itemId)
    }
    actionMessage.value = '已移除'
  } catch (e) {
    actionMessage.value = e.message || '移除失败'
  } finally {
    actionLoading.value = false
  }
}

const removePlaylist = async () => {
  if (!auth.state.token || !playlist.value) return
  actionLoading.value = true
  actionMessage.value = ''
  try {
    await deleteMovieList(auth.state.token, playlist.value.id, auth.state.tokenType)
    goBack()
  } catch (e) {
    actionMessage.value = e.message || '删除失败'
  } finally {
    actionLoading.value = false
  }
}

const goBack = () => {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/movie-list')
  }
}

const filteredItems = computed(() => {
  if (!playlist.value) return []
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return playlist.value.items
  return playlist.value.items.filter((item) => {
    const text = [item.movie.title, item.movie.genre, item.movie.language, item.movie.type, item.note]
      .filter(Boolean).join(' ').toLowerCase()
    return text.includes(q)
  })
})

onMounted(async () => {
  await loadPlaylist()
})
</script>


<template>
  <div class="pd-page">
    <div class="pd-container">
      <button class="pd-back" type="button" @click="goBack">← 返回</button>

      <div v-if="loading" class="pd-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="playlist">
        <div class="pd-header">
          <h2 class="pd-title">{{ playlist.name }}</h2>
          <span class="pill-blue">{{ playlist.items.length }} 部</span>
          <button
            class="ghost-btn tiny danger"
            type="button"
            :disabled="actionLoading"
            @click="removePlaylist"
          >
            {{ actionLoading ? '处理中...' : '删除片单' }}
          </button>
        </div>

        <div class="pd-search">
          <input
            v-model="searchQuery"
            type="search"
            placeholder="搜索片名、题材、语种或备注..."
            aria-label="搜索片单"
          />
        </div>

        <p v-if="actionMessage" class="alert" :class="actionMessage === '已移除' ? 'success' : 'error'">
          {{ actionMessage }}
        </p>

        <ul v-if="filteredItems.length" class="pd-list">
          <li v-for="item in filteredItems" :key="item.id" class="pd-item">
            <div class="pd-item-link" role="button" tabindex="0" @click="openMovieDetail(item.movie)">
              <div class="pd-poster" :style="{ backgroundImage: `url(${item.movie.image})` }"></div>
              <div class="pd-info">
                <strong class="pd-movie-title">{{ item.movie.title }}</strong>
                <span class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</span>
                <span v-if="item.note" class="pd-note">{{ item.note }}</span>
              </div>
            </div>
            <button
              class="ghost-btn tiny danger"
              type="button"
              :disabled="actionLoading"
              @click="removeItem(item.id)"
            >
              移除
            </button>
          </li>
        </ul>

        <p v-if="!filteredItems.length" class="muted" style="text-align:center; padding:20px;">
          {{ searchQuery ? '没有匹配的影视' : '该片单暂无影视' }}
        </p>
      </div>
      <p v-else class="muted">暂无片单数据</p>
    </div>
  </div>

  <div v-if="detailMovie || detailMovieLoading" class="detail-backdrop movie-overlay" @click.self="closeMovieDetail">
    <div class="detail-modal actor-detail-modal">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeMovieDetail">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="detailMovieLoading" class="ad-loading">加载中...</div>
      <div v-else-if="detailMovie" class="ad-inner">
        <div class="ad-left">
          <div class="ad-photo" :style="{ backgroundImage: `url(${detailMovie.image})` }"></div>
          <h3 class="ad-name">{{ detailMovie.title }}</h3>
          <RouterLink :to="`/movie-detail/${detailMovie.id}`" class="ad-fullpage-link" title="在独立页面查看">在页面中查看</RouterLink>
          <div v-if="detailMovie.genres.length" class="ad-tags">
            <span v-for="g in detailMovie.genres" :key="g" class="ad-tag">{{ g }}</span>
          </div>
        </div>
        <div class="ad-right">
          <div v-if="detailMovie.originalTitle || detailMovie.year || detailMovie.duration || detailMovie.country || detailMovie.language" class="ad-bio-section">
            <div class="ad-info-list">
              <div v-if="detailMovie.originalTitle" class="ad-info-row">
                <span class="ad-info-label">原名</span>
                <span>{{ detailMovie.originalTitle }}</span>
              </div>
              <div v-if="detailMovie.year" class="ad-info-row">
                <span class="ad-info-label">年份</span>
                <span>{{ detailMovie.year }}</span>
              </div>
              <div v-if="detailMovie.duration" class="ad-info-row">
                <span class="ad-info-label">时长</span>
                <span>{{ detailMovie.duration }}</span>
              </div>
              <div v-if="detailMovie.country" class="ad-info-row">
                <span class="ad-info-label">地区</span>
                <span>{{ detailMovie.country }}</span>
              </div>
              <div v-if="detailMovie.language" class="ad-info-row">
                <span class="ad-info-label">语言</span>
                <span>{{ detailMovie.language }}</span>
              </div>
              <div v-if="detailMovie.director" class="ad-info-row">
                <span class="ad-info-label">导演</span>
                <span>{{ detailMovie.director }}</span>
              </div>
            </div>
          </div>
          <div class="ad-bio-section">
            <h4 class="ad-section-head">剧情简介</h4>
            <p class="ad-bio">{{ detailMovie.summary }}</p>
          </div>
          <div v-if="detailMovie.cast?.length" class="ad-films-section">
            <h4 class="ad-section-head">主演</h4>
            <div class="ad-cast-list">
              <div v-for="actor in detailMovie.cast" :key="actor.name" class="ad-cast-item">
                <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="ad-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></RouterLink>
                <div v-else class="ad-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></div>
                <div class="ad-cast-name">{{ actor.name }}</div>
                <div class="ad-cast-role">{{ actor.role }}</div>
              </div>
            </div>
          </div>
          <div class="ad-comments">
            <h4 class="ad-section-head">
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
      <p v-else class="ad-loading">暂无电影详情</p>
    </div>
  </div>
</template>

<style scoped>
.pd-page {
  min-height: 100vh;
  background: var(--bg, #f8fafc);
  padding: 24px 32px;
}

.pd-container {
  max-width: 800px;
  margin: 0 auto;
}

.pd-back {
  background: none;
  border: none;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.55);
  cursor: pointer;
  padding: 0;
  margin-bottom: 20px;
  transition: color 0.15s;
}

.pd-back:hover {
  color: #0f172a;
}

.pd-loading {
  padding: 16px 0;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.pd-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  margin-bottom: 12px;
}

.pd-title {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  color: #0f172a;
  flex: 1;
}

.pd-search {
  margin-bottom: 12px;
}

.pd-search input {
  width: 100%;
  padding: 8px 14px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  box-sizing: border-box;
}

.pd-search input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.pd-list {
  padding: 0;
  margin: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.pd-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 10px;
  padding: 12px;
  transition: background 0.15s ease;
}

.pd-item:hover {
  background: rgba(15, 23, 42, 0.07);
}

.pd-item-link {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
  color: inherit;
  cursor: pointer;
}

.pd-poster {
  width: 64px;
  height: 90px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.pd-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.pd-movie-title {
  font-size: 15px;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pd-note {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.55);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ── Movie detail overlay ── */
.movie-overlay {
  z-index: 1000;
}

.actor-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.ad-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.ad-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.ad-left {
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

.ad-photo {
  width: 130px;
  height: 170px;
  border-radius: 12px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.ad-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.ad-fullpage-link {
  font-size: 12px;
  color: #2563eb;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.ad-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.ad-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.ad-right {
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

.ad-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

.ad-bio-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.ad-bio {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.72);
  white-space: pre-wrap;
}

.ad-info-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.ad-info-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
}

.ad-info-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

/* ── Cast ── */
.ad-films-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.ad-cast-list {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.ad-cast-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 68px;
  text-align: center;
}

.ad-cast-thumb {
  width: 52px;
  height: 52px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  display: block;
}

.ad-cast-name {
  font-size: 11px;
  font-weight: 600;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 68px;
}

.ad-cast-role {
  font-size: 10px;
  color: rgba(15, 23, 42, 0.50);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 68px;
}

/* ── Comments ── */
.ad-comments {
  padding-top: 10px;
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
</style>
