<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/authStore'
import { getActor, getAnimeCharacterMovies } from '../../services/authApi'
import { buildActorDetail, formatFilmRole } from '../../utils/profileMapping'
import { useDetailResize } from '../../composables/useDetailResize'
import { useFavorites } from '../../composables/useFavorites'
import { useComments } from '../../composables/useComments'
import ContentFeedback from '../ContentFeedback.vue'

interface ProfileItem {
  id?: number
  name: string
  image: string
  attributes?: string
  summary?: string
  description?: string
  examples?: string[]
}

const props = defineProps<{
  type: 'actor' | 'role' | 'cos' | 'language'
  item: ProfileItem
}>()
const emit = defineEmits<{ close: [] }>()
const auth = useAuthStore()
const { modalStyle, startResize } = useDetailResize()
const detailActor = ref<ReturnType<typeof buildActorDetail> | null>(null)
const detailActorLoading = ref(false)
const detailRoleMovies = ref<{ id: number; title: string }[]>([])
const isActor = computed(() => props.type === 'actor')
const isRole = computed(() => props.type === 'role' || props.type === 'cos')
const target = computed(() => detailActor.value || props.item)

const {
  isFavorited, favoriteLoading, favoriteMessage, favoriteError,
  checkFavoriteStatus, addToFavorites, removeFromFavorites,
} = useFavorites(() => props.type, () => props.item, { profile: true })
const {
  comments, commentsLoading, newComment, sortMode, loadComments, setSort,
  toggleLike, deleteComment, submitComment, currentUserId, commentError,
} = useComments('character', () => props.item.id)

onMounted(async () => {
  const id = props.item.id
  if (!id) return
  checkFavoriteStatus()
  if (isActor.value) {
    detailActorLoading.value = true
    try {
      detailActor.value = buildActorDetail(await getActor(id), { profile: true })
    } catch {
      detailActor.value = null
    } finally {
      detailActorLoading.value = false
    }
  } else if (isRole.value) {
    loadComments()
    try {
      detailRoleMovies.value = (await getAnimeCharacterMovies(id)) || []
    } catch {
      detailRoleMovies.value = []
    }
  }
})
</script>

