<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { listMovieListItems, deleteMovieList, deleteMovieListItem } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { mapMovie } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const playlist = ref(null)
const loading = ref(false)
const error = ref('')
const actionLoading = ref(false)
const actionMessage = ref('')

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
    close()
  } catch (e) {
    actionMessage.value = e.message || '删除失败'
  } finally {
    actionLoading.value = false
  }
}

const DEFAULT_SIZE = { width: 750, height: 520 }
const MIN_SIZE = { width: 500, height: 320 }
const MAX_SIZE = { width: 1100, height: 750 }

const modalSize = ref({ ...DEFAULT_SIZE })
const resizeState = ref({ active: false, startX: 0, startY: 0, startW: 0, startH: 0 })

const clampSize = (w, h) => {
  const maxW = typeof window !== 'undefined' ? Math.min(MAX_SIZE.width, window.innerWidth - 32) : MAX_SIZE.width
  const maxH = typeof window !== 'undefined' ? Math.min(MAX_SIZE.height, window.innerHeight - 32) : MAX_SIZE.height
  return {
    width: Math.min(Math.max(w, MIN_SIZE.width), Math.max(maxW, MIN_SIZE.width)),
    height: Math.min(Math.max(h, MIN_SIZE.height), Math.max(maxH, MIN_SIZE.height)),
  }
}

const handleResizeMove = (e) => {
  if (!resizeState.value.active) return
  const dx = e.clientX - resizeState.value.startX
  const dy = e.clientY - resizeState.value.startY
  modalSize.value = clampSize(resizeState.value.startW + dx, resizeState.value.startH + dy)
}

const stopResizeListeners = () => {
  if (typeof window === 'undefined') return
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
}

const stopResize = () => {
  resizeState.value.active = false
  stopResizeListeners()
}

const startResize = (e) => {
  e.preventDefault()
  resizeState.value = {
    active: true,
    startX: e.clientX,
    startY: e.clientY,
    startW: modalSize.value.width,
    startH: modalSize.value.height,
  }
  if (typeof window !== 'undefined') {
    window.addEventListener('mousemove', handleResizeMove)
    window.addEventListener('mouseup', stopResize)
  }
}

const modalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

onMounted(async () => {
  modalSize.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  await loadPlaylist()
})

onBeforeUnmount(() => {
  stopResizeListeners()
})

const close = () => {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/movie-list')
}
</script>


<template>
  <div class="detail-backdrop list-layer">
    <div class="detail-modal list-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="lm-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="playlist" class="list-modal-body">
        <div class="lm-header">
          <h2 class="lm-title">{{ playlist.name }}</h2>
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

        <p v-if="actionMessage" class="alert" :class="actionMessage === '已移除' ? 'success' : 'error'">
          {{ actionMessage }}
        </p>

        <ul v-if="playlist.items.length" class="lm-list">
          <li v-for="item in playlist.items" :key="item.id" class="lm-item">
            <RouterLink :to="`/movie/${item.movie.id}`" class="lm-item-link">
              <div
                class="lm-poster"
                :style="{ backgroundImage: `url(${item.movie.image})` }"
              ></div>
              <div class="lm-info">
                <strong class="lm-movie-title">{{ item.movie.title }}</strong>
                <span class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</span>
                <span v-if="item.note" class="lm-note">📝 {{ item.note }}</span>
              </div>
            </RouterLink>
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

        <p v-if="!playlist.items.length" class="muted" style="text-align:center; padding:20px;">该片单暂无影视</p>
      </div>
      <p v-else class="muted">暂无片单数据</p>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.detail-backdrop.list-layer {
  cursor: default;
}

.list-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.lm-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.list-modal-body {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* Header */
.lm-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.lm-title {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
  color: #0f172a;
  flex: 1;
}

/* List */
.lm-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px 0 0;
  margin: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.lm-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 10px;
  padding: 10px;
  transition: background 0.15s ease;
}

.lm-item:hover {
  background: rgba(15, 23, 42, 0.07);
}

.lm-item-link {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
  text-decoration: none;
  color: inherit;
}

.lm-poster {
  width: 56px;
  height: 80px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.lm-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.lm-movie-title {
  font-size: 14px;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.lm-note {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.55);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
