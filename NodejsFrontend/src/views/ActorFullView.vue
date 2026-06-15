<script setup>
import { ref, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { getActor, getUserPreferences, updateFavoriteActors, submitFeedback } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='18' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const actor = ref(null)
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
  films: (data.filmList || []).map((f) => ({
    movieId: f.movieId,
    title: f.title,
    year: f.year || '',
    role: f.role || '',
    poster: f.posterImageUrl ? proxyImage(f.posterImageUrl) : createThumb(f.title, '#1e3a8a'),
  })),
})

const fetchActor = async () => {
  const id = Number(route.params.id)
  if (!id) { error.value = '无效的演员编号'; loading.value = false; return }
  loading.value = true
  try {
    const data = await getActor(id)
    actor.value = buildActor(data)
    checkFavoriteStatus()
  } catch (e) { error.value = e.message || '加载失败' }
  finally { loading.value = false }
}

const checkFavoriteStatus = async () => {
  if (!actor.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteActors || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(actor.value.id)
  } catch { /* silently fail */ }
}

const addToFavorites = async () => {
  if (!actor.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = Array.from(new Set([...(prefs?.favoriteActors || []).map((i) => i.id).filter(Boolean), actor.value.id]))
    await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已添加到喜欢的演员'
  } catch (e) { favoriteMessage.value = e.message || '收藏失败' }
  finally { favoriteLoading.value = false }
}

const removeFromFavorites = async () => {
  if (!actor.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = (prefs?.favoriteActors || []).map((i) => i.id).filter(Boolean).filter((id) => id !== actor.value.id)
    await updateFavoriteActors(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已取消收藏'
  } catch (e) { favoriteMessage.value = e.message || '操作失败' }
  finally { favoriteLoading.value = false }
}

const goBack = () => {
  if (window.history.length > 1) router.back()
  else router.push('/')
}

onMounted(() => fetchActor())
</script>

<template>
  <div class="af-page">
    <div class="af-container">
      <button class="af-back" type="button" @click="goBack">← 返回</button>
      <div v-if="loading" class="af-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="actor" class="af-inner">
        <div class="af-left">
          <div class="af-photo" :style="{ backgroundImage: `url(${actor.image})` }"></div>
          <h3 class="af-name">{{ actor.name }}</h3>
          <template v-if="auth.isLoggedIn.value">
            <button v-if="isFavorited" class="ghost-btn tiny danger" type="button" :disabled="favoriteLoading" @click="removeFromFavorites">{{ favoriteLoading ? '处理中...' : '取消收藏' }}</button>
            <button v-else class="ghost-btn tiny" type="button" :disabled="favoriteLoading" @click="addToFavorites">{{ favoriteLoading ? '添加中...' : '添加到喜欢的演员' }}</button>
            <p v-if="favoriteMessage" class="alert success" style="margin-top:4px;">{{ favoriteMessage }}</p>
          </template>
        </div>
        <div class="af-right">
          <div class="af-bio-section">
            <h4 class="af-section-head">简介</h4>
            <p class="af-bio">{{ actor.bio }}</p>
          </div>
          <div class="af-feedback-section">
            <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
              {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
            </button>
            <div v-if="showFeedbackForm" class="af-feedback-form">
              <textarea
                v-model="feedbackContent"
                placeholder="请描述内容中的错误，例如：简介信息有误、作品列表不完整…"
                class="af-feedback-textarea"
                rows="3"
              ></textarea>
              <div class="af-feedback-actions">
                <button
                  class="ghost-btn tiny"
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

          <div v-if="actor.films?.length" class="af-films-section">
            <h4 class="af-section-head">主要作品</h4>
            <div class="af-film-list">
              <div v-for="film in actor.films" :key="film.title" class="af-film-item" role="button" tabindex="0" @click="film.movieId && router.push(`/movie/${film.movieId}`)">
                <div class="af-film-poster" :style="{ backgroundImage: `url(${film.poster})` }"></div>
                <div class="af-film-info">
                  <strong class="af-film-title">{{ film.title }}</strong>
                  <span class="af-film-year">{{ film.year }}</span>
                  <span v-if="film.role" class="af-film-role">{{ film.role === '演员' || film.role === '配音' || film.role === '导演' ? film.role : `饰 ${film.role}` }}</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.af-page { min-height: 100vh; background: var(--bg, #f8fafc); padding: 24px 32px; }
.af-container { max-width: 860px; margin: 0 auto; }
.af-back { background: none; border: none; font-size: 14px; color: rgba(15,23,42,0.55); cursor: pointer; padding: 0; margin-bottom: 20px; transition: color 0.15s; }
.af-back:hover { color: #0f172a; }
.af-loading { padding: 16px 0; font-weight: 600; color: rgba(15,23,42,0.7); }
.af-inner { display: flex; gap: 32px; }
.af-left { width: 200px; flex-shrink: 0; display: flex; flex-direction: column; align-items: center; gap: 12px; }
.af-photo { width: 160px; height: 210px; border-radius: 12px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); border: 2px solid rgba(15,23,42,0.12); }
.af-name { margin: 0; font-size: 22px; font-weight: 800; color: #0f172a; text-align: center; }
.af-right { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 20px; }
.af-section-head { margin: 0 0 10px; font-size: 16px; font-weight: 700; color: #0f172a; }
.af-bio-section { border-bottom: 1px solid rgba(15,23,42,0.10); padding-bottom: 16px; }

/* ── Feedback section ── */
.af-feedback-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 16px;
  margin-top: 12px;
}
.af-feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.af-feedback-textarea {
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
.af-feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.af-feedback-actions {
  display: flex;
  gap: 6px;
}
.af-bio { margin: 0; font-size: 14px; line-height: 1.7; color: rgba(15,23,42,0.72); white-space: pre-wrap; }
.af-films-section { padding-top: 4px; }
.af-film-list { display: flex; flex-wrap: wrap; gap: 12px; }
.af-film-item { display: flex; gap: 10px; background: #fff; border: 1px solid rgba(15,23,42,0.08); border-radius: 10px; padding: 10px; width: 240px; cursor: pointer; transition: box-shadow 0.15s; }
.af-film-item:hover { box-shadow: 0 2px 8px rgba(15,23,42,0.08); }
.af-film-poster { width: 48px; height: 68px; border-radius: 6px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); flex-shrink: 0; }
.af-film-info { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.af-film-title { font-size: 14px; color: #1e293b; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.af-film-year { font-size: 12px; color: rgba(15,23,42,0.45); }
.af-film-role { font-size: 12px; color: rgba(15,23,42,0.50); }
</style>
