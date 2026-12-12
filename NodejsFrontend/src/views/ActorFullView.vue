<script setup>
import { ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import ContentFeedback from '../components/ContentFeedback.vue'
import { useFavorites } from '../composables/useFavorites'
import { getActor } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { buildActorWithPosters, formatFilmRole } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const actor = ref(null)
const loading = ref(true)
const error = ref('')

const {
  isFavorited, favoriteLoading, favoriteMessage,
  checkFavoriteStatus, addToFavorites, removeFromFavorites,
} = useFavorites('actor', actor, { compact: true })

const fetchActor = async () => {
  const id = Number(route.params.id)
  if (!id) { error.value = '无效的演员编号'; loading.value = false; return }
  loading.value = true
  try {
    const data = await getActor(id)
    actor.value = buildActorWithPosters(data)
    checkFavoriteStatus()
  } catch (e) { error.value = e.message || '加载失败' }
  finally { loading.value = false }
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
          <ContentFeedback class="af-feedback-section" type="actor" :item="actor" ghost />

          <div v-if="actor.films?.length" class="af-films-section">
            <h4 class="af-section-head">主要作品</h4>
            <div class="af-film-list">
              <div v-for="film in actor.films" :key="film.title" class="af-film-item" role="button" tabindex="0" @click="film.movieId && router.push(`/movie/${film.movieId}`)">
                <div class="af-film-poster" :style="{ backgroundImage: `url(${film.poster})` }"></div>
                <div class="af-film-info">
                  <strong class="af-film-title">{{ film.title }}</strong>
                  <span class="af-film-year">{{ film.year }}</span>
                  <span v-if="film.role" class="af-film-role">{{ formatFilmRole(film.role, 'compact') }}</span>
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
