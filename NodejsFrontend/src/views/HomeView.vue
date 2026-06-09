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
const unknownYear = '未知年份'
const fallbackMovieType = '电影'
const fallbackSeriesType = '电视剧'
const fallbackAnimeType = '动漫'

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
      listMovies(1, 8, { genreExclude: '动画' }),
      listMovies(1, 8, { genre: '动画' }),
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

    <section class="recommend-section">
      <div class="section-title">
        <div>
          <h2>影视推荐</h2>
          <p>根据类型与热度精选的影片清单</p>
        </div>
        <RouterLink class="link" :to="{ name: 'search' }">查看更多</RouterLink>
      </div>

      <div class="card-grid recommend-grid">
        <div class="panel">
          <header class="section-head">
            <span>推荐电影</span>
            <span class="pill-blue">{{ recommendMovies.length }}</span>
          </header>
          <p v-if="loading" class="muted">加载中...</p>
          <div v-else class="media-grid">
            <RouterLink v-for="item in recommendMovies" :key="item.id" :to="`/movie/${item.id}`" class="media-card">
              <div
                class="media-poster"
                role="img"
                :aria-label="item.title"
                :style="{ backgroundImage: `url(${item.image})` }"
              ></div>
              <div class="media-meta">
                <strong>{{ item.title }}</strong>
                <span class="muted">{{ item.year || unknownYear }} · {{ item.type || fallbackMovieType }}</span>
              </div>
            </RouterLink>
          </div>
          <p v-if="!recommendMovies.length && !loading" class="muted">暂无推荐电影</p>
        </div>

        <div class="panel">
          <header class="section-head">
            <span>推荐电视剧</span>
            <span class="pill-blue">{{ recommendSeries.length }}</span>
          </header>
          <p v-if="loading" class="muted">加载中...</p>
          <div v-else class="media-grid">
            <RouterLink v-for="item in recommendSeries" :key="item.id" :to="`/movie/${item.id}`" class="media-card">
              <div
                class="media-poster"
                role="img"
                :aria-label="item.title"
                :style="{ backgroundImage: `url(${item.image})` }"
              ></div>
              <div class="media-meta">
                <strong>{{ item.title }}</strong>
                <span class="muted">{{ item.year || unknownYear }} · {{ item.type || fallbackSeriesType }}</span>
              </div>
            </RouterLink>
          </div>
          <p v-if="!recommendSeries.length && !loading" class="muted">暂无推荐电视剧</p>
        </div>

        <div class="panel">
          <header class="section-head">
            <span>推荐动画</span>
            <span class="pill-blue">{{ recommendAnime.length }}</span>
          </header>
          <p v-if="loading" class="muted">加载中...</p>
          <div v-else class="media-grid">
            <RouterLink v-for="item in recommendAnime" :key="item.id" :to="`/movie/${item.id}`" class="media-card">
              <div
                class="media-poster"
                role="img"
                :aria-label="item.title"
                :style="{ backgroundImage: `url(${item.image})` }"
              ></div>
              <div class="media-meta">
                <strong>{{ item.title }}</strong>
                <span class="muted">{{ item.year || unknownYear }} · {{ item.type || fallbackAnimeType }}</span>
              </div>
            </RouterLink>
          </div>
          <p v-if="!recommendAnime.length && !loading" class="muted">暂无推荐动画</p>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.latest-row {
  flex: 1;
}
</style>
