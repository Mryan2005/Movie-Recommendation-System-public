<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getUserPublicProfile } from '../services/authApi'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, proxyImage } from '../utils/profileMapping'

const route = useRoute()

const profile = ref(null)
const favoriteActors = ref([])
const favoriteRoles = ref([])
const cosplayRoles = ref([])
const favoriteLanguages = ref([])
const likedMovies = ref([])
const movieLists = ref([])

const loading = ref(false)
const error = ref('')

const displayName = computed(() => profile.value?.nickname || profile.value?.username || '用户')
const avatar = computed(() => proxyImage(profile.value?.avatar) || createThumb(displayName.value?.[0] || 'U'))
const genderLabel = computed(() => {
  if (profile.value?.sex === 1) return '男'
  if (profile.value?.sex === 2) return '女'
  return '保密'
})

const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleCos = computed(() => cosplayRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))
const visibleMovieLists = computed(() => movieLists.value.slice(0, 3))

const listModal = ref(null)
const listSearch = ref('')
const detailModal = ref(null)
const selectedPlaylistId = ref(null)

const openList = (type) => {
  resetModalSize()
  listModal.value = type
}

const openPlaylistDetail = (listId) => {
  resetModalSize()
  selectedPlaylistId.value = listId
  listModal.value = 'movieList'
}

const closeList = () => {
  listModal.value = null
  selectedPlaylistId.value = null
}

const DEFAULT_MODAL_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }
const modalSize = ref({ ...DEFAULT_MODAL_SIZE })
const resizeState = ref({ active: false, startX: 0, startY: 0, startW: DEFAULT_MODAL_SIZE.width, startH: DEFAULT_MODAL_SIZE.height })

const clampModalSize = (width, height) => {
  const maxWidth = Math.min(MAX_SIZE.width, window.innerWidth - 32)
  const maxHeight = Math.min(MAX_SIZE.height, window.innerHeight - 32)
  return {
    width: Math.min(Math.max(width, MIN_SIZE.width), Math.max(maxWidth, MIN_SIZE.width)),
    height: Math.min(Math.max(height, MIN_SIZE.height), Math.max(maxHeight, MIN_SIZE.height)),
  }
}

const resetModalSize = () => {
  modalSize.value = clampModalSize(DEFAULT_MODAL_SIZE.width, DEFAULT_MODAL_SIZE.height)
}

const detailModalStyle = computed(() => ({
  width: `${modalSize.value.width}px`,
  height: `${modalSize.value.height}px`,
}))

const handleResizeMove = (event) => {
  if (!resizeState.value.active) return
  const deltaX = event.clientX - resizeState.value.startX
  const deltaY = event.clientY - resizeState.value.startY
  modalSize.value = clampModalSize(resizeState.value.startW + deltaX, resizeState.value.startH + deltaY)
}

const stopResize = () => {
  resizeState.value.active = false
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
}

const startResize = (event) => {
  event.preventDefault()
  resizeState.value = {
    active: true,
    startX: event.clientX,
    startY: event.clientY,
    startW: modalSize.value.width,
    startH: modalSize.value.height,
  }
  window.addEventListener('mousemove', handleResizeMove)
  window.addEventListener('mouseup', stopResize)
}

const openDetail = (type, item) => {
  resetModalSize()
  detailModal.value = { type, item }
}

const closeDetail = () => {
  detailModal.value = null
}

const listModalData = computed(() => {
  if (!listModal.value) return null
  if (listModal.value === 'movie') {
    return {
      title: '全部看过且喜欢的影视',
      items: likedMovies.value.map((item, idx) => ({ item, idx })),
      type: 'movie',
    }
  }
  if (listModal.value === 'movieList') {
    return {
      title: '全部我的片单',
      items: movieLists.value.map((item, idx) => ({ item, idx })),
      type: 'movieList',
    }
  }
  return null
})

const selectedPlaylist = computed(() => {
  if (!selectedPlaylistId.value) return null
  return movieLists.value.find((list) => list.id === selectedPlaylistId.value) || null
})

