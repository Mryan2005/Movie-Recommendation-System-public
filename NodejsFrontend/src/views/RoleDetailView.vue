<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getAnimeCharacter, getUserPreferences, updateFavoriteAnimeCharacters, submitFeedback } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='22' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const role = ref(null)
const loading = ref(false)
const error = ref('')
const favoriteLoading = ref(false)
const favoriteMessage = ref('')
const favoriteError = ref('')
const isFavorited = ref(false)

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

const parseTraits = (raw) => {
  if (!raw) return []
  return raw
    .split(/[，,]/)
    .map((item) => item.trim())
    .filter(Boolean)
}

const buildRole = (data) => ({
  id: data.id,
  name: data.name,
  enName: '',
  movie: data.movieTitle || '',
  movieId: data.movieId || null,
  actor: '',
  actorId: null,
  source: data.attributes || '',
  summary: data.content || '暂无简介。',
  traits: parseTraits(data.attributes),
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
  appearance: '',
  abilities: [],
})

const fetchRole = async () => {
  const id = Number(route.params.id)
  if (!id) {
    error.value = '无效的角色编号'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const data = await getAnimeCharacter(id)
    role.value = buildRole(data)
  } catch (err) {
    error.value = err.message || '加载角色详情失败'
  } finally {
    loading.value = false
  }
}

const checkFavoriteStatus = async () => {
  if (!role.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteRoles || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(role.value.id)
  } catch (e) {
    // silently fail
  }
}

const addRoleToFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteRoles || []).map((item) => item.id).filter(Boolean)
    const ids = Array.from(new Set([...existingIds, role.value.id]))
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已添加到喜欢的角色'
  } catch (err) {
    favoriteError.value = err.message || '收藏失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const removeRoleFromFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteRoles || []).map((item) => item.id).filter(Boolean)
    const ids = existingIds.filter((id) => id !== role.value.id)
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已从喜欢的角色中移除'
  } catch (err) {
    favoriteError.value = err.message || '移除失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const comments = ref([
  { user: 'SciFiFan', rating: 5, text: '角色弧线完整，气质契合。', time: '5 小时前' },
  { user: 'MovieLover', rating: 4, text: '内心戏与动作戏结合得很好。', time: '昨天' },
])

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
  await fetchRole()
  checkFavoriteStatus()
})

