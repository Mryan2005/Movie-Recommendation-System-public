<script setup>
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { getAnimeCharacter, getAnimeCharacterMovies, getUserPreferences, updateFavoriteAnimeCharacters, createCharacterComment, listCharacterComments, toggleCharacterCommentLike, deleteCharacterComment, submitFeedback } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='18' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const role = ref(null)
const movies = ref([])
const loading = ref(true)
const error = ref('')
const isFavorited = ref(false)
const favoriteLoading = ref(false)
const favoriteMessage = ref('')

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
  if (!role.value?.id || !auth.state.token) return
  feedbackLoading.value = true
  feedbackMessage.value = ''
  feedbackError.value = ''
  try {
    await submitFeedback(auth.state.token, {
      targetId: role.value.id,
      targetType: 'character',
      targetName: role.value.name,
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

const buildRole = (data) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
  source: data.attributes || '',
  summary: data.content || '暂无简介。',
  traits: (data.attributes || '').split(/[，,]/).map((t) => t.trim()).filter(Boolean),
})

const fetchRole = async () => {
  const id = Number(route.params.id)
  if (!id) { error.value = '无效的角色编号'; loading.value = false; return }
  loading.value = true
  try {
    const data = await getAnimeCharacter(id)
    role.value = buildRole(data)
    getAnimeCharacterMovies(id).then((m) => { movies.value = m || [] }).catch(() => {})
    checkFavoriteStatus()
    loadComments(id)
  } catch (e) { error.value = e.message || '加载失败' }
  finally { loading.value = false }
}

const checkFavoriteStatus = async () => {
  if (!role.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteRoles || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(role.value.id)
  } catch { /* silent */ }
}

const addToFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = Array.from(new Set([...(prefs?.favoriteRoles || []).map((i) => i.id).filter(Boolean), role.value.id]))
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已添加到喜欢的角色'
  } catch (e) { favoriteMessage.value = e.message || '操作失败' }
  finally { favoriteLoading.value = false }
}

const removeFromFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = (prefs?.favoriteRoles || []).map((i) => i.id).filter(Boolean).filter((id) => id !== role.value.id)
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已取消收藏'
  } catch (e) { favoriteMessage.value = e.message || '操作失败' }
  finally { favoriteLoading.value = false }
}

const comments = ref([])
const commentsLoading = ref(false)
const newComment = ref({ rating: 5, text: '' })
const sortMode = ref('newest')

const loadComments = async (characterId) => {
  commentsLoading.value = true
  try {
    const data = await listCharacterComments(characterId, sortMode.value, auth.state.token)
    comments.value = (data || []).map((c) => ({ id: c.id, userId: c.userId, user: c.nickname || c.username || '匿名', rating: c.rating, text: c.content, time: formatTime(c.createdAt), likesCount: c.likesCount || 0, liked: c.likedByCurrentUser || false, emotionTag: c.emotionTag || '', sentiment: c.sentiment || '' }))
  } catch { comments.value = [] } finally { commentsLoading.value = false }
}

