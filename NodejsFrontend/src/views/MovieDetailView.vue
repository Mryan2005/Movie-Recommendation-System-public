<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { displayImage, fetchDetail } from '../services/detailService'

const route = useRoute()
const router = useRouter()

const movie = ref(null)
const loading = ref(false)
const error = ref('')
const failedImages = ref(new Set())
let activeController = null

const DEFAULT_SIZE = { width: 911, height: 568 }
const MIN_SIZE = { width: 620, height: 360 }
const MAX_SIZE = { width: 1200, height: 800 }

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

const hasFacts = computed(() => (movie.value?.facts || []).length > 0)
const hasActors = computed(() => (movie.value?.relatedActors || []).length > 0)
const errorTitle = computed(() => (error.value === '未找到对应详情' ? '未找到电影' : '电影详情暂时不可用'))

const imageKey = (prefix, item) => `${prefix}:${item?.id || item?.targetPath || item?.title || 'unknown'}`

const imageFor = (prefix, item, color) => {
  if (failedImages.value.has(imageKey(prefix, item))) {
    return displayImage({ title: item?.title, imageUrl: '' }, color)
  }
  return displayImage(item, color)
}

const movieImage = computed(() => imageFor('movie', movie.value, '#1e3a8a'))

const handleImageError = (prefix, item) => {
  failedImages.value = new Set([...failedImages.value, imageKey(prefix, item)])
}

const abortLoad = () => {
  activeController?.abort()
  activeController = null
}

const loadMovie = async () => {
  abortLoad()
  const id = typeof route.params.id === 'string' ? route.params.id : ''
  movie.value = null
  error.value = ''
  if (!id) {
    error.value = '未找到对应详情'
    return
  }

  loading.value = true
  const controller = new AbortController()
  activeController = controller
  try {
    const detail = await fetchDetail('movie', id, { signal: controller.signal })
    if (activeController !== controller) return
    movie.value = detail
  } catch (err) {
    if (err?.name === 'AbortError') return
    console.error('[movie-detail] request failed', err)
    error.value = err?.message || '电影详情暂时不可用'
  } finally {
    if (activeController === controller) {
      loading.value = false
      activeController = null
    }
  }
}

onMounted(() => {
  modalSize.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  loadMovie()
})

onBeforeUnmount(() => {
  abortLoad()
  stopResizeListeners()
})

watch(() => route.params.id, loadMovie)

const close = () => router.back()
</script>

<template>
  <div class="detail-backdrop">
    <div class="detail-modal movie-detail-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="detail-state">正在加载电影详情...</div>

      <div v-else-if="error" class="detail-state error-state" role="alert">
        <h3>{{ errorTitle }}</h3>
        <p>{{ error }}</p>
      </div>

      <div v-else-if="movie" class="md-inner">
        <div class="md-left">
          <div class="md-poster">
            <img :src="movieImage" :alt="`${movie.title} 图片`" @error="handleImageError('movie', movie)" />
          </div>
          <div class="md-genre-tags">
            <span v-for="tag in movie.tags" :key="tag" class="md-tag">{{ tag }}</span>
          </div>
        </div>

        <div class="md-right">
          <div class="md-title-block">
            <h2 class="md-title">{{ movie.title }}</h2>
            <p v-if="movie.subtitle" class="md-original-title">{{ movie.subtitle }}</p>
          </div>

          <div class="md-info">
            <p class="md-synopsis">{{ movie.description || '暂无简介。' }}</p>
          </div>

          <div v-if="hasFacts" class="md-facts">
            <h4 class="md-section-head">基础信息</h4>
            <div class="md-fact-grid">
              <div v-for="fact in movie.facts" :key="`${fact.label}-${fact.value}`" class="md-fact">
                <span>{{ fact.label }}</span>
                <strong>{{ fact.value }}</strong>
              </div>
            </div>
          </div>

          <div v-if="hasActors" class="md-cast">
            <h4 class="md-section-head">相关演员</h4>
            <div class="md-cast-list">
              <RouterLink
                v-for="actor in movie.relatedActors"
                :key="actor.id"
                class="md-cast-item"
                :to="actor.targetPath"
              >
                <div class="md-cast-thumb">
                  <img
                    :src="imageFor('actor', actor, '#1e3a5f')"
                    :alt="`${actor.title} 图片`"
                    @error="handleImageError('actor', actor)"
                  />
                </div>
                <div class="md-cast-name">{{ actor.title }}</div>
                <div class="md-cast-role">{{ actor.subtitle }}</div>
              </RouterLink>
            </div>
          </div>
        </div>
      </div>

      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.detail-backdrop {
  cursor: default;
}

.movie-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.detail-state {
  height: 100%;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 8px;
  text-align: center;
  color: rgba(15, 23, 42, 0.68);
  font-weight: 700;
}

.detail-state h3 {
  margin: 0;
  color: #0f172a;
}

.detail-state p {
  margin: 0;
  color: rgba(15, 23, 42, 0.62);
}

.detail-state.error-state p {
  color: #ef4444;
}

.md-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* ── Left column ── */
.md-left {
  width: 190px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.md-poster {
  width: 130px;
  height: 185px;
  border-radius: 10px;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
  overflow: hidden;
}

.md-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.md-score-block {
  text-align: center;
}

.md-score {
  font-size: 36px;
  font-weight: 800;
  color: #1e293b;
  line-height: 1;
}

.md-stars {
  font-size: 16px;
  color: #f59e0b;
  letter-spacing: 2px;
  margin: 2px 0;
}

.md-score-count {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.5);
}

.md-genre-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.md-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 12px;
  color: #334155;
}

/* ── Right column ── */
.md-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-title {
  margin: 0 0 2px;
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
}

.md-original-title {
  margin: 0 0 6px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.5);
}

.md-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.65);
}

.md-meta span::after {
  content: '·';
  margin-left: 8px;
  opacity: 0.5;
}

.md-meta span:last-child::after {
  content: '';
}

.md-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-info p {
  margin: 0;
}

.info-label {
  display: inline-block;
  width: 32px;
  color: rgba(15, 23, 42, 0.45);
  margin-right: 6px;
}

.md-synopsis {
  margin-top: 4px !important;
  line-height: 1.6;
  color: rgba(15, 23, 42, 0.70) !important;
}

.md-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

.md-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

/* ── Cast ── */
.md-cast {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-facts {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-fact-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 8px;
}

.md-fact {
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 8px 10px;
  display: grid;
  gap: 3px;
}

.md-fact span {
  color: rgba(15, 23, 42, 0.45);
  font-size: 12px;
}

.md-fact strong {
  color: #1e293b;
  font-size: 13px;
  line-height: 1.45;
}

.md-cast-list {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.md-cast-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 68px;
  text-align: center;
  color: inherit;
}

.md-cast-thumb {
  width: 52px;
  height: 52px;
  border-radius: 8px;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  overflow: hidden;
}

.md-cast-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.md-cast-name {
  font-size: 11px;
  font-weight: 600;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 68px;
}

.md-cast-role {
  font-size: 10px;
  color: rgba(15, 23, 42, 0.50);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 68px;
}

/* ── Comments ── */
.md-comments {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

.md-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.md-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.md-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.md-input-sm {
  width: 52px;
}

.md-input-flex {
  flex: 1;
  min-width: 120px;
}

.md-submit-btn {
  padding: 6px 14px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.14);
  background: rgba(15, 23, 42, 0.08);
  color: #1e293b;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.15s ease;
}

.md-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.md-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.md-comment-item {
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.md-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.md-comment-text {
  flex: 1;
  min-width: 0;
}

.md-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}
</style>
