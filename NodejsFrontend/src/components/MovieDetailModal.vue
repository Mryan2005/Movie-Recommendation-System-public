<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import ContentFeedback from './ContentFeedback.vue'
import { useComments } from '../composables/useComments'
import { useDetailResize } from '../composables/useDetailResize'
import { useFavorites } from '../composables/useFavorites'
import { useMoviePlaylists } from '../composables/useMoviePlaylists'
import { getMovie } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { buildMovieDetail } from '../utils/profileMapping'

type Id = number | string

interface MovieDetails {
  id?: number
  title: string
  originalTitle?: string
  year?: string
  duration?: string
  director?: string
  country?: string
  language?: string
  releaseDate?: string
  movieTags?: string
  genres: string[]
  image: string
  summary: string
  cast?: { id?: number | null; name: string; image: string; role: string }[]
}

interface Props {
  movieId?: Id
  fallbackMovie?: Partial<MovieDetails> & { title: string; image: string; genre?: string; type?: string }
  showMovieTags?: boolean
  openInNewTab?: boolean
  compact?: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; 'playlist-added': [listId: Id] }>()

const auth = useAuthStore()
const { modalStyle, startResize } = useDetailResize()
const detailMovieLoading = ref(Boolean(props.movieId))
const catalogMovie = ref<MovieDetails | null>(null)

// 自定义影片只保存在个人资料中，没有可用于评论、收藏或纠错的影片 ID。
const detailMovie = computed<MovieDetails | null>(() => {
  if (props.movieId || !props.fallbackMovie) return catalogMovie.value
  const { genre, type, summary } = props.fallbackMovie
  return {
    ...props.fallbackMovie,
    genres: [genre, type].filter((value): value is string => Boolean(value)),
    summary: summary || '暂无简介。',
  }
})
const compactFields = computed(() => {
  const movie = detailMovie.value
  if (!movie) return []
  return [
    ['原名', movie.originalTitle],
    ['年份', movie.year],
    ['时长', movie.duration],
    ['地区', movie.country],
    ['语言', movie.language],
    ['导演', movie.director],
  ].filter(([, value]) => value)
})

const {
  isFavorited, favoriteLoading, favoriteMessage, favoriteError,
  checkFavoriteStatus, addToFavorites, removeFromFavorites,
} = useFavorites('movie', catalogMovie)
const {
  showPlaylistPicker, userMovieLists, playlistLoading, playlistMessage,
  playlistError, togglePlaylistPicker, addToPlaylist,
} = useMoviePlaylists(catalogMovie)
const {
  comments, commentError, newComment, sortMode, loadComments, setSort, toggleLike,
  deleteComment, submitComment, currentUserId,
} = useComments('movie', () => catalogMovie.value?.id)

const addMovieToList = async (list: { id: Id; name: string }) => {
  if (await addToPlaylist(list.id, list.name)) emit('playlist-added', list.id)
}

// 每次选片都挂载独立弹窗，关闭后不再发起评论和收藏请求。
let closed = false
onBeforeUnmount(() => { closed = true })
onMounted(async () => {
  if (!props.movieId) return
  try {
    const data = await getMovie(props.movieId)
    if (closed) return
    catalogMovie.value = buildMovieDetail(data)
  } catch {
    return
  } finally {
    detailMovieLoading.value = false
  }
  loadComments()
  if (!props.compact) checkFavoriteStatus()
})
</script>