<template>
  <div class="detail-backdrop detail-layer" @click.self="emit('close')">
    <div class="detail-modal pd-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="emit('close')">
        <span aria-hidden="true">×</span>
      </button>
      <div class="pd-inner">
        <div class="pd-left">
          <div class="pd-photo" :style="{ backgroundImage: `url(${target.image})` }"></div>
          <h3 class="pd-name">{{ target.name || item.name }}</h3>
          <div v-if="auth.isLoggedIn.value && item.id && (isActor || isRole)" class="pd-actions">
            <button
              v-if="isFavorited"
              class="ghost-btn tiny danger"
              type="button"
              :disabled="favoriteLoading"
              @click="removeFromFavorites"
            >
              {{ favoriteLoading ? '处理中...' : '取消收藏' }}
            </button>
            <button
              v-else
              class="ghost-btn tiny"
              type="button"
              :disabled="favoriteLoading"
              @click="addToFavorites"
            >
              {{ favoriteLoading ? '添加中...' : isActor ? '添加到喜欢的演员' : '添加到喜欢的角色' }}
            </button>
            <p v-if="favoriteMessage" class="alert success">{{ favoriteMessage }}</p>
            <p v-if="favoriteError" class="alert error">{{ favoriteError }}</p>
          </div>
          <div v-if="detailRoleMovies.length" class="pd-identity">
            <div class="pd-id-row">
              <span class="pd-id-label">来源</span>
              <span>
                <RouterLink v-for="movie in detailRoleMovies" :key="movie.id" :to="`/movie/${movie.id}`" class="pd-link">
                  {{ movie.title }}
                </RouterLink>
              </span>
            </div>
          </div>
        </div>
        <div class="pd-right">
          <template v-if="isActor">
            <div v-if="detailActorLoading" class="md-loading">加载中...</div>
            <template v-else-if="detailActor">
              <p v-if="detailActor.enName" class="pd-en-name">{{ detailActor.enName }}</p>
              <div v-if="detailActor.nationality || detailActor.birthdate || detailActor.birthplace || detailActor.occupation" class="pd-info-list">
                <div v-if="detailActor.nationality" class="pd-info-row">
                  <span class="pd-info-label">国籍</span>
                  <span>{{ detailActor.nationality }}</span>
                </div>
                <div v-if="detailActor.birthdate" class="pd-info-row">
                  <span class="pd-info-label">生日</span>
                  <span>{{ detailActor.birthdate }}</span>
                </div>
                <div v-if="detailActor.birthplace" class="pd-info-row">
                  <span class="pd-info-label">出生地</span>
                  <span>{{ detailActor.birthplace }}</span>
                </div>
                <div v-if="detailActor.occupation" class="pd-info-row">
                  <span class="pd-info-label">职业</span>
                  <span>{{ detailActor.occupation }}</span>
                </div>
              </div>
              <div v-if="detailActor.highlights?.length" class="pd-section">
                <div class="pd-tags">
                  <span v-for="tag in detailActor.highlights" :key="tag" class="pd-tag">{{ tag }}</span>
                </div>
              </div>
              <div class="pd-section pd-section-sep">
                <h4 class="pd-section-head">简介</h4>
                <p class="pd-body-text">{{ detailActor.bio }}</p>
              </div>
              <div v-if="detailActor.films?.length" class="pd-section">
                <h4 class="pd-section-head">代表作品</h4>
                <ul class="pd-film-list">
                  <li v-for="film in detailActor.films" :key="film.title" class="pd-film-item">
                    <RouterLink v-if="film.movieId" :to="`/movie-detail/${film.movieId}`" class="pd-film-link">
                      <span class="pd-film-year">{{ film.year }}</span>
                      <span class="pd-film-title">{{ film.title }}</span>
                    </RouterLink>
                    <template v-else>
                      <span class="pd-film-year">{{ film.year }}</span>
                      <span class="pd-film-title">{{ film.title }}</span>
                    </template>
                    <span v-if="film.role" class="pd-film-role">{{ formatFilmRole(film.role) }}</span>
                  </li>
                </ul>
              </div>
            </template>
            <p v-else class="md-loading">暂无演员详情</p>
          </template>
          <template v-else-if="isRole">
            <div v-if="item.attributes" class="pd-section pd-section-sep">
              <h4 class="pd-section-head">角色属性</h4>
              <p class="pd-body-text">{{ item.attributes }}</p>
            </div>
            <div class="pd-section pd-section-sep">
              <h4 class="pd-section-head">角色简介</h4>
              <p class="pd-body-text">{{ item.summary || '暂无简介。' }}</p>
            </div>

            <!-- Character comments -->
            <div v-if="item.id" class="pd-comments">
              <h4 class="pd-section-head">角色评论 <span class="ad-count-badge">{{ comments.length }}</span></h4>
              <span class="ad-sort-tabs">
                <button :class="['ad-sort-tab', { active: sortMode === 'newest' }]" @click="setSort('newest')">最新</button>
                <button :class="['ad-sort-tab', { active: sortMode === 'hottest' }]" @click="setSort('hottest')">最热</button>
              </span>
              <div v-if="auth.isLoggedIn.value" class="ad-comment-form">
                <input v-model.number="newComment.rating" type="number" min="1" max="5" placeholder="1-5" class="ad-input ad-input-sm" />
                <input v-model="newComment.text" placeholder="写下你的想法…" class="ad-input ad-input-flex" @keyup.enter="submitComment" />
                <button class="ad-submit-btn" type="button" @click="submitComment">发布</button>
              </div>
              <p v-else class="muted login-note"><RouterLink to="/login">登录</RouterLink> 后即可发表评论</p>
              <p v-if="commentError" class="alert error">{{ commentError }}</p>
              <p v-if="commentsLoading" class="muted">加载中...</p>
              <ul v-else class="ad-comment-list">
                <li v-for="c in comments" :key="c.id" class="ad-comment-item">
                  <RouterLink v-if="c.userId" :to="`/users/${c.userId}`" class="ad-comment-user"><strong>{{ c.user }}</strong></RouterLink>
                  <strong v-else>{{ c.user }}</strong>
                  <span class="ad-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                  <span class="ad-comment-text">{{ c.text }}</span>
                  <button class="ad-like-btn" :class="{ liked: c.liked }" @click="toggleLike(c)" :title="c.liked ? '取消点赞' : '点赞'">
                    {{ c.liked ? '❤️' : '🤍' }} {{ c.likesCount || '' }}
                  </button>
                  <button v-if="currentUserId === c.userId" class="ad-delete-btn" @click="deleteComment(c)" title="删除评论">🗑</button>
                  <span class="ad-time">{{ c.time }}</span>
                </li>
              </ul>
            </div>
          </template>
          <template v-else>
            <div class="pd-section pd-section-sep">
              <h4 class="pd-section-head">关于{{ item.name }}</h4>
              <p class="pd-body-text">{{ item.description || '暂无介绍。' }}</p>
            </div>
            <div v-if="item.examples?.length" class="pd-section">
              <h4 class="pd-section-head">代表作品</h4>
              <ul class="pd-example-list">
                <li v-for="ex in item.examples" :key="ex" class="pd-example-item">{{ ex }}</li>
              </ul>
            </div>
          </template>

          <ContentFeedback
            v-if="item.id && (isActor || isRole)"
            class="md-feedback-section"
            :type="isActor ? 'actor' : 'character'"
            :item="target"
            :placeholder="isActor ? '请描述内容中的错误，例如：姓名有误、信息不正确…' : '请描述内容中的错误…'"
          />
        </div>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.login-note { margin-bottom: 10px; }

