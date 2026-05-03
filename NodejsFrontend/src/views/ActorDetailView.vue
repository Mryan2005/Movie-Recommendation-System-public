<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { displayImage, fetchDetail } from '../services/detailService'

const route = useRoute()
const router = useRouter()
const props = defineProps({
  actor: {
    type: Object,
    default: null,
  },
  inline: {
    type: Boolean,
    default: false,
  },
})
const emit = defineEmits(['close'])
const modalRef = ref(null)
const closeBtnRef = ref(null)

const detail = ref(null)
const loading = ref(false)
const error = ref('')
const failedImages = ref(new Set())
let activeController = null

const normalizeInlineActor = (actor) => {
  if (!actor) return null
  return {
    id: actor.id || actor.name || 'inline-actor',
    type: 'actor',
    title: actor.name || '演员',
    subtitle: actor.occupation || actor.enName || '',
    description: actor.bio || '',
    imageUrl: actor.image || '',
    tags: actor.highlights || [],
    facts: [
      { label: '外文名', value: actor.enName },
      { label: '国籍', value: actor.nationality },
      { label: '生日', value: actor.birthdate },
      { label: '出生地', value: actor.birthplace },
      { label: '职业', value: actor.occupation },
    ].filter((item) => item.value),
    relatedMovies: (actor.films || []).map((film) => ({
      id: film.title,
      type: 'movie',
      title: film.title,
      subtitle: [film.year, film.role ? `饰 ${film.role}` : ''].filter(Boolean).join(' / '),
      imageUrl: '',
      targetPath: '/search',
    })),
    relatedActors: [],
    relatedRoles: [],
  }
}

const actor = computed(() => (props.inline ? normalizeInlineActor(props.actor) : detail.value))
const hasFacts = computed(() => (actor.value?.facts || []).length > 0)
const hasMovies = computed(() => (actor.value?.relatedMovies || []).length > 0)
const errorTitle = computed(() => (error.value === '未找到对应详情' ? '未找到演员' : '演员详情暂时不可用'))

const imageKey = (prefix, item) => `${prefix}:${item?.id || item?.targetPath || item?.title || 'unknown'}`

const imageFor = (prefix, item, color) => {
  if (failedImages.value.has(imageKey(prefix, item))) {
    return displayImage({ title: item?.title, imageUrl: '' }, color)
  }
  return displayImage(item, color)
}

const actorImage = computed(() => imageFor('actor', actor.value, '#1e3a5f'))

const handleImageError = (prefix, item) => {
  failedImages.value = new Set([...failedImages.value, imageKey(prefix, item)])
}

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

const abortLoad = () => {
  activeController?.abort()
  activeController = null
}

const loadActor = async () => {
  if (props.inline) {
    detail.value = null
    error.value = props.actor ? '' : '未找到对应详情'
    return
  }

  abortLoad()
  const id = typeof route.params.id === 'string' ? route.params.id : ''
  detail.value = null
  error.value = ''
  if (!id) {
    error.value = '未找到对应详情'
    return
  }

  loading.value = true
  const controller = new AbortController()
  activeController = controller
  try {
    const payload = await fetchDetail('actor', id, { signal: controller.signal })
    if (activeController !== controller) return
    detail.value = payload
  } catch (err) {
    if (err?.name === 'AbortError') return
    console.error('[actor-detail] request failed', err)
    error.value = err?.message || '演员详情暂时不可用'
  } finally {
    if (activeController === controller) {
      loading.value = false
      activeController = null
    }
  }
}

onMounted(() => {
  modalSize.value = clampSize(DEFAULT_SIZE.width, DEFAULT_SIZE.height)
  focusModal()
  loadActor()
})

onBeforeUnmount(() => {
  abortLoad()
  stopResizeListeners()
})

const close = () => {
  if (props.inline) {
    emit('close')
    return
  }
  router.back()
}

