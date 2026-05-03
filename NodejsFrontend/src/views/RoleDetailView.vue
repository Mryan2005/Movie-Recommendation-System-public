<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { displayImage, fetchDetail } from '../services/detailService'

const router = useRouter()
const route = useRoute()

const role = ref(null)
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

const hasFacts = computed(() => (role.value?.facts || []).length > 0)
const hasMovies = computed(() => (role.value?.relatedMovies || []).length > 0)
const hasActors = computed(() => (role.value?.relatedActors || []).length > 0)
const errorTitle = computed(() => (error.value === '未找到对应详情' ? '未找到角色' : '角色详情暂时不可用'))

const imageKey = (prefix, item) => `${prefix}:${item?.id || item?.targetPath || item?.title || 'unknown'}`

const imageFor = (prefix, item, color) => {
  if (failedImages.value.has(imageKey(prefix, item))) {
    return displayImage({ title: item?.title, imageUrl: '' }, color)
  }
  return displayImage(item, color)
}

const roleImage = computed(() => imageFor('role', role.value, '#1e3a8a'))

const handleImageError = (prefix, item) => {
  failedImages.value = new Set([...failedImages.value, imageKey(prefix, item)])
}

const abortLoad = () => {
  activeController?.abort()
  activeController = null
}

const loadRole = async () => {
  abortLoad()
  const id = typeof route.params.id === 'string' ? route.params.id : ''
  role.value = null
  error.value = ''
  if (!id) {
    error.value = '未找到对应详情'
    return
  }

  loading.value = true
  const controller = new AbortController()
  activeController = controller
  try {
    const detail = await fetchDetail('role', id, { signal: controller.signal })
    if (activeController !== controller) return
    role.value = detail
  } catch (err) {
    if (err?.name === 'AbortError') return
    console.error('[role-detail] request failed', err)
    error.value = err?.message || '角色详情暂时不可用'
  } finally {
    if (activeController === controller) {
      loading.value = false
      activeController = null
    }
  }
}

onMounted(() => {
  modalSize.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  loadRole()
})

onBeforeUnmount(() => {
  abortLoad()
  stopResizeListeners()
})

watch(() => route.params.id, loadRole)

const close = () => router.back()
</script>

<template>
  <div class="detail-backdrop">
    <div class="detail-modal role-detail-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="detail-state">正在加载角色详情...</div>

      <div v-else-if="error" class="detail-state error-state" role="alert">
        <h3>{{ errorTitle }}</h3>
        <p>{{ error }}</p>
      </div>

      <div v-else-if="role" class="rd-inner">
        <div class="rd-left">
          <div class="rd-image">
            <img :src="roleImage" :alt="`${role.title} 图片`" @error="handleImageError('role', role)" />
          </div>
          <h3 class="rd-name">{{ role.title }}</h3>
          <p v-if="role.subtitle" class="rd-en-name">{{ role.subtitle }}</p>
          <div v-if="hasFacts" class="rd-identity">
            <div v-for="fact in role.facts" :key="`${fact.label}-${fact.value}`" class="rd-id-row">
              <span class="rd-id-label">{{ fact.label }}</span>
              <span>{{ fact.value }}</span>
            </div>
          </div>
          <div v-if="role.tags?.length" class="rd-trait-tags">
            <span v-for="trait in role.tags" :key="trait" class="rd-tag">{{ trait }}</span>
          </div>
          <div v-if="hasMovies || hasActors" class="rd-actions">
            <RouterLink
              v-for="movie in role.relatedMovies"
              :key="movie.id"
              :to="movie.targetPath"
              class="rd-action-btn"
            >
              查看作品：{{ movie.title }}
            </RouterLink>
            <RouterLink
              v-for="actor in role.relatedActors"
              :key="actor.id"
              :to="actor.targetPath"
              class="rd-action-btn"
            >
              查看演员：{{ actor.title }}
            </RouterLink>
          </div>
        </div>

        <div class="rd-right">
          <div class="rd-summary-section">
            <h4 class="rd-section-head">角色简介</h4>
            <p class="rd-summary">{{ role.description || '暂无简介。' }}</p>
          </div>

          <div v-if="hasMovies" class="rd-abilities-section">
            <h4 class="rd-section-head">相关作品</h4>
            <div class="rd-related-list">
              <RouterLink
                v-for="movie in role.relatedMovies"
                :key="movie.id"
                class="rd-related-item"
                :to="movie.targetPath"
              >
                <span>{{ movie.title }}</span>
                <small>{{ movie.subtitle }}</small>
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

.role-detail-modal {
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

.rd-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* ── Left column ── */
.rd-left {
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

.rd-image {
  width: 130px;
  height: 170px;
  border-radius: 12px;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
  overflow: hidden;
}

.rd-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.rd-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.rd-en-name {
  margin: 0;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
  text-align: center;
}

.rd-identity {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
}

.rd-id-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
  align-items: flex-start;
}

.rd-id-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

.rd-link {
  color: #2563eb;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.rd-trait-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.rd-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

.rd-actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
}

.rd-action-btn {
  display: block;
  text-align: center;
  padding: 6px 10px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.12);
  color: #1e293b;
  font-size: 12px;
  font-weight: 600;
  transition: background 0.15s ease;
}

.rd-action-btn:hover {
  background: rgba(15, 23, 42, 0.12);
}

/* ── Right column ── */
.rd-right {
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

.rd-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

.rd-summary-section,
.rd-appearance-section,
.rd-abilities-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.rd-summary,
.rd-appearance {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.72);
}

.rd-ability-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.rd-ability-item {
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}

.rd-ability-item::before {
  content: '✦ ';
  color: rgba(15, 23, 42, 0.35);
  font-size: 11px;
}

.rd-related-list {
  display: grid;
  gap: 8px;
}

.rd-related-item {
  display: grid;
  gap: 3px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 8px 10px;
  color: rgba(15, 23, 42, 0.80);
  text-decoration: none;
}

.rd-related-item span {
  color: #1e293b;
  font-weight: 700;
}

.rd-related-item small {
  color: rgba(15, 23, 42, 0.50);
  line-height: 1.45;
}

/* ── Comments ── */
.rd-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.rd-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.rd-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.rd-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.rd-input-sm {
  width: 52px;
}

.rd-input-flex {
  flex: 1;
  min-width: 120px;
}

.rd-submit-btn {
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

.rd-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.rd-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rd-comment-item {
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

.rd-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.rd-comment-text {
  flex: 1;
  min-width: 0;
}

.rd-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}
</style>
