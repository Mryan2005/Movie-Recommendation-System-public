<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getActor, getUserPreferences, updateFavoriteActors, submitFeedback } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const props = defineProps({
  actor: {
    type: Object,
    default: null,
  },
  inline: {
    type: Boolean,
    default: false,
  },
})
const emit = defineEmits(['close'])
const modalRef = ref(null)
const closeBtnRef = ref(null)

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='18' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const actor = ref(props.actor)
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
  if (!actor.value?.id || !auth.state.token) return
  feedbackLoading.value = true
  feedbackMessage.value = ''
  feedbackError.value = ''
  try {
    await submitFeedback(auth.state.token, {
      targetId: actor.value.id,
      targetType: 'actor',
      targetName: actor.value.name,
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

const buildActor = (data) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
  bio: data.introduction || '暂无简介。',
  enName: '',
  nationality: '',
  birthdate: '',
  birthplace: '',
  occupation: '',
  highlights: [],
  films: (data.filmList || []).map((f) => ({
    movieId: f.movieId,
    title: f.title,
    year: f.year || '',
    role: f.role || '',
  })),
})

const fetchActor = async () => {
  if (props.inline) return
  const id = Number(route.params.id)
  if (!id) {
    error.value = '无效的演员编号'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const data = await getActor(id)
    actor.value = buildActor(data)
  } catch (err) {
    error.value = err.message || '加载演员详情失败'
  } finally {
    loading.value = false
  }
}

const checkFavoriteStatus = async () => {
  if (!actor.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteActors || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(actor.value.id)
  } catch (e) {
    // silently fail
  }
}

const addActorToFavorites = async () => {
  if (!actor.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteActors || []).map((item) => item.id).filter(Boolean)
    const ids = Array.from(new Set([...existingIds, actor.value.id]))
    await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已添加到喜欢的演员'
  } catch (err) {
    favoriteError.value = err.message || '收藏失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const removeActorFromFavorites = async () => {
  if (!actor.value?.id) return
  if (!auth.state.token) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  favoriteError.value = ''
  favoriteMessage.value = ''
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteActors || []).map((item) => item.id).filter(Boolean)
    const ids = existingIds.filter((id) => id !== actor.value.id)
    await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已从喜欢的演员中移除'
  } catch (err) {
    favoriteError.value = err.message || '移除失败，请稍后重试'
  } finally {
    favoriteLoading.value = false
  }
}

const comments = ref([
  { user: 'Echo', rating: 5, text: '在沙丘中的成长线非常打动我。', time: '2 小时前' },
  { user: 'Nova', rating: 4, text: '旺卡的表演很灵动，期待更多作品。', time: '昨天' },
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
  await fetchActor()
  focusModal()
  checkFavoriteStatus()
})

onBeforeUnmount(() => {
  stopResizeListeners()
  if (feedbackTimeout.value) clearTimeout(feedbackTimeout.value)
})

const close = () => {
  if (props.inline) {
    emit('close')
    return
  }
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/')
}