/* ── Profile detail modal — two-column layout ── */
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

/* ── Left column ── */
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

.pd-photo {
  width: 130px;
  height: 170px;
  border-radius: 12px;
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

.pd-identity {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
  padding: 8px 0;
}

.pd-id-row {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.80);
  justify-content: space-between;
  align-items: flex-start;
}

.pd-id-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}

.pd-link {
  color: #2563eb;
  text-decoration: underline;
  text-underline-offset: 2px;
  font-size: 12px;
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

/* ── Right column ── */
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

.pd-body-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(15, 23, 42, 0.60);
  white-space: pre-wrap;
}

/* ── Film list (actor detail) ── */
.pd-film-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pd-film-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}

.pd-film-year {
  font-size: 11px;
  color: rgba(15, 23, 42, 0.40);
  flex-shrink: 0;
  min-width: 32px;
}

.pd-film-title {
  font-weight: 600;
  color: #0f172a;
}

/* ── Language example list ── */
.pd-example-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pd-example-item {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.05);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 12px;
  color: #334155;
}

.md-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.ad-count-badge {
  background: rgba(15, 23, 42, 0.08); border-radius: 999px; padding: 1px 7px;
  font-size: 12px; font-weight: 600; color: #334155;
}
.ad-comment-form { display: flex; gap: 6px; margin-bottom: 10px; flex-wrap: wrap; }
.ad-input {
  padding: 6px 10px; border-radius: 8px; border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04); color: #1e293b; font-size: 13px; outline: none; min-width: 0;
}
.ad-input::placeholder { color: rgba(15, 23, 42, 0.38); }
.ad-input-sm { width: 52px; }
.ad-input-flex { flex: 1; min-width: 120px; }
.ad-submit-btn {
  padding: 6px 14px; border-radius: 8px; border: 1px solid rgba(15, 23, 42, 0.14);
  background: rgba(15, 23, 42, 0.08); color: #1e293b; font-weight: 700; font-size: 13px;
  cursor: pointer; transition: background 0.15s ease;
}
.ad-submit-btn:hover { background: rgba(15, 23, 42, 0.14); }
.ad-comment-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 8px; }
.ad-comment-item {
  background: rgba(15, 23, 42, 0.04); border-radius: 8px; padding: 8px 10px;
  font-size: 13px; color: rgba(15, 23, 42, 0.80); display: flex; flex-wrap: wrap; gap: 6px; align-items: center;
}
.ad-star-rating { color: #f59e0b; font-size: 12px; }
.ad-comment-text { flex: 1; min-width: 0; }
.ad-time { font-size: 11px; color: rgba(15, 23, 42, 0.38); white-space: nowrap; }
.ad-sort-tabs { display: flex; gap: 2px; margin-left: auto; }
.ad-sort-tab {
  padding: 2px 10px; border-radius: 999px; border: 1px solid rgba(15, 23, 42, 0.12);
  background: transparent; color: rgba(15, 23, 42, 0.55); font-size: 12px; cursor: pointer;
  transition: all 0.15s;
}
.ad-sort-tab.active { background: rgba(15, 23, 42, 0.08); color: #0f172a; font-weight: 600;
  border-color: rgba(15, 23, 42, 0.2); }
.ad-sort-tab:hover:not(.active) { background: rgba(15, 23, 42, 0.04); }
.ad-like-btn {
  background: none; border: none; cursor: pointer; font-size: 13px; padding: 2px 4px;
  opacity: 0.7; transition: opacity 0.15s;
}
.ad-like-btn:hover { opacity: 1; }
.ad-like-btn.liked { opacity: 1; }
.ad-comment-user { color: inherit; text-decoration: none; }
.ad-comment-user:hover { color: #2563eb; text-decoration: underline; }
.ad-delete-btn { background: none; border: none; cursor: pointer; font-size: 12px; opacity: 0.4; transition: opacity 0.15s; padding: 2px; }
.ad-delete-btn:hover { opacity: 1; }

.pd-right .md-feedback-section {
  border-top: none;
  padding-top: 6px;
}
.pd-comments {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}
/* ── PD actions ── */
.pd-actions {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
}
.pd-actions > .ghost-btn.tiny {
  width: 100%;
  text-align: center;
}

/* ── Actor detail ── */
.pd-en-name {
  font-size: 14px;
  color: rgba(15, 23, 42, 0.5);
  margin: 0 0 4px;
}
.pd-info-list {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 13px;
  color: rgba(15, 23, 42, 0.80);
}
.pd-info-row {
  display: flex;
  gap: 6px;
}
.pd-info-label {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
  min-width: 40px;
}
.pd-film-link {
  display: flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
  color: inherit;
}
.pd-film-link:hover .pd-film-title {
  color: #2563eb;
  text-decoration: underline;
}
.pd-film-role {
  color: rgba(15, 23, 42, 0.45);
  font-size: 12px;
  white-space: nowrap;
}
</style>
