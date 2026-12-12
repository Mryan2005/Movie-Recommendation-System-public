<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import MovieDetailModal from '../components/MovieDetailModal.vue'
import { listLatestMovies, getMovie, getRecommendations } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { mapMovie } from '../utils/profileMapping'

const router = useRouter()
const auth = useAuthStore()
const homeQuery = ref('')
const loading = ref(false)
const error = ref('')
const latestMovies = ref([])
const selectedMovieId = ref(null)
const recommendationSections = ref([
  { type: '电影', items: [] },
  { type: '电视剧', items: [] },
  { type: '动画', fallbackType: '动漫', items: [] },
])

const canSearch = computed(() => Boolean(homeQuery.value.trim()))

const gotoSearchPage = () => {
  const q = homeQuery.value.trim()
  router.push({ name: 'search', query: q ? { q } : {} })
}

/** 保持推荐顺序，忽略单部影片详情不可用的条目。 */
async function loadRecommendedMovies(recommendations) {
  const items = await Promise.all((recommendations || []).map(async (item) => {
    try {
      const movie = await getMovie(item.movie_id)
      return { ...mapMovie(movie), predictedRating: item.predicted_rating }
    } catch {
      return null
    }
  }))
  return items.filter(Boolean)
}

const loadPersonalRecs = async () => {
  const userId = auth.state.token ? auth.state.user?.id || 0 : 0
  const sections = recommendationSections.value
  const responses = await Promise.all(sections.map(({ type }) =>
    getRecommendations(userId, 8, type).catch(() => null)
  ))
  for (const [index, section] of sections.entries()) {
    section.items = await loadRecommendedMovies(responses[index]?.recommendations)
  }
}

const loadHomeData = async () => {
  loading.value = true
  error.value = ''
  try {
    const latest = await listLatestMovies()
    latestMovies.value = (latest || []).map(mapMovie)
  } catch (e) {
    error.value = e.message || '首页推荐加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadHomeData()
  loadPersonalRecs()
})
</script>

<template>
  <div class="page-stack">
    <div class="hero-card">
      <div>
        <p class="chip">AI 推荐 · 首页</p>
        <h1 class="hero-title">推荐电影、电视剧、动画</h1>
        <p class="hero-sub">首页以推荐内容为主，搜索请使用搜索页。</p>
        <div class="search-bar">
          <span class="chip">🔍</span>
          <input
            v-model.trim="homeQuery"
            placeholder="输入关键词，跳转到搜索页"
            @keyup.enter="gotoSearchPage"
          />
          <button class="primary-btn" type="button" :disabled="!canSearch" @click="gotoSearchPage">
            去搜索
          </button>
          <RouterLink class="ghost-btn" :to="{ name: 'search', query: homeQuery ? { q: homeQuery } : {} }">
            高级搜索
          </RouterLink>
        </div>
      </div>
      <div class="panel">
        <header>
          <div>最新上映 Top 3</div>
          <span class="pill">仅今年且已上映</span>
        </header>
        <p v-if="loading" class="muted">加载中...</p>
        <p v-else-if="error" class="alert error">{{ error }}</p>
        <ul v-else class="list">
          <li v-for="movie in latestMovies" :key="movie.id" class="list-item" role="button" tabindex="0" @click="selectedMovieId = movie.id">
            <div class="row latest-row">
              <div class="thumb small" :style="{ backgroundImage: `url(${movie.image})` }"></div>
              <div>
                <strong>{{ movie.title }}</strong>
                <p class="muted">{{ movie.year || '未知年份' }} · {{ movie.type || '未知类型' }}</p>
              </div>
            </div>
          </li>
        </ul>
      </div>
    </div>

    <p v-if="error && !loading" class="alert error">{{ error }}</p>

    <section class="recommend-section">
      <div class="section-title">
        <div>
          <h2>影视推荐</h2>
          <p>{{ auth.state.token ? 'AI 智能推荐，基于你的偏好与行为' : '根据类型与热度精选的影片清单' }}</p>
        </div>
        <RouterLink class="link" :to="{ name: 'search' }">查看更多</RouterLink>
      </div>

      <div class="card-grid recommend-grid">
        <div v-for="section in recommendationSections" :key="section.type" class="panel">
          <header class="section-head">
            <span>推荐{{ section.type }}</span>
            <span class="pill-blue">{{ section.items.length }}</span>
          </header>
          <p v-if="loading" class="muted">加载中...</p>
          <div v-else class="media-grid">
            <div v-for="item in section.items" :key="item.id" class="media-card" role="button" tabindex="0" @click="selectedMovieId = item.id">
              <div
                class="media-poster"
                role="img"
                :aria-label="item.title"
                :style="{ backgroundImage: `url(${item.image})` }"
              ></div>
              <div class="media-meta">
                <strong>{{ item.title }}</strong>
                <span class="muted">{{ item.year || '未知年份' }} · {{ item.type || section.fallbackType || section.type }}</span>
              </div>
            </div>
          </div>
          <p v-if="!section.items.length && !loading" class="muted">暂无推荐{{ section.type }}</p>
        </div>
      </div>
    </section>
  </div>

  <MovieDetailModal
    v-if="selectedMovieId"
    :key="selectedMovieId"
    :movie-id="selectedMovieId"
    show-movie-tags
    @close="selectedMovieId = null"
  />
</template>

<style scoped>
.latest-row {
  flex: 1;
}

.list-item[role="button"],
.media-card[role="button"] {
  cursor: pointer;
}
</style>
