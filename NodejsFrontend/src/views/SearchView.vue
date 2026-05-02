<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { normalizeSearchType, searchItems } from '../services/searchService'

const route = useRoute()
const router = useRouter()

const filters = [
  { label: '全部', value: 'all' },
  { label: '电影', value: 'movie' },
  { label: '演员', value: 'actor' },
  { label: '角色', value: 'role' },
]

const typeLabelMap = {
  movie: '电影',
  actor: '演员',
  role: '角色',
}

const searchKeyword = ref('')
const activeType = ref('all')
const results = ref([])
const loading = ref(false)
const error = ref('')
let activeController = null

const hasQuery = computed(() => searchKeyword.value.trim().length > 0)
const isEmpty = computed(() => hasQuery.value && !loading.value && !error.value && results.value.length === 0)

const normalizeType = (type) => {
  return normalizeSearchType(type)
}

const queryText = (value) => {
  if (Array.isArray(value)) return value[0] || ''
  return typeof value === 'string' ? value : ''
}

const updateRoute = (keyword, type = activeType.value) => {
  const query = keyword.trim()
  const normalizedType = normalizeType(type)
  router.push({
    path: '/search',
    query: {
      ...(query ? { q: query } : {}),
      ...(normalizedType !== 'all' ? { type: normalizedType } : {}),
    },
  })
}

const submitSearch = () => {
  updateRoute(searchKeyword.value)
}

const selectType = (type) => {
  updateRoute(searchKeyword.value, type)
}

const resultInitial = (item) => {
  const title = typeof item?.title === 'string' ? item.title.trim() : ''
  return title ? title.slice(0, 1) : '搜'
}

const abortSearch = () => {
  activeController?.abort()
  activeController = null
}

const runSearch = async (keyword, type) => {
  const query = keyword.trim()
  abortSearch()
  results.value = []
  error.value = ''
  if (!query) {
    return
  }

  loading.value = true
  const controller = new AbortController()
  activeController = controller
  try {
    const payload = await searchItems({ query, type, signal: controller.signal })
    if (activeController !== controller) return
    results.value = payload.results
  } catch (err) {
    if (err?.name === 'AbortError') return
    console.error('[search] request failed', err)
    error.value = err?.message || '搜索服务暂时不可用，请稍后再试。'
  } finally {
    if (activeController === controller) {
      loading.value = false
      activeController = null
    }
  }
}

watch(
  () => [route.query.q, route.query.type],
  ([q, type]) => {
    const keyword = queryText(q)
    const normalizedType = normalizeType(queryText(type))
    searchKeyword.value = keyword
    activeType.value = normalizedType
    runSearch(keyword, normalizedType)
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  abortSearch()
})
</script>

<template>
  <div class="page-stack search-page">
    <div class="section-title">
      <div>
        <h2>搜索</h2>
        <p>查找电影、演员和角色</p>
      </div>
      <RouterLink class="ghost-btn" to="/">返回首页</RouterLink>
    </div>

    <section class="panel search-panel" aria-labelledby="search-heading">
      <h3 id="search-heading" class="sr-only">搜索关键词</h3>
      <form class="search-form" role="search" @submit.prevent="submitSearch">
        <input v-model="searchKeyword" type="search" placeholder="输入电影、演员或角色名" aria-label="搜索关键词" />
        <button class="primary-btn" type="submit">搜索</button>
      </form>

      <div class="filter-row" aria-label="搜索分类">
        <button
          v-for="filter in filters"
          :key="filter.value"
          class="filter-button"
          :class="{ active: activeType === filter.value }"
          type="button"
          @click="selectType(filter.value)"
        >
          {{ filter.label }}
        </button>
      </div>
    </section>

    <section class="results-section" aria-live="polite">
      <div v-if="loading" class="panel state-panel">正在搜索...</div>

      <div v-else-if="error" class="panel state-panel error-state" role="alert">
        {{ error }}
      </div>

      <div v-else-if="!hasQuery" class="panel state-panel">
        请输入关键词开始搜索。
      </div>

      <div v-else-if="isEmpty" class="panel state-panel">
        没有找到相关结果。
      </div>

      <div v-else class="result-list">
        <RouterLink
          v-for="item in results"
          :key="`${item.type}-${item.id}`"
          class="panel result-item"
          :to="item.targetPath || '/'"
        >
          <div class="result-thumb" :class="{ placeholder: !item.imageUrl }" aria-hidden="true">
            <img v-if="item.imageUrl" :src="item.imageUrl" :alt="`${item.title}图片`" loading="lazy" />
            <span v-else>{{ resultInitial(item) }}</span>
          </div>
          <div class="result-main">
            <div class="row">
              <strong>{{ item.title }}</strong>
              <span class="pill">{{ typeLabelMap[item.type] || item.type }}</span>
            </div>
            <p v-if="item.subtitle" class="muted">{{ item.subtitle }}</p>
            <p v-if="item.description" class="result-description">{{ item.description }}</p>
          </div>
          <span class="result-arrow" aria-hidden="true">›</span>
        </RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.search-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.search-form {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
}

.search-form input {
  width: 100%;
  min-width: 0;
  border: 1px solid rgba(15, 23, 42, 0.12);
  border-radius: 8px;
  padding: 12px 14px;
  background: rgba(255, 255, 255, 0.82);
  color: var(--text);
  font: inherit;
  outline: none;
}

.search-form input:focus {
  border-color: rgba(37, 99, 235, 0.45);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.filter-button {
  border: 1px solid rgba(15, 23, 42, 0.12);
  border-radius: 999px;
  padding: 8px 14px;
  background: rgba(255, 255, 255, 0.72);
  color: var(--muted);
  font: inherit;
  font-weight: 700;
  cursor: pointer;
}

.filter-button.active,
.filter-button:hover {
  background: rgba(15, 23, 42, 0.92);
  color: #fff;
}

.results-section {
  min-height: 220px;
}

.state-panel {
  color: var(--muted);
  font-weight: 700;
  text-align: center;
}

.error-state {
  color: var(--danger);
}

.result-list {
  display: grid;
  gap: 12px;
}

.result-item {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 16px;
  color: inherit;
  text-decoration: none;
}

.result-item:hover {
  transform: translateY(-1px);
  border-color: rgba(37, 99, 235, 0.22);
}

.result-main {
  flex: 1;
  min-width: 0;
}

.result-thumb {
  width: 58px;
  height: 72px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.12);
  background: #f8fafc;
  display: grid;
  place-items: center;
  overflow: hidden;
  flex: 0 0 auto;
}

.result-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.result-thumb.placeholder {
  background: linear-gradient(135deg, rgba(37, 99, 235, 0.14), rgba(14, 165, 233, 0.12));
  color: #1e3a8a;
  font-weight: 800;
}

.result-main .row {
  gap: 10px;
  justify-content: flex-start;
}

.result-description {
  margin: 8px 0 0;
  color: rgba(15, 23, 42, 0.72);
  line-height: 1.65;
}

.result-arrow {
  margin-left: auto;
  color: var(--muted);
  font-size: 28px;
  line-height: 1;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@media (max-width: 640px) {
  .search-form {
    grid-template-columns: 1fr;
  }
}
</style>