const handleKeydown = (event) => {
  if (!props.inline || event.key !== 'Tab') return
  const focusable = modalRef.value?.querySelectorAll(
    'button, [href], input, textarea, select, [tabindex]:not([tabindex="-1"])'
  )
  if (!focusable || focusable.length === 0) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  if (event.shiftKey) {
    if (document.activeElement === first) {
      event.preventDefault()
      last.focus()
    }
  } else if (document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

const focusModal = () => {
  if (!props.inline) return
  nextTick(() => {
    closeBtnRef.value?.focus?.()
  })
}

watch(
  () => props.actor,
  (val) => {
    if (val) actor.value = val
    if (props.inline) focusModal()
  }
)
</script>


<template>
  <div class="detail-backdrop">
    <div ref="modalRef" class="detail-modal actor-detail-modal" :style="modalStyle" @keydown="handleKeydown">
      <button ref="closeBtnRef" class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="ad-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="actor" class="ad-inner">
        <!-- Left: photo + basic info -->
        <div class="ad-left">
          <div class="ad-photo" :style="{ backgroundImage: `url(${actor.image})` }"></div>
          <h3 class="ad-name">{{ actor.name }}</h3>
          <template v-if="auth.isLoggedIn.value">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeActorFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addActorToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : '添加到喜欢的演员' }}
            </button>
          </template>
          <p v-if="favoriteMessage" class="alert success">{{ favoriteMessage }}</p>
          <p v-if="favoriteError" class="alert error">{{ favoriteError }}</p>
          <p v-if="actor.enName" class="ad-en-name">{{ actor.enName }}</p>
          <div v-if="actor.nationality || actor.birthdate || actor.birthplace || actor.occupation" class="ad-info-list">
            <div v-if="actor.nationality" class="ad-info-row">
              <span class="ad-info-label">国籍</span>
              <span>{{ actor.nationality }}</span>
            </div>
            <div v-if="actor.birthdate" class="ad-info-row">
              <span class="ad-info-label">生日</span>
              <span>{{ actor.birthdate }}</span>
            </div>
            <div v-if="actor.birthplace" class="ad-info-row">
              <span class="ad-info-label">出生地</span>
              <span>{{ actor.birthplace }}</span>
            </div>
            <div v-if="actor.occupation" class="ad-info-row">
              <span class="ad-info-label">职业</span>
              <span>{{ actor.occupation }}</span>
            </div>
          </div>
          <div v-if="actor.highlights?.length" class="ad-tags">
            <span v-for="tag in actor.highlights" :key="tag" class="ad-tag">{{ tag }}</span>
          </div>
        </div>

        <!-- Right: bio + filmography + comments -->
        <div class="ad-right">
          <div class="ad-bio-section">
            <h4 class="ad-section-head">简介</h4>
            <p class="ad-bio">{{ actor.bio || '暂无简介。' }}</p>
          </div>

          <div class="ad-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="ad-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：简介信息有误、作品列表不完整…"
                class="ad-feedback-textarea"
                rows="3"
              ></textarea>
              <div class="ad-feedback-actions">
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

          <div class="ad-films-section">
            <h4 class="ad-section-head">主要作品</h4>
            <ul v-if="actor.films?.length" class="ad-film-list">
              <li v-for="film in actor.films" :key="film.title" class="ad-film-item">
                <span class="ad-film-year">{{ film.year }}</span>
                <RouterLink v-if="film.movieId" :to="`/movie/${film.movieId}`" class="ad-film-title">{{ film.title }}</RouterLink>
                <span v-else class="ad-film-title">{{ film.title }}</span>
                <span v-if="film.role" class="ad-film-role">{{ ['配音','导演','演员','编剧','自己','制片人','编剧','摄影','剪辑','音乐','作曲','监制','摄影指导','原著作者','联合执导','总导演','联合导演','演出','Co-director'].includes(film.role) ? film.role : `饰 ${film.role}` }}</span>
              </li>
            </ul>
            <p v-else class="muted">暂无作品信息</p>
          </div>

          <div class="ad-comments">
            <h4 class="ad-section-head">
              评论与评分
              <span class="ad-count-badge">{{ comments.length }}</span>
            </h4>
            <div class="ad-comment-form">
              <input v-model="newComment.user" placeholder="昵称" class="ad-input" />
              <input
                v-model.number="newComment.rating"
                type="number"
                min="1"
                max="5"
                placeholder="1-5"
                class="ad-input ad-input-sm"
              />
              <input
                v-model="newComment.text"
                placeholder="写下你对演员的看法…"
                class="ad-input ad-input-flex"
                @keyup.enter="submitComment"
              />
              <button class="ad-submit-btn" type="button" @click="submitComment">发布</button>
            </div>
            <ul class="ad-comment-list">
              <li v-for="(c, i) in comments" :key="i" class="ad-comment-item">
                <strong>{{ c.user }}</strong>
                <span class="ad-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                <span class="ad-comment-text">{{ c.text }}</span>
                <span class="ad-time">{{ c.time }}</span>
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

/* ── Left column ── */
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

.ad-en-name {
  margin: 0;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
  text-align: center;
}

.ad-info-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 4px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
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

/* ── Right column ── */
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

/* ── Feedback section ── */
.ad-feedback-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}
.ad-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.ad-feedback-textarea {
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
.ad-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.ad-feedback-actions {
  display: flex;
  gap: 6px;
}

.ad-bio {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.72);
}

/* ── Films ── */
.ad-films-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.ad-film-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.ad-film-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}

.ad-film-year {
  color: rgba(15, 23, 42, 0.45);
  font-size: 12px;
  min-width: 36px;
}

.ad-film-title {
  font-weight: 600;
  flex: 1;
  color: #1e293b;
  text-decoration: none;
}
a.ad-film-title:hover {
  color: #2563eb;
  text-decoration: underline;
}

.ad-film-role {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
}

/* ── Comments ── */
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
</style>