const filteredListItems = computed(() => {
  if (!listModalData.value) return []
  const keyword = listSearch.value.trim().toLowerCase()
  if (!keyword) return listModalData.value.items
  return listModalData.value.items.filter(({ item }) => {
    if (listModalData.value.type === 'movieList') {
      const textLower = [item.name, ...(item.items || []).map((entry) => entry?.movie?.title)]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
      return textLower.includes(keyword)
    }
    const textLower = [item.title, item.genre, item.language, item.type, item.director, item.summary]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
    return textLower.includes(keyword)
  })
})

watch(listModal, (val) => {
  listSearch.value = ''
  if (!val) selectedPlaylistId.value = null
})

const loadProfile = async () => {
  const userId = route.params.id
  if (!userId) return
  error.value = ''
  loading.value = true
  try {
    const data = await getUserPublicProfile(userId)
    profile.value = data?.profile || null
    favoriteActors.value = (data?.preferences?.favoriteActors || []).map(mapActor)
    favoriteRoles.value = [
      ...(data?.preferences?.favoriteRoles || []).map(mapCharacter),
      ...(data?.preferences?.customRoles || []).map(mapCustomRole),
    ]
    likedMovies.value = [
      ...(data?.preferences?.favoriteMovies || []).map(mapMovie),
      ...(data?.preferences?.customMovies || []).map(mapCustomMovie),
    ]
    movieLists.value = (data?.movieLists || []).map((list) => ({
      id: list.id,
      name: list.name || '',
      items: list.items || [],
    }))
    favoriteLanguages.value = (data?.preferences?.favoriteLanguages || []).map((lang) => ({
      name: lang.name,
      image: lang.imageUrl ? proxyImage(lang.imageUrl) : createThumb(lang.name),
    }))
    cosplayRoles.value = (data?.preferences?.cosplayRoles || []).map((role) => ({
      name: role.name,
      from: role.source || '',
      image: role.imageUrl ? proxyImage(role.imageUrl) : createThumb(role.name),
    }))
  } catch (err) {
    error.value = err.message || '加载用户主页失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => route.params.id,
  () => {
    closeList()
    loadProfile()
  }
)

onMounted(() => {
  resetModalSize()
  loadProfile()
})

onBeforeUnmount(() => {
  window.removeEventListener('mousemove', handleResizeMove)
  window.removeEventListener('mouseup', stopResize)
})
</script>

<template>
  <div class="two-column">
    <div class="panel">
      <header>
        <div class="row">
          <div class="avatar" :style="avatar ? { backgroundImage: `url(${avatar})`, color: '#fff', backgroundSize: 'cover' } : {}"></div>
          <div>
            <strong>{{ displayName }}</strong>
            <p class="muted">性别：{{ genderLabel }}</p>
            <p class="muted">城市：{{ profile?.city || '未填写' }}</p>
            <p class="muted">个性签名：{{ profile?.personalSignature || '暂无' }}</p>
          </div>
        </div>
      </header>
      <p v-if="profile?.selfIntroduction" class="muted">{{ profile.selfIntroduction }}</p>
      <p v-if="loading" class="muted">主页加载中...</p>
      <p v-if="error" class="alert error">{{ error }}</p>
    </div>

    <div class="panel">
      <header>
        <div>偏好摘要</div>
      </header>
      <p v-if="loading" class="muted">偏好加载中...</p>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的演员</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="actor in visibleActors" :key="actor.item.name" class="pill-card">
            <div class="thumb small" :style="{ backgroundImage: `url(${actor.item.image})` }"></div>
            <span>{{ actor.item.name }}</span>
          </div>
        </div>
        <p v-if="!favoriteActors.length" class="muted">暂无偏好</p>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的语种</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="lang in favoriteLanguages" :key="lang.name" class="pill-card">
            <span>{{ lang.name }}</span>
          </div>
        </div>
        <p v-if="!favoriteLanguages.length" class="muted">暂无偏好</p>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的角色</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="role in visibleRoles" :key="role.item.name" class="pill-card">
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
              <p class="muted">{{ role.item.from }}</p>
            </div>
          </div>
        </div>
        <p v-if="!favoriteRoles.length" class="muted">暂无偏好</p>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>想 cos 的角色</h4>
        </div>
        <div class="avatar-grid">
          <div v-for="role in visibleCos" :key="role.item.name" class="pill-card">
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
              <p class="muted">{{ role.item.from }}</p>
            </div>
          </div>
        </div>
        <p v-if="!cosplayRoles.length" class="muted">暂无偏好</p>
      </div>
      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>看过且喜欢的影视</h2>
          <p>共 {{ likedMovies.length }} 部</p>
        </div>
        <div class="section-actions">
          <button v-if="likedMovies.length > 5" class="ghost-btn tiny" type="button" @click="openList('movie')">
            查看所有
          </button>
        </div>
      </div>
      <ul class="list">
        <li v-for="movie in visibleMovies" :key="movie.item.title" class="list-item" role="button" tabindex="0" @click="openDetail('movie', movie.item)">
          <div class="row">
            <div class="thumb large" :style="{ backgroundImage: `url(${movie.item.image})` }"></div>
            <div>
              <strong>{{ movie.item.title }}</strong>
              <p class="muted">{{ movie.item.genre }} · {{ movie.item.language }} · {{ movie.item.type }}</p>
            </div>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
      <p v-if="!likedMovies.length" class="muted">暂无偏好</p>

      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>我的片单</h2>
          <p>默认显示前 3 个片单</p>
        </div>
        <div class="section-actions">
          <button class="ghost-btn tiny" type="button" @click="openList('movieList')">
            查看全部
          </button>
        </div>
      </div>
      <ul class="list">
        <li v-for="list in visibleMovieLists" :key="list.id" class="list-item" role="button" tabindex="0" @click="openPlaylistDetail(list.id)">
          <div style="flex:1;">
            <strong>{{ list.name }}</strong>
            <p class="muted">{{ (list.items || []).length }} 部影视</p>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
      <p v-if="!movieLists.length" class="muted">暂无片单</p>
    </div>
  </div>

  <div v-if="listModalData" class="detail-backdrop list-layer" @click.self="closeList">
    <div class="detail-modal list-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeList">
        <span aria-hidden="true">×</span>
      </button>
      <div class="list-modal-head">
        <template v-if="selectedPlaylist">
          <button class="ghost-btn tiny" type="button" @click="selectedPlaylistId = null">← 返回片单列表</button>
        </template>
        <template v-else>
          <h3>{{ listModalData.title }}</h3>
          <p class="muted">共 {{ listModalData.items.length }} 部</p>
        </template>
      </div>
      <div v-if="!selectedPlaylist" class="list-search">
        <input
          v-model="listSearch"
          type="search"
          placeholder="搜索影视名称、题材、语种..."
          aria-label="搜索列表"
        />
      </div>
      <div class="list-modal-body">
        <ul v-if="listModalData.type === 'movie'" class="list">
          <li
            v-for="entry in filteredListItems"
            :key="entry.item.title"
            class="list-item"
            role="button"
            tabindex="0"
            @click="openDetail('movie', entry.item)"
          >
            <div class="row">
              <div class="thumb large" :style="{ backgroundImage: `url(${entry.item.image})` }"></div>
              <div>
                <strong>{{ entry.item.title }}</strong>
                <p class="muted">{{ entry.item.genre }} · {{ entry.item.language }} · {{ entry.item.type }}</p>
              </div>
            </div>
            <span class="status-dot success"></span>
          </li>
        </ul>
        <!-- 我的片单 → 片单列表 -->
        <ul v-else-if="!selectedPlaylistId" class="list">
          <li
            v-for="entry in filteredListItems"
            :key="entry.item.id"
            class="list-item"
            role="button"
            tabindex="0"
            @click="selectedPlaylistId = entry.item.id"
          >
            <div>
              <strong>{{ entry.item.name }}</strong>
              <p class="muted">{{ (entry.item.items || []).length }} 部影视</p>
              <p class="muted">
                {{
                  (entry.item.items || [])
                    .map((row) => row?.movie?.title)
                    .filter(Boolean)
                    .slice(0, 3)
                    .join('、') || '暂无影视'
                }}
              </p>
            </div>
            <span class="status-dot success"></span>
          </li>
        </ul>

        <!-- 我的片单 → 选中片单的影视列表 -->
        <template v-else-if="selectedPlaylist">
          <div class="list-modal-head">
            <h3>{{ selectedPlaylist.name }}</h3>
            <p class="muted">共 {{ (selectedPlaylist.items || []).length }} 部</p>
          </div>
          <ul class="list">
            <li
              v-for="(entry, idx) in selectedPlaylist.items"
              :key="idx"
              class="list-item"
              role="button"
              tabindex="0"
              @click="openDetail('movie', mapMovie(entry.movie))"
            >
              <div class="row">
                <div class="thumb large" :style="{ backgroundImage: `url(${mapMovie(entry.movie).image})` }"></div>
                <div>
                  <strong>{{ entry.movie?.title || '未知影视' }}</strong>
                  <p class="muted">{{ entry.movie?.genre || '' }} · {{ entry.movie?.language || '' }} · {{ entry.movie?.mainType || '' }}</p>
                  <p v-if="entry.note" class="muted">📝 {{ entry.note }}</p>
                </div>
              </div>
              <span class="status-dot success"></span>
            </li>
          </ul>
          <p v-if="!(selectedPlaylist.items || []).length" class="muted">该片单暂无影视</p>
        </template>

        <p v-if="!filteredListItems.length && !selectedPlaylistId" class="muted">
          没有匹配的片单
        </p>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>

  <div v-if="detailModal" class="detail-backdrop detail-layer" @click.self="closeDetail">
    <div class="detail-modal pd-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="closeDetail">
        <span aria-hidden="true">×</span>
      </button>

      <!-- ── Movie ── -->
      <div v-if="detailModal.type === 'movie'" class="pd-inner">
        <div class="pd-left">
          <div class="pd-poster" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <div class="pd-tags">
            <span
              v-for="tag in [detailModal.item.genre, detailModal.item.language, detailModal.item.type].filter(Boolean)"
              :key="tag"
              class="pd-tag"
            >{{ tag }}</span>
          </div>
        </div>
        <div class="pd-right">
          <div class="pd-section pd-section-sep">
            <h2 class="pd-title">{{ detailModal.item.title }}</h2>
            <p class="pd-meta">{{ [detailModal.item.genre, detailModal.item.language, detailModal.item.type].filter(Boolean).join(' · ') }}</p>
            <div class="pd-movie-meta-row">
              <span v-if="detailModal.item.year" class="pd-meta-tag">{{ detailModal.item.year }}</span>
              <span v-if="detailModal.item.director" class="pd-meta-tag">导演：{{ detailModal.item.director }}</span>
            </div>
          </div>
          <div class="pd-section">
            <h4 class="pd-section-head">剧情简介</h4>
            <p class="pd-body-text">{{ detailModal.item.summary || '暂无简介。' }}</p>
          </div>
        </div>
      </div>

      <!-- ── Fallback ── -->
      <div v-else class="pd-inner">
        <div class="pd-left">
          <div class="pd-poster" :style="{ backgroundImage: `url(${detailModal.item.image})` }"></div>
          <h3 class="pd-name">{{ detailModal.item.title || detailModal.item.name }}</h3>
        </div>
        <div class="pd-right">
          <p class="pd-body-text">{{ detailModal.item.summary || detailModal.item.description || '暂无介绍。' }}</p>
        </div>
      </div>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
/* ── Movie detail modal ── */
.pd-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.pd-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.pd-left {
  width: 200px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.pd-poster {
  width: 130px;
  height: 185px;
  border-radius: 10px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.pd-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.pd-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.pd-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.pd-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.pd-section {
  padding-bottom: 12px;
}

.pd-section-sep {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
}

.pd-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.pd-title {
  margin: 0 0 4px;
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
}

.pd-meta {
  margin: 0;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.55);
}

.pd-body-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.60);
}

.pd-movie-meta-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
}

.pd-meta-tag {
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 12px;
  color: #334155;
}
</style>
