<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { listMovieListItems, deleteMovieList, deleteMovieListItem } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { mapMovie } from '../utils/profileMapping'
import MovieDetailModal from '../components/MovieDetailModal.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const playlist = ref(null)
const loading = ref(false)
const error = ref('')
const actionLoading = ref(false)
const actionMessage = ref('')
const searchQuery = ref('')

const selectedMovieId = ref(null)

const loadPlaylist = async () => {
  const id = Number(route.params.id)
  if (!id || !auth.state.token) {
    error.value = '无效的片单编号'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const response = await listMovieListItems(auth.state.token, auth.state.tokenType)
    const found = (response || []).find((list) => list.id === id)
    if (!found) {
      error.value = '片单不存在'
      return
    }
    playlist.value = {
      id: found.id,
      name: found.name || '',
      items: (found.items || [])
        .filter((item) => item?.movie)
        .map((item) => ({
          id: item.id,
          listId: item.listId,
          note: item.note || '',
          movie: mapMovie(item.movie),
        })),
    }
  } catch (e) {
    error.value = e.message || '加载片单失败'
  } finally {
    loading.value = false
  }
}

const removeItem = async (itemId) => {
  if (!auth.state.token) return
  actionLoading.value = true
  actionMessage.value = ''
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    if (playlist.value) {
      playlist.value.items = playlist.value.items.filter((item) => item.id !== itemId)
    }
    actionMessage.value = '已移除'
  } catch (e) {
    actionMessage.value = e.message || '移除失败'
  } finally {
    actionLoading.value = false
  }
}

const removePlaylist = async () => {
  if (!auth.state.token || !playlist.value) return
  actionLoading.value = true
  actionMessage.value = ''
  try {
    await deleteMovieList(auth.state.token, playlist.value.id, auth.state.tokenType)
    goBack()
  } catch (e) {
    actionMessage.value = e.message || '删除失败'
  } finally {
    actionLoading.value = false
  }
}

const goBack = () => {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/movie-list')
  }
}

const filteredItems = computed(() => {
  if (!playlist.value) return []
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return playlist.value.items
  return playlist.value.items.filter((item) => {
    const text = [item.movie.title, item.movie.genre, item.movie.language, item.movie.type, item.note]
      .filter(Boolean).join(' ').toLowerCase()
    return text.includes(q)
  })
})

onMounted(async () => {
  await loadPlaylist()
})
</script>


<template>
  <div class="pd-page">
    <div class="pd-container">
      <button class="pd-back" type="button" @click="goBack">← 返回</button>

      <div v-if="loading" class="pd-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="playlist">
        <div class="pd-header">
          <h2 class="pd-title">{{ playlist.name }}</h2>
          <span class="pill-blue">{{ playlist.items.length }} 部</span>
          <button
            class="ghost-btn tiny danger"
            type="button"
            :disabled="actionLoading"
            @click="removePlaylist"
          >
            {{ actionLoading ? '处理中...' : '删除片单' }}
          </button>
        </div>

        <div class="pd-search">
          <input
            v-model="searchQuery"
            type="search"
            placeholder="搜索片名、题材、语种或备注..."
            aria-label="搜索片单"
          />
        </div>

        <p v-if="actionMessage" class="alert" :class="actionMessage === '已移除' ? 'success' : 'error'">
          {{ actionMessage }}
        </p>

        <ul v-if="filteredItems.length" class="pd-list">
          <li v-for="item in filteredItems" :key="item.id" class="pd-item">
            <div class="pd-item-link" role="button" tabindex="0" @click="selectedMovieId = item.movie.id">
              <div class="pd-poster" :style="{ backgroundImage: `url(${item.movie.image})` }"></div>
              <div class="pd-info">
                <strong class="pd-movie-title">{{ item.movie.title }}</strong>
                <span class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</span>
                <span v-if="item.note" class="pd-note">{{ item.note }}</span>
              </div>
            </div>
            <button
              class="ghost-btn tiny danger"
              type="button"
              :disabled="actionLoading"
              @click="removeItem(item.id)"
            >
              移除
            </button>
          </li>
        </ul>

        <p v-if="!filteredItems.length" class="muted" style="text-align:center; padding:20px;">
          {{ searchQuery ? '没有匹配的影视' : '该片单暂无影视' }}
        </p>
      </div>
      <p v-else class="muted">暂无片单数据</p>
    </div>
  </div>

  <MovieDetailModal
    v-if="selectedMovieId"
    :key="selectedMovieId"
    :movie-id="selectedMovieId"
    compact
    @close="selectedMovieId = null"
  />
</template>

<style scoped>
.pd-page {
  min-height: 100vh;
  background: var(--bg, #f8fafc);
  padding: 24px 32px;
}

.pd-container {
  max-width: 800px;
  margin: 0 auto;
}

.pd-back {
  background: none;
  border: none;
  font-size: 14px;
  color: rgba(15, 23, 42, 0.55);
  cursor: pointer;
  padding: 0;
  margin-bottom: 20px;
  transition: color 0.15s;
}

.pd-back:hover {
  color: #0f172a;
}

.pd-loading {
  padding: 16px 0;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.pd-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  margin-bottom: 12px;
}

.pd-title {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  color: #0f172a;
  flex: 1;
}

.pd-search {
  margin-bottom: 12px;
}

.pd-search input {
  width: 100%;
  padding: 8px 14px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  box-sizing: border-box;
}

.pd-search input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.pd-list {
  padding: 0;
  margin: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.pd-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 10px;
  padding: 12px;
  transition: background 0.15s ease;
}

.pd-item:hover {
  background: rgba(15, 23, 42, 0.07);
}

.pd-item-link {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
  color: inherit;
  cursor: pointer;
}

.pd-poster {
  width: 64px;
  height: 90px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.pd-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.pd-movie-title {
  font-size: 15px;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pd-note {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.55);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