const formatTime = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(dateStr), now = new Date(), diff = now - d
  const m = Math.floor(diff / 60000)
  if (m < 1) return '刚刚'
  if (m < 60) return `${m} 分钟前`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h} 小时前`
  const days = Math.floor(h / 24)
  if (days < 30) return `${days} 天前`
  return d.toLocaleDateString('zh-CN')
}

const submitComment = async () => {
  if (!newComment.value.text || !auth.state.token || !role.value) return
  try { await createCharacterComment(auth.state.token, role.value.id, { rating: newComment.value.rating, content: newComment.value.text }); newComment.value = { rating: 5, text: '' }; await loadComments(role.value.id) }
  catch { /* silent */ }
}

const currentUserId = computed(() => auth.state.user?.id)

const deleteComment = async (comment) => {
  if (!auth.state.token || !role.value) return
  if (!confirm('确定删除该评论吗？')) return
  try {
    await deleteCharacterComment(auth.state.token, comment.id)
    await loadComments(role.value.id)
  } catch { /* silent */ }
}

const toggleLike = async (c) => {
  if (!auth.state.token || !role.value) return
  try { await toggleCharacterCommentLike(auth.state.token, c.id); await loadComments(role.value.id) } catch { /* silent */ }
}

const setSort = (mode) => { sortMode.value = mode; if (role.value) loadComments(role.value.id) }

const goBack = () => {
  if (window.history.length > 1) router.back()
  else router.push('/')
}

onMounted(() => fetchRole())
</script>

<template>
  <div class="rf-page">
    <div class="rf-container">
      <button class="rf-back" type="button" @click="goBack">← 返回</button>
      <div v-if="loading" class="rf-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="role" class="rf-inner">
        <div class="rf-left">
          <div class="rf-photo" :style="{ backgroundImage: `url(${role.image})` }"></div>
          <h3 class="rf-name">{{ role.name }}</h3>
          <template v-if="auth.isLoggedIn.value">
            <button v-if="isFavorited" class="ghost-btn tiny danger" type="button" :disabled="favoriteLoading" @click="removeFromFavorites">{{ favoriteLoading ? '处理中...' : '取消收藏' }}</button>
            <button v-else class="ghost-btn tiny" type="button" :disabled="favoriteLoading" @click="addToFavorites">{{ favoriteLoading ? '添加中...' : '添加到喜欢的角色' }}</button>
            <p v-if="favoriteMessage" class="alert success" style="margin-top:4px;">{{ favoriteMessage }}</p>
          </template>
          <div v-if="movies.length" class="rf-source">
            <span class="rf-source-label">来源</span>
            <template v-for="(m, i) in movies" :key="m.id">
              <RouterLink :to="`/movie/${m.id}`" class="rf-source-link">{{ m.title }}</RouterLink>
            </template>
          </div>
        </div>
        <div class="rf-right">
          <div class="rf-section">
            <h4 class="rf-section-head">角色属性</h4>
            <p class="rf-text">{{ role.source || '暂无' }}</p>
          </div>
          <div class="rf-section">
            <h4 class="rf-section-head">角色简介</h4>
            <p class="rf-text">{{ role.summary }}</p>
          </div>
          <div class="rf-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="rf-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：角色简介有误、属性信息不正确…"
                class="rf-feedback-textarea"
                rows="3"
              ></textarea>
              <div class="rf-feedback-actions">
                <button
                  class="rf-submit-btn"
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

          <div class="rf-comments">
          <h4 class="rf-section-head">观众评论 <span class="rf-count-badge">{{ comments.length }}</span>
            <span class="rf-sort-tabs">
              <button :class="['rf-sort-tab', { active: sortMode === 'newest' }]" @click="setSort('newest')">最新</button>
              <button :class="['rf-sort-tab', { active: sortMode === 'hottest' }]" @click="setSort('hottest')">最热</button>
            </span>
          </h4>
          <div v-if="auth.isLoggedIn.value" class="rf-comment-form">
            <input v-model.number="newComment.rating" type="number" min="1" max="5" placeholder="1-5" class="rf-input rf-input-sm" />
            <input v-model="newComment.text" placeholder="写下你的想法…" class="rf-input rf-input-flex" @keyup.enter="submitComment" />
            <button class="rf-submit-btn" type="button" @click="submitComment">发布</button>
          </div>
          <p v-else class="muted" style="margin-bottom:10px;"><RouterLink to="/login">登录</RouterLink> 后即可发表评论</p>
          <ul class="rf-comment-list">
            <li v-for="(c, i) in comments" :key="i" class="rf-comment-item">
              <RouterLink v-if="c.userId" :to="`/users/${c.userId}`" class="rf-comment-user"><strong>{{ c.user }}</strong></RouterLink>
              <strong v-else>{{ c.user }}</strong>
              <span class="rf-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
              <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
              <span v-if="c.emotionTag" class="emotion-tags">
                <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
              </span>
              <span class="rf-comment-text">{{ c.text }}</span>
              <button class="rf-like-btn" :class="{ liked: c.liked }" @click="toggleLike(c)">{{ c.liked ? '❤️' : '🤍' }} {{ c.likesCount || '' }}</button>
              <button v-if="currentUserId === c.userId" class="rf-delete-btn" @click="deleteComment(c)" title="删除评论">🗑</button>
              <span class="rf-time">{{ c.time }}</span>
            </li>
          </ul>
        </div>
      </div>
    </div>
  </div>
</div>
</template>

<style scoped>
.rf-page { min-height: 100vh; background: var(--bg, #f8fafc); padding: 24px 32px; }
.rf-container { max-width: 860px; margin: 0 auto; }
.rf-back { background: none; border: none; font-size: 14px; color: rgba(15,23,42,0.55); cursor: pointer; padding: 0; margin-bottom: 20px; transition: color 0.15s; }
.rf-back:hover { color: #0f172a; }
.rf-loading { padding: 16px 0; font-weight: 600; color: rgba(15,23,42,0.7); }
.rf-inner { display: flex; gap: 32px; }
.rf-left { width: 200px; flex-shrink: 0; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.rf-photo { width: 160px; height: 210px; border-radius: 12px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); border: 2px solid rgba(15,23,42,0.12); }
.rf-name { margin: 0; font-size: 22px; font-weight: 800; color: #0f172a; text-align: center; }
.rf-source { width: 100%; border-top: 1px solid rgba(15,23,42,0.10); padding-top: 8px; font-size: 12px; color: rgba(15,23,42,0.60); display: flex; flex-wrap: wrap; gap: 4px; justify-content: center; }
.rf-source-label { color: rgba(15,23,42,0.40); flex-shrink: 0; }
.rf-source-link { color: #2563eb; text-decoration: underline; text-underline-offset: 2px; }
.rf-right { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 20px; }
.rf-section { border-bottom: 1px solid rgba(15,23,42,0.10); padding-bottom: 16px; }
.rf-section-head { margin: 0 0 10px; font-size: 16px; font-weight: 700; color: #0f172a; }
.rf-text { margin: 0; font-size: 14px; line-height: 1.7; color: rgba(15,23,42,0.72); white-space: pre-wrap; }
.rf-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.rf-tag { padding: 4px 12px; border-radius: 999px; background: rgba(15,23,42,0.06); border: 1px solid rgba(15,23,42,0.10); font-size: 13px; color: #334155; }

/* ── Comments ── */
/* ── Feedback section ── */
.rf-feedback-section {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 16px;
  margin-top: 4px;
}
.rf-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.rf-feedback-textarea {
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
.rf-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.rf-feedback-actions {
  display: flex;
  gap: 6px;
}
.rf-submit-btn {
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
.rf-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.rf-comments { margin-top: 4px; padding-top: 16px; }
.rf-section-head { margin: 0 0 10px; font-size: 16px; font-weight: 700; color: #0f172a; display: flex; align-items: center; gap: 8px; }
.rf-count-badge { background: rgba(15,23,42,0.08); border-radius: 999px; padding: 1px 8px; font-size: 12px; font-weight: 600; color: #334155; }
.rf-sort-tabs { display: flex; gap: 2px; margin-left: auto; }
.rf-sort-tab { padding: 2px 10px; border-radius: 999px; border: 1px solid rgba(15,23,42,0.12); background: transparent; color: rgba(15,23,42,0.55); font-size: 12px; cursor: pointer; }
.rf-sort-tab.active { background: rgba(15,23,42,0.08); color: #0f172a; font-weight: 600; }
.rf-comment-form { display: flex; gap: 6px; margin-bottom: 10px; flex-wrap: wrap; }
.rf-input { padding: 6px 10px; border-radius: 8px; border: 1px solid rgba(15,23,42,0.15); background: rgba(15,23,42,0.04); color: #1e293b; font-size: 13px; outline: none; }
.rf-input-sm { width: 52px; }
.rf-input-flex { flex: 1; min-width: 120px; }
.rf-submit-btn { padding: 6px 14px; border-radius: 8px; border: 1px solid rgba(15,23,42,0.14); background: rgba(15,23,42,0.08); color: #1e293b; font-weight: 700; font-size: 13px; cursor: pointer; }
.rf-comment-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 8px; }
.rf-comment-item { background: rgba(15,23,42,0.04); border-radius: 8px; padding: 8px 10px; font-size: 13px; color: rgba(15,23,42,0.80); display: flex; flex-wrap: wrap; gap: 6px; align-items: center; }
.rf-comment-user { color: inherit; text-decoration: none; }
.rf-comment-user:hover { color: #2563eb; text-decoration: underline; }
.rf-star-rating { color: #f59e0b; font-size: 12px; }
.rf-comment-text { flex: 1; min-width: 0; }
.rf-like-btn { background: none; border: none; cursor: pointer; font-size: 13px; opacity: 0.7; }
.rf-like-btn:hover { opacity: 1; }
.rf-like-btn.liked { opacity: 1; }
.rf-delete-btn { background: none; border: none; cursor: pointer; font-size: 12px; opacity: 0.4; padding: 0 4px; }
.rf-delete-btn:hover { opacity: 1; }
.rf-time { font-size: 11px; color: rgba(15,23,42,0.38); white-space: nowrap; }
</style>
