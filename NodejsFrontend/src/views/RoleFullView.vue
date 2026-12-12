<script setup>
import { ref, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import ContentFeedback from '../components/ContentFeedback.vue'
import { useComments } from '../composables/useComments'
import { useFavorites } from '../composables/useFavorites'
import { getAnimeCharacter, getAnimeCharacterMovies } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { parseTraits, proxyImage } from '../utils/profileMapping'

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

const {
  isFavorited, favoriteLoading, favoriteMessage,
  checkFavoriteStatus, addToFavorites, removeFromFavorites,
} = useFavorites('role', role, { compact: true })

const {
  comments, commentError, newComment, sortMode, currentUserId,
  loadComments, setSort, submitComment, toggleLike, deleteComment,
} = useComments('character', () => role.value?.id)

const buildRole = (data) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
  source: data.attributes || '',
  summary: data.content || '暂无简介。',
  traits: parseTraits(data.attributes),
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
    loadComments()
  } catch (e) { error.value = e.message || '加载失败' }
  finally { loading.value = false }
}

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
          <ContentFeedback class="rf-feedback-section" type="role" :item="role" />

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
          <p v-if="commentError" class="alert error">{{ commentError }}</p>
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
