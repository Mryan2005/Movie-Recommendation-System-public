<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { listActors, listAnimeCharacters, listMovies, listUsers } from '../services/authApi'
import { mapActor, mapCharacter, mapMovie } from '../utils/profileMapping'

const route = useRoute()

const keyword = ref('')
const category = ref('all')
const pageSize = ref(20)
const showAdvanced = ref(false)
const filters = ref({
  genre: '',
  language: '',
  mainType: '',
  releaseYear: '',
  city: '',
})

const loading = ref(false)
const error = ref('')
const searched = ref(false)

const movies = ref([])
const characters = ref([])
const actors = ref([])
const users = ref([])

const canSearch = computed(() => Boolean(keyword.value.trim()))

const searchMovies = async () => {
  const page = await listMovies(1, pageSize.value, {
    keyword: keyword.value,
    genre: filters.value.genre,
    language: filters.value.language,
    mainType: filters.value.mainType,
    releaseYear: filters.value.releaseYear,
  })
  movies.value = (page?.items || []).map(mapMovie)
}

const searchCharacters = async () => {
  const page = await listAnimeCharacters(1, pageSize.value, keyword.value)
  characters.value = (page?.items || []).map(mapCharacter)
}

const searchActors = async () => {
  const page = await listActors(1, pageSize.value, keyword.value)
  actors.value = (page?.items || []).map(mapActor)
}

const searchUsers = async () => {
  const page = await listUsers(1, pageSize.value, {
    keyword: keyword.value,
    city: filters.value.city,
  })
  users.value = page?.items || []
}

const clearResults = () => {
  movies.value = []
  characters.value = []
  actors.value = []
  users.value = []
}

const doSearch = async () => {
  if (!canSearch.value) return
  searched.value = true
  error.value = ''
  loading.value = true
  clearResults()
  try {
    if (category.value === 'movie') {
      await searchMovies()
    } else if (category.value === 'character') {
      await searchCharacters()
    } else if (category.value === 'actor') {
      await searchActors()
    } else if (category.value === 'user') {
      await searchUsers()
    } else {
      await Promise.all([searchMovies(), searchCharacters(), searchActors(), searchUsers()])
    }
  } catch (err) {
    error.value = err.message || '搜索失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

watch(
  () => route.query.q,
  async (q) => {
    if (typeof q === 'string') {
      keyword.value = q
      if (q.trim()) {
        await doSearch()
      } else {
        searched.value = false
        clearResults()
      }
    }
  },
  { immediate: true }
)
</script>

<template>
  <div class="page-stack">
    <div class="panel">
      <header>
        <div>搜索页</div>
        <span class="pill">普通搜索 + 高级搜索</span>
      </header>
      <div class="form-grid">
        <div class="field">
          <label>关键词</label>
          <input
            v-model.trim="keyword"
            type="search"
            placeholder="搜索电影、角色、演员、用户"
            @keyup.enter="doSearch"
          />
        </div>
        <div class="field">
          <label>搜索类型</label>
          <select v-model="category">
            <option value="all">全部</option>
            <option value="movie">影视</option>
            <option value="character">角色</option>
            <option value="actor">演员</option>
            <option value="user">用户</option>
          </select>
        </div>
        <div class="field">
          <label>每页数量</label>
          <select v-model.number="pageSize">
            <option :value="10">10</option>
            <option :value="20">20</option>
            <option :value="50">50</option>
          </select>
        </div>
      </div>
      <div class="form-actions">
        <button class="ghost-btn" type="button" @click="showAdvanced = !showAdvanced">
          {{ showAdvanced ? '收起高级搜索' : '展开高级搜索' }}
        </button>
        <button class="primary-btn" type="button" :disabled="loading || !canSearch" @click="doSearch">
          {{ loading ? '搜索中...' : '搜索' }}
        </button>
      </div>
      <div v-if="showAdvanced" class="form-grid advanced-grid">
        <div class="field">
          <label>题材（影视）</label>
          <input v-model.trim="filters.genre" placeholder="如：科幻、剧情" />
        </div>
        <div class="field">
          <label>语种（影视）</label>
          <input v-model.trim="filters.language" placeholder="如：中文、英语、日语" />
        </div>
        <div class="field">
          <label>类型（影视）</label>
          <input v-model.trim="filters.mainType" placeholder="如：电影、电视剧、动漫" />
        </div>
        <div class="field">
          <label>上映年份（影视）</label>
          <input v-model.trim="filters.releaseYear" placeholder="如：2025" />
        </div>
        <div class="field">
          <label>城市（用户）</label>
          <input v-model.trim="filters.city" placeholder="如：Shanghai" />
        </div>
      </div>
      <p v-if="error" class="alert error">{{ error }}</p>
    </div>

    <div v-if="searched" class="card-grid">
      <div v-if="category === 'all' || category === 'movie'" class="panel">
        <header><span>影视结果</span><span class="pill-blue">{{ movies.length }}</span></header>
        <ul class="list">
          <li v-for="item in movies" :key="item.id" class="list-item">
            <RouterLink :to="`/movie/${item.id}`">{{ item.title }}</RouterLink>
          </li>
        </ul>
        <p v-if="!movies.length" class="muted">无匹配影视</p>
      </div>
      <div v-if="category === 'all' || category === 'character'" class="panel">
        <header><span>角色结果</span><span class="pill-blue">{{ characters.length }}</span></header>
        <ul class="list">
          <li v-for="item in characters" :key="item.id" class="list-item">
            <RouterLink :to="`/role/${item.id}`">{{ item.name }}</RouterLink>
          </li>
        </ul>
        <p v-if="!characters.length" class="muted">无匹配角色</p>
      </div>
      <div v-if="category === 'all' || category === 'actor'" class="panel">
        <header><span>演员结果</span><span class="pill-blue">{{ actors.length }}</span></header>
        <ul class="list">
          <li v-for="item in actors" :key="item.id" class="list-item">
            <RouterLink :to="`/actor-detail/${item.id}`">{{ item.name }}</RouterLink>
          </li>
        </ul>
        <p v-if="!actors.length" class="muted">无匹配演员</p>
      </div>
      <div v-if="category === 'all' || category === 'user'" class="panel">
        <header><span>用户结果</span><span class="pill-blue">{{ users.length }}</span></header>
        <ul class="list">
          <li v-for="item in users" :key="item.id" class="list-item">
            <RouterLink :to="`/users/${item.id}`">{{ item.nickname || item.username }}</RouterLink>
          </li>
        </ul>
        <p v-if="!users.length" class="muted">无匹配用户</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.advanced-grid {
  margin-top: 12px;
}
</style>