onBeforeUnmount(() => {
  stopResizeListeners()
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
    <div class="detail-modal role-detail-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="rd-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="role" class="rd-inner">
        <!-- Left: image + identity -->
        <div class="rd-left">
          <div class="rd-image" :style="{ backgroundImage: `url(${role.image})` }"></div>
          <h3 class="rd-name">{{ role.name }}</h3>
          <template v-if="auth.isLoggedIn.value">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeRoleFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addRoleToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : '添加到喜欢的角色' }}
            </button>
          </template>
          <p v-if="favoriteMessage" class="alert success">{{ favoriteMessage }}</p>
          <p v-if="favoriteError" class="alert error">{{ favoriteError }}</p>
          <p v-if="role.enName" class="rd-en-name">{{ role.enName }}</p>
          <div class="rd-identity">
            <div v-if="role.movie" class="rd-id-row">
              <span class="rd-id-label">来源</span>
              <span>{{ role.movie }}</span>
            </div>
            <div v-if="role.actor" class="rd-id-row">
              <span class="rd-id-label">扮演者</span>
              <RouterLink :to="`/actor-detail/${role.actorId}`" class="rd-link">{{ role.actor }}</RouterLink>
            </div>
          </div>
          <!-- <div v-if="role.traits?.length" class="rd-trait-tags">
            <span v-for="trait in role.traits" :key="trait" class="rd-tag">{{ trait }}</span>
          </div> -->
          <div v-if="role.movieId || role.actorId" class="rd-actions">
            <RouterLink v-if="role.movieId" :to="`/movie/${role.movieId}`" class="rd-action-btn">查看电影</RouterLink>
            <RouterLink v-if="role.actorId" :to="`/actor-detail/${role.actorId}`" class="rd-action-btn">查看演员</RouterLink>
          </div>
        </div>

        <!-- Right: summary + abilities + comments -->
        <div class="rd-right">
          <div class="rd-summary-section">
            <h4 class="rd-section-head">角色简介</h4>
            <p class="rd-summary">{{ role.summary }}</p>
          </div>

          <div v-if="role.appearance" class="rd-appearance-section">
            <h4 class="rd-section-head">外貌描述</h4>
            <p class="rd-appearance">{{ role.appearance }}</p>
          </div>

          <div class="rd-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="rd-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：角色简介有误、属性信息不正确…"
                class="rd-feedback-textarea"
                rows="3"
              ></textarea>
              <div class="rd-feedback-actions">
                <button
                  class="rd-submit-btn"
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

          <div v-if="role.abilities?.length" class="rd-abilities-section">
            <h4 class="rd-section-head">能力 / 技能</h4>
            <ul class="rd-ability-list">
              <li v-for="ability in role.abilities" :key="ability" class="rd-ability-item">
                {{ ability }}
              </li>
            </ul>
          </div>

          <div class="rd-comments">
            <h4 class="rd-section-head">
              角色讨论
              <span class="rd-count-badge">{{ comments.length }}</span>
            </h4>
            <div class="rd-comment-form">
              <input v-model="newComment.user" placeholder="昵称" class="rd-input" />
              <input
                v-model.number="newComment.rating"
                type="number"
                min="1"
                max="5"
                placeholder="1-5"
                class="rd-input rd-input-sm"
              />
              <input
                v-model="newComment.text"
                placeholder="发表你的解读…"
                class="rd-input rd-input-flex"
                @keyup.enter="submitComment"
              />
              <button class="rd-submit-btn" type="button" @click="submitComment">发布</button>
            </div>
            <ul class="rd-comment-list">
              <li v-for="(c, i) in comments" :key="i" class="rd-comment-item">
                <strong>{{ c.user }}</strong>
                <span class="rd-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
                <span v-if="c.emotionTag" class="emotion-tags">
                <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
              </span>
                <span class="rd-comment-text">{{ c.text }}</span>
                <span class="rd-time">{{ c.time }}</span>
              </li>
            </ul>
          </div>
        </div>
      </div>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.detail-backdrop {
  cursor: default;
}

.role-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.rd-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.rd-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* ── Left column ── */
.rd-left {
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

.rd-image {
  width: 130px;
  height: 170px;
  border-radius: 12px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.rd-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.rd-en-name {
  margin: 0;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
  text-align: center;
}

.rd-identity {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
}

.rd-id-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
  align-items: flex-start;
}

.rd-id-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

.rd-link {
  color: #2563eb;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.rd-trait-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.rd-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.rd-actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
}

.rd-action-btn {
  display: block;
  text-align: center;
  padding: 6px 10px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.12);
  color: #1e293b;
  font-size: 12px;
  font-weight: 600;
  transition: background 0.15s ease;
}

.rd-action-btn:hover {
  background: rgba(15, 23, 42, 0.12);
}

/* ── Right column ── */
.rd-right {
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

.rd-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

.rd-summary-section,
.rd-appearance-section,
.rd-abilities-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

/* ── Feedback section ── */
.rd-feedback-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}
.rd-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.rd-feedback-textarea {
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
.rd-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.rd-feedback-actions {
  display: flex;
  gap: 6px;
}

.rd-summary,
.rd-appearance {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.72);
  white-space: pre-line;
}

.rd-ability-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.rd-ability-item {
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}

.rd-ability-item::before {
  content: '✦ ';
  color: rgba(15, 23, 42, 0.35);
  font-size: 11px;
}

/* ── Comments ── */
.rd-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.rd-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.rd-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.rd-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.rd-input-sm {
  width: 52px;
}

.rd-input-flex {
  flex: 1;
  min-width: 120px;
}

.rd-submit-btn {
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

.rd-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.rd-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rd-comment-item {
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

.rd-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.rd-comment-text {
  flex: 1;
  min-width: 0;
}

.rd-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}
</style>