<template>
  <div class="detail-backdrop detail-layer" :class="{ compact }" @click.self="emit('close')">
    <div class="detail-modal movie-detail-modal" :style="compact ? undefined : modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="emit('close')">
        <span aria-hidden="true">×</span>
      </button>

      <div v-if="detailMovieLoading" class="md-loading">加载中...</div>
      <template v-else-if="detailMovie">
        <div class="md-inner">
          <div class="md-left">
            <div class="md-poster" :style="{ backgroundImage: `url(${detailMovie.image})` }"></div>
            <template v-if="compact">
              <h3 class="md-name">{{ detailMovie.title }}</h3>
              <RouterLink v-if="movieId" :to="`/movie-detail/${detailMovie.id}`" class="md-page-link">在页面中查看</RouterLink>
            </template>
            <div class="md-genre-tags">
              <span v-for="g in detailMovie.genres" :key="g" class="md-tag">{{ g }}</span>
            </div>
            <div v-if="movieId && !compact && auth.isLoggedIn.value" class="detail-actions">
              <button
                v-if="isFavorited"
                class="ghost-btn tiny danger"
                type="button"
                :disabled="favoriteLoading"
                @click="removeFromFavorites"
              >
                {{ favoriteLoading ? '处理中...' : '取消喜欢' }}
              </button>
              <button
                v-else
                class="ghost-btn tiny"
                type="button"
                :disabled="favoriteLoading"
                @click="addToFavorites"
              >
                {{ favoriteLoading ? '处理中...' : '看过且喜欢' }}
              </button>
              <div class="playlist-picker-wrapper">
                <button class="ghost-btn tiny" type="button" :disabled="playlistLoading" @click="togglePlaylistPicker">
                  {{ playlistLoading ? '添加中...' : '添加到片单 ▾' }}
                </button>
                <div v-if="showPlaylistPicker" class="playlist-dropdown">
                  <div v-if="!userMovieLists.length" class="playlist-empty">
                    暂无片单，<RouterLink to="/movie-list">去创建</RouterLink>
                  </div>
                  <div
                    v-for="list in userMovieLists"
                    :key="list.id"
                    class="playlist-option"
                    @click="addMovieToList(list)"
                  >
                    <span>{{ list.name }}</span>
                    <span class="playlist-count">{{ (list.items || []).length }} 部</span>
                  </div>
                  <div class="playlist-footer">
                    <RouterLink to="/movie-list">+ 创建新片单</RouterLink>
                  </div>
                </div>
              </div>
              <p v-if="favoriteMessage" class="alert success">{{ favoriteMessage }}</p>
              <p v-if="favoriteError" class="alert error">{{ favoriteError }}</p>
              <p v-if="playlistMessage" class="alert success">{{ playlistMessage }}</p>
              <p v-if="playlistError" class="alert error">{{ playlistError }}</p>
            </div>
          </div>
          <div class="md-right">
            <template v-if="compact">
              <div v-if="compactFields.length" class="md-compact-fields">
                <div v-for="[label, value] in compactFields" :key="label">
                  <span>{{ label }}</span>
                  <span>{{ value }}</span>
                </div>
              </div>
              <h4 class="md-section-head">剧情简介</h4>
              <p class="md-synopsis">{{ detailMovie.summary }}</p>
            </template>
            <template v-else>
              <div class="md-title-block">
                <div class="md-title-row">
                  <h2 class="md-title">{{ detailMovie.title }}</h2>
                  <RouterLink
                    v-if="movieId"
                    :to="`/movie-detail/${detailMovie.id}`"
                    :target="openInNewTab ? '_blank' : undefined"
                    class="md-fullpage-link"
                    title="在独立页面查看"
                  >🔗</RouterLink>
                </div>
                <p v-if="detailMovie.originalTitle" class="md-original-title">{{ detailMovie.originalTitle }}</p>
                <div class="md-meta">
                  <span v-if="detailMovie.year">{{ detailMovie.year }}</span>
                  <span v-if="detailMovie.duration">{{ detailMovie.duration }}</span>
                  <span v-if="detailMovie.country">{{ detailMovie.country }}</span>
                  <span v-if="detailMovie.language">{{ detailMovie.language }}</span>
                </div>
              </div>
              <div class="md-info">
                <p v-if="detailMovie.director"><span class="info-label">导演</span>{{ detailMovie.director }}</p>
                <p v-if="detailMovie.releaseDate"><span class="info-label">上映</span>{{ detailMovie.releaseDate }}</p>
                <p v-if="showMovieTags && detailMovie.movieTags"><span class="info-label">AI推断</span>{{ detailMovie.movieTags }}</p>
                <p class="md-synopsis">{{ detailMovie.summary }}</p>
              </div>
              <ContentFeedback
                v-if="movieId"
                class="md-feedback-section"
                type="movie"
                :item="detailMovie"
              />
            </template>

            <div v-if="detailMovie.cast?.length" class="md-cast">
              <h4 class="md-section-head">主演</h4>
              <div class="md-cast-list">
                <div v-for="actor in detailMovie.cast" :key="actor.name" class="md-cast-item">
                  <RouterLink v-if="actor.id" :to="`/actor-detail/${actor.id}`" class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></RouterLink>
                  <div v-else class="md-cast-thumb" :style="{ backgroundImage: `url(${actor.image})` }"></div>
                  <div class="md-cast-name">{{ actor.name }}</div>
                  <div class="md-cast-role">{{ actor.role }}</div>
                </div>
              </div>
            </div>
            <div v-if="movieId" class="ad-comments">
              <h4 class="md-section-head">观众评论 <span class="ad-count-badge">{{ comments.length }}</span></h4>
              <span class="ad-sort-tabs">
                <button :class="['ad-sort-tab', { active: sortMode === 'newest' }]" @click="setSort('newest')">最新</button>
                <button :class="['ad-sort-tab', { active: sortMode === 'hottest' }]" @click="setSort('hottest')">最热</button>
              </span>
              <div v-if="auth.isLoggedIn.value" class="ad-comment-form">
                <input v-model.number="newComment.rating" type="number" min="1" max="5" placeholder="1-5" class="ad-input ad-input-sm" />
                <input v-model="newComment.text" placeholder="写下你的想法…" class="ad-input ad-input-flex" @keyup.enter="submitComment" />
                <button class="ad-submit-btn" type="button" @click="submitComment">发布</button>
              </div>
              <p v-else class="muted ad-login-hint"><RouterLink to="/login">登录</RouterLink> 后即可发表评论</p>
              <p v-if="commentError" class="alert error" role="alert">{{ commentError }}</p>
              <ul class="ad-comment-list">
                <li v-for="c in comments" :key="c.id" class="ad-comment-item">
                  <RouterLink v-if="c.userId" :to="`/users/${c.userId}`" class="ad-comment-user">
                    <strong>{{ c.user }}</strong>
                  </RouterLink>
                  <strong v-else>{{ c.user }}</strong>
                  <span class="ad-star-rating">{{ '★'.repeat(Number(c.rating)) }}</span>
                  <span v-if="c.sentiment" class="sentiment-dot">{{ c.sentiment === 'positive' ? '😊' : c.sentiment === 'negative' ? '😞' : '😐' }}</span>
                  <span v-if="c.emotionTag" class="emotion-tags">
                    <span v-for="tag in c.emotionTag.split(',')" :key="tag" class="emotion-tag">{{ tag }}</span>
                  </span>
                  <span class="ad-comment-text">{{ c.text }}</span>
                  <button class="ad-like-btn" :class="{ liked: c.liked }" @click="toggleLike(c)" :title="c.liked ? '取消点赞' : '点赞'">
                    {{ c.liked ? '❤️' : '🤍' }} {{ c.likesCount || '' }}
                  </button>
                  <button v-if="currentUserId === c.userId" class="ad-delete-btn" @click="deleteComment(c)" title="删除评论">🗑</button>
                  <span class="ad-time">{{ c.time }}</span>
                </li>
              </ul>
            </div>
          </div>
        </div>
      </template>
      <p v-else class="md-loading">暂无电影详情</p>

      <div v-if="!compact" class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.movie-detail-modal {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* ── Movie detail in modal ── */
.md-inner {
  display: flex;
  gap: 16px;
  height: 100%;
  padding-top: 8px;
  overflow: hidden;
}

.md-loading {
  padding: 16px;
  font-weight: 600;
  color: rgba(15, 23, 42, 0.7);
}

.md-left {
  width: 180px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-poster {
  width: 120px;
  height: 172px;
  border-radius: 10px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 2px solid rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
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
  font-size: 11px;
  color: #334155;
}

.md-right {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-right: 4px;
  scrollbar-width: thin;
  scrollbar-color: rgba(15, 23, 42, 0.2) transparent;
}

.md-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.md-title {
  margin: 0 0 2px;
  font-size: 20px;
  font-weight: 800;
  color: #0f172a;
}

.md-fullpage-link {
  flex-shrink: 0;
  font-size: 15px;
  text-decoration: none;
  opacity: 0.5;
  transition: opacity 0.15s;
  line-height: 1;
  padding: 2px;
}

.md-fullpage-link:hover {
  opacity: 1;
}

.md-original-title {
  margin: 0 0 6px;
  font-size: 12px;
  color: rgba(15, 23, 42, 0.5);
}

.md-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12px;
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
  line-height: 1.65;
  color: rgba(15, 23, 42, 0.70) !important;
  white-space: pre-wrap;
}

.md-section-head {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 6px;
}

/* ── Cast ── */
.md-cast {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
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
  width: 64px;
  text-align: center;
}

.md-cast-thumb {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  display: block;
}

.md-cast-name {
  font-size: 11px;
  font-weight: 600;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 64px;
}

.md-cast-role {
  font-size: 10px;
  color: rgba(15, 23, 42, 0.50);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 64px;
}

/* ── Comments ── */
.ad-comments { padding-top: 10px; }
.ad-login-hint { margin-bottom: 10px; }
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

/* ── Actions (favorite / playlist) ── */
.detail-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}
.detail-actions .alert { font-size: 12px; }
.playlist-picker-wrapper {
  position: relative;
}
.playlist-dropdown {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: 6px;
  background: #fff;
  border: 1px solid var(--border, #e2e8f0);
  border-radius: 10px;
  box-shadow: 0 8px 24px rgba(0,0,0,0.12);
  min-width: 200px;
  max-height: 260px;
  overflow-y: auto;
  z-index: 100;
  padding: 6px;
}
.playlist-option {
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
}
.playlist-option:hover {
  background: #f1f5f9;
}
.playlist-count {
  font-size: 12px;
  color: var(--muted, #94a3b8);
}
.playlist-empty {
  padding: 8px 10px;
  font-size: 13px;
  color: var(--muted, #94a3b8);
}
.playlist-footer {
  padding: 8px 10px;
  border-top: 1px solid var(--border, #e2e8f0);
  font-size: 13px;
  margin-top: 4px;
}
.playlist-footer a {
  color: var(--primary, #3b82f6);
  text-decoration: none;
}

/* ── Feedback section ── */
.md-feedback-section {
  border-top: 1px solid rgba(15, 23, 42, 0.10);
  padding-top: 10px;
}

/* 片单详情使用固定布局，保留左侧标题和分行的影片信息。 */
.compact .md-left { width: 200px; }
.compact .md-poster { width: 130px; height: 170px; border-radius: 12px; }
.md-name { margin: 0; font-size: 18px; text-align: center; }
.md-page-link { font-size: 12px; color: #2563eb; text-underline-offset: 2px; }
.md-compact-fields {
  display: grid;
  gap: 4px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.10);
}
.md-compact-fields > div {
  display: flex;
  justify-content: space-between;
  gap: 6px;
  font-size: 12px;
}
.md-compact-fields span:first-child {
  color: rgba(15, 23, 42, 0.45);
  flex-shrink: 0;
}
.compact .md-synopsis { margin: 0; font-size: 13px; }
</style>
