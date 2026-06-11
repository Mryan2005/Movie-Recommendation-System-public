<script setup>
import { ref, onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../stores/authStore'
import { listMyComments, deleteMovieComment } from '../services/authApi'

const auth = useAuthStore()

const comments = ref([])
const loading = ref(false)
const error = ref('')

const loadComments = async () => {
  if (!auth.state.token) return
  loading.value = true
  error.value = ''
  try {
    const data = await listMyComments(auth.state.token)
    comments.value = (data || []).map((c) => ({
      id: c.id,
      movieId: c.movieId,
      movieTitle: c.movieTitle || '未知电影',
      rating: c.rating,
      text: c.content,
      time: formatTime(c.createdAt),
      likesCount: c.likesCount || 0,
      emotionTag: c.emotionTag || '',
      sentiment: c.sentiment || '',
    }))
  } catch (e) {
    error.value = e.message || '加载评论失败'
  } finally {
    loading.value = false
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

const deleteComment = async (comment) => {
  if (!auth.state.token || !confirm('确定删除该评论吗？')) return
  try {
    await deleteMovieComment(auth.state.token, comment.id)
    comments.value = comments.value.filter((c) => c.id !== comment.id)
  } catch {
    // silently fail
  }
}

onMounted(() => {
  loadComments()
})
</script>

<template>
  <div class="mr-page">
    <div class="mr-container">
      <h2 class="mr-title">我的评论</h2>
      <p v-if="loading" class="muted">加载中...</p>
      <p v-if="error" class="alert error">{{ error }}</p>
      <p v-if="!loading && !comments.length && !error" class="muted">暂无评论</p>
      <ul v-if="comments.length" class="mr-list">
        <li v-for="c in comments" :key="c.id" class="mr-item">
          <div class="mr-movie">
            <RouterLink :to="`/movie/${c.movieId}`" class="mr-movie-link">{{ c.movieTitle }}</RouterLink>
            <span class="mr-rating">{{ '★'.repeat(c.rating) }}</span>
            <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
          <span v-if="c.emotionTag" class="emotion-tags">
                <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
              </span>
          </div>
          <p class="mr-text">{{ c.text }}</p>
          <div class="mr-meta">
            <span class="mr-time">{{ c.time }}</span>
            <span class="mr-likes">❤️ {{ c.likesCount || 0 }}</span>
            <button class="mr-delete" @click="deleteComment(c)" title="删除">🗑 删除</button>
          </div>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.mr-page { min-height: 100vh; background: var(--bg, #f8fafc); padding: 24px 32px; }
.mr-container { max-width: 720px; margin: 0 auto; }
.mr-title { font-size: 24px; font-weight: 800; color: #0f172a; margin: 0 0 20px; }
.mr-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 10px; }
.mr-item { background: #fff; border: 1px solid rgba(15,23,42,0.08); border-radius: 12px; padding: 16px; }
.mr-movie { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.mr-movie-link { font-weight: 700; color: #2563eb; text-decoration: none; font-size: 15px; }
.mr-movie-link:hover { text-decoration: underline; }
.mr-rating { color: #f59e0b; font-size: 14px; }
.mr-text { margin: 0 0 8px; font-size: 14px; line-height: 1.6; color: rgba(15,23,42,0.80); white-space: pre-wrap; }
.mr-meta { display: flex; align-items: center; gap: 12px; font-size: 12px; color: rgba(15,23,42,0.45); }
.mr-delete { background: none; border: none; cursor: pointer; font-size: 12px; color: rgba(15,23,42,0.40); padding: 0; transition: color 0.15s; }
.mr-delete:hover { color: #dc2626; }
</style>
