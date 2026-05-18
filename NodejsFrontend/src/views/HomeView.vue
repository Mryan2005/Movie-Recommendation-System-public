<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { listLatestMovies, listMovies } from '../services/authApi'
import { mapMovie } from '../utils/profileMapping'

const router = useRouter()
const homeQuery = ref('')
const loading = ref(false)
const error = ref('')

const latestMovies = ref([])
const recommendMovies = ref([])
const recommendSeries = ref([])
const recommendAnime = ref([])

const canSearch = computed(() => Boolean(homeQuery.value.trim()))

const gotoSearchPage = () => {
  const q = homeQuery.value.trim()
  router.push({ name: 'search', query: q ? { q } : {} })
}

const loadHomeData = async () => {
  loading.value = true
  error.value = ''
  try {
    const [latest, movies, series, anime] = await Promise.all([
      listLatestMovies(),
      listMovies(1, 8, { mainType: '电影' }),
      listMovies(1, 8, { mainType: '电视剧' }),
      listMovies(1, 8, { mainType: '动漫' }),
    ])
    latestMovies.value = (latest || []).map(mapMovie)
    recommendMovies.value = (movies?.items || []).map(mapMovie)
    recommendSeries.value = (series?.items || []).map(mapMovie)
    recommendAnime.value = (anime?.items || []).map(mapMovie)
  } catch (e) {
    error.value = e.message || '首页推荐加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadHomeData()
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
          <li v-for="movie in latestMovies" :key="movie.id" class="list-item">
            <RouterLink :to="`/movie/${movie.id}`" class="row latest-row">
              <div class="thumb small" :style="{ backgroundImage: `url(${movie.image})` }"></div>
              <div>
                <strong>{{ movie.title }}</strong>
                <p class="muted">{{ movie.year || '未知年份' }} · {{ movie.type || '未知类型' }}</p>
              </div>
            </RouterLink>
          </li>
        </ul>
      </div>
    </div>

    <p v-if="error && !loading" class="alert error">{{ error }}</p>

    <div class="card-grid">
      <div class="panel">
        <header><span>推荐电影</span><span class="pill-blue">{{ recommendMovies.length }}</span></header>
        <ul class="list">
          <li v-for="item in recommendMovies" :key="item.id" class="list-item">
            <RouterLink :to="`/movie/${item.id}`">{{ item.title }}</RouterLink>
          </li>
        </ul>
        <p v-if="!recommendMovies.length && !loading" class="muted">暂无推荐电影</p>
      </div>

      <div class="panel">
        <header><span>推荐电视剧</span><span class="pill-blue">{{ recommendSeries.length }}</span></header>
        <ul class="list">
          <li v-for="item in recommendSeries" :key="item.id" class="list-item">
            <RouterLink :to="`/movie/${item.id}`">{{ item.title }}</RouterLink>
          </li>
        </ul>
        <p v-if="!recommendSeries.length && !loading" class="muted">暂无推荐电视剧</p>
      </div>

      <div class="panel">
        <header><span>推荐动画</span><span class="pill-blue">{{ recommendAnime.length }}</span></header>
        <ul class="list">
          <li v-for="item in recommendAnime" :key="item.id" class="list-item">
            <RouterLink :to="`/movie/${item.id}`">{{ item.title }}</RouterLink>
          </li>
        </ul>
        <p v-if="!recommendAnime.length && !loading" class="muted">暂无推荐动画</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.latest-row {
  flex: 1;
}
</style>