const handleKeydown = (event) => {
  if (!props.inline || event.key !== 'Tab') return
  const focusable = modalRef.value?.querySelectorAll(
    'button, [href], input, textarea, select, [tabindex]:not([tabindex="-1"])'
  )
  if (!focusable || focusable.length === 0) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  if (event.shiftKey) {
    if (document.activeElement === first) {
      event.preventDefault()
      last.focus()
    }
  } else if (document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

const focusModal = () => {
  if (!props.inline) return
  nextTick(() => {
    closeBtnRef.value?.focus?.()
  })
}

watch(
  () => (props.inline ? props.actor : null),
  (val) => {
    if (val) focusModal()
    if (props.inline) loadActor()
  }
)

watch(() => route.params.id, loadActor)
</script>

<template>
  <div class="detail-backdrop">
    <div ref="modalRef" class="detail-modal actor-detail-modal" :style="modalStyle" @keydown="handleKeydown">
      <button ref="closeBtnRef" class="close-btn" type="button" aria-label="关闭" @click="close">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="loading" class="detail-state">正在加载演员详情...</div>

      <div v-else-if="error" class="detail-state error-state" role="alert">
        <h3>{{ errorTitle }}</h3>
        <p>{{ error }}</p>
      </div>

      <div v-else-if="actor" class="ad-inner">
        <div class="ad-left">
          <div class="ad-photo">
            <img :src="actorImage" :alt="`${actor.title} 图片`" @error="handleImageError('actor', actor)" />
          </div>
          <h3 class="ad-name">{{ actor.title }}</h3>
          <p v-if="actor.subtitle" class="ad-en-name">{{ actor.subtitle }}</p>
          <div v-if="hasFacts" class="ad-info-list">
            <div v-for="fact in actor.facts" :key="`${fact.label}-${fact.value}`" class="ad-info-row">
              <span class="ad-info-label">{{ fact.label }}</span>
              <span>{{ fact.value }}</span>
            </div>
          </div>
          <div class="ad-tags">
            <span v-for="tag in actor.tags" :key="tag" class="ad-tag">{{ tag }}</span>
          </div>
        </div>

        <div class="ad-right">
          <div class="ad-bio-section">
            <h4 class="ad-section-head">简介</h4>
            <p class="ad-bio">{{ actor.description || '暂无简介。' }}</p>
          </div>

          <div v-if="hasMovies" class="ad-films-section">
            <h4 class="ad-section-head">相关作品</h4>
            <ul class="ad-film-list">
              <RouterLink
                v-for="film in actor.relatedMovies"
                :key="film.id"
                class="ad-film-item"
                :to="film.targetPath"
              >
                <span class="ad-film-title">{{ film.title }}</span>
                <span class="ad-film-role">{{ film.subtitle }}</span>
              </RouterLink>
            </ul>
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

.actor-detail-modal {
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

.ad-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

/* ── Left column ── */
.ad-left {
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

.ad-photo {
  width: 130px;
  height: 170px;
  border-radius: 12px;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
  overflow: hidden;
}

.ad-photo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.ad-name {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  text-align: center;
}

.ad-en-name {
  margin: 0;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
  text-align: center;
}

.ad-info-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 4px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
}

.ad-info-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
}

.ad-info-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

.ad-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: center;
}

.ad-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.07);
  border: 1px solid rgba(15, 23, 42, 0.12);
  font-size: 11px;
  color: #334155;
}

/* ── Right column ── */
.ad-right {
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

.ad-section-head {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

.ad-bio-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.ad-bio {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.72);
}

/* ── Films ── */
.ad-films-section {
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding-bottom: 12px;
}

.ad-film-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.ad-film-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(15, 23, 42, 0.04);
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
  text-decoration: none;
}

.ad-film-year {
  color: rgba(15, 23, 42, 0.45);
  font-size: 12px;
  min-width: 36px;
}

.ad-film-title {
  font-weight: 600;
  flex: 1;
  color: #1e293b;
}

.ad-film-role {
  font-size: 12px;
  color: rgba(15, 23, 42, 0.50);
}

/* ── Comments ── */
.ad-count-badge {
  background: rgba(15, 23, 42, 0.08);
  border-radius: 999px;
  padding: 1px 7px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.ad-comment-form {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.ad-input {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  min-width: 0;
}

.ad-input::placeholder {
  color: rgba(15, 23, 42, 0.38);
}

.ad-input-sm {
  width: 52px;
}

.ad-input-flex {
  flex: 1;
  min-width: 120px;
}

.ad-submit-btn {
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

.ad-submit-btn:hover {
  background: rgba(15, 23, 42, 0.14);
}

.ad-comment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.ad-comment-item {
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

.ad-star-rating {
  color: #f59e0b;
  font-size: 12px;
}

.ad-comment-text {
  flex: 1;
  min-width: 0;
}

.ad-time {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.38);
  white-space: nowrap;
}
</style>
