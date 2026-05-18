<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { listActors, listAnimeCharacters, listLatestMovies, listMovies, listUsers } from '../services/authApi'
import { mapActor, mapCharacter, mapMovie } from '../utils/profileMapping'

const router = useRouter()
const homeQuery = ref('')
const searching = ref(false)
const searchError = ref('')
const hasSearched = ref(false)

const movieResults = ref([])
const characterResults = ref([])
const actorResults = ref([])
const userResults = ref([])

const latestMovies = ref([])
const latestLoading = ref(false)
const latestError = ref('')

const canSearch = computed(() => Boolean(homeQuery.value.trim()))

const doSearch = async () => {
  const keyword = homeQuery.value.trim()
  if (!keyword) return
  hasSearched.value = true
  searchError.value = ''
  searching.value = true
  try {
    const [moviesPage, charactersPage, actorsPage, usersPage] = await Promise.all([
      listMovies(1, 5, { keyword }),
      listAnimeCharacters(1, 5, keyword),
      listActors(1, 5, keyword),
      listUsers(1, 5, { keyword }),
    ])
    movieResults.value = (moviesPage?.items || []).map(mapMovie)
    characterResults.value = (charactersPage?.items || []).map(mapCharacter)
    actorResults.value = (actorsPage?.items || []).map(mapActor)
    userResults.value = usersPage?.items || []
  } catch (error) {
    searchError.value = error.message || '搜索失败，请稍后重试'
  } finally {
    searching.value = false
  }
}

const gotoSearchPage = () => {
  const q = homeQuery.value.trim()
  router.push({ name: 'search', query: q ? { q } : {} })
}

const loadLatestMovies = async () => {
  latestError.value = ''
  latestLoading.value = true
  try {
    const data = await listLatestMovies(10)
    latestMovies.value = (data || []).map(mapMovie)
  } catch (error) {
    latestError.value = error.message || '加载最新上映影视失败'
  } finally {
    latestLoading.value = false
  }
}

onMounted(() => {
  loadLatestMovies()
})
</script>

<template>
  <div class="page-stack">
    <div class="hero-card">
      <div>
        <p class="chip">AI 推荐 · 首页搜索</p>
        <h1 class="hero-title">搜索电影、角色、演员和其他用户</h1>
        <p class="hero-sub">可先在首页快速搜索，也可进入搜索页使用高级筛选。</p>
        <div class="search-bar">
          <span class="chip">🔍</span>
          <input
            v-model.trim="homeQuery"
            placeholder="输入关键词：电影名 / 角色名 / 演员名 / 用户名"
            @keyup.enter="doSearch"
          />
          <button class="primary-btn" type="button" :disabled="searching || !canSearch" @click="doSearch">
            {{ searching ? '搜索中...' : '搜索' }}
          </button>
          <button class="ghost-btn" type="button" @click="gotoSearchPage">高级搜索</button>
        </div>
      </div>
      <div class="panel">
        <header>
          <div>最新上映 Top 10</div>
          <span class="pill">按上映日期排序</span>
        </header>
        <p v-if="latestLoading" class="muted">加载中...</p>
        <p v-else-if="latestError" class="alert error">{{ latestError }}</p>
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

    <div class="section-title">
      <div>
        <h2>首页搜索结果</h2>
        <p v-if="hasSearched">关键词：{{ homeQuery }}</p>
        <p v-else>输入关键词后点击搜索</p>
      </div>
      <RouterLink class="ghost-btn" :to="{ name: 'search', query: homeQuery ? { q: homeQuery } : {} }">
        打开搜索页
      </RouterLink>
    </div>

    <p v-if="searchError" class="alert error">{{ searchError }}</p>

    <div v-if="hasSearched" class="card-grid">
      <div class="panel">
        <header><span>影视</span><span class="pill-blue">{{ movieResults.length }}</span></header>
        <ul class="list">
          <li v-for="item in movieResults" :key="item.id" class="list-item">
            <RouterLink :to="`/movie/${item.id}`">{{ item.title }}</RouterLink>
          </li>
        </ul>
        <p v-if="!movieResults.length" class="muted">无匹配影视</p>
      </div>
      <div class="panel">
        <header><span>角色</span><span class="pill-blue">{{ characterResults.length }}</span></header>
        <ul class="list">
          <li v-for="item in characterResults" :key="item.id" class="list-item">
            <RouterLink :to="`/role/${item.id}`">{{ item.name }}</RouterLink>
          </li>
        </ul>
        <p v-if="!characterResults.length" class="muted">无匹配角色</p>
      </div>
      <div class="panel">
        <header><span>演员</span><span class="pill-blue">{{ actorResults.length }}</span></header>
        <ul class="list">
          <li v-for="item in actorResults" :key="item.id" class="list-item">
            <RouterLink :to="`/actor/${item.id}`">{{ item.name }}</RouterLink>
          </li>
        </ul>
        <p v-if="!actorResults.length" class="muted">无匹配演员</p>
      </div>
      <div class="panel">
        <header><span>用户</span><span class="pill-blue">{{ userResults.length }}</span></header>
        <ul class="list">
          <li v-for="item in userResults" :key="item.id" class="list-item">
            <RouterLink :to="`/users/${item.id}`">{{ item.nickname || item.username }}</RouterLink>
          </li>
        </ul>
        <p v-if="!userResults.length" class="muted">无匹配用户</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.latest-row {
  flex: 1;
}
</style>
