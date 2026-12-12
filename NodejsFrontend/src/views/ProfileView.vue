<script setup>
import { ref, computed, onMounted, watch, reactive, toRefs } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../stores/authStore'
import {
  getCurrentUser, updateUserSettings, listActors, listMovieListItems,
  getUserPreferences, updateUserPreferences, deleteMovieListItem,
} from '../services/authApi'
import { mapMovieLists, mapPreferences, buildPreferencePayload } from '../utils/preferences'
import { GENRE_OPTIONS, useGenres } from '../composables/useGenres'
import AddPreferenceModal from '../components/profile/AddPreferenceModal.vue'
import PreferenceStatsModal from '../components/profile/PreferenceStatsModal.vue'
import { createThumb, mapMovie, proxyImage } from '../utils/profileMapping'
import { useProfileLists } from '../composables/useProfileLists'
import ProfileListModal from '../components/profile/ProfileListModal.vue'
import ProfileDetailModal from '../components/profile/ProfileDetailModal.vue'
import MovieDetailModal from '../components/MovieDetailModal.vue'

const auth = useAuthStore()
const profile = reactive({
  id: null,
  username: '',
  nickname: '',
  email: '',
  sex: 0,
  age: 0,
  avatar: '',
  city: '',
  personalSignature: '',
  selfIntroduction: '',
  favoriteGenres: '',
  dislikedGenres: '',
})
const profileLoading = ref(false)
const profileError = ref('')
const profileSuccess = ref('')

const catalogActors = ref([])
const catalogLoading = ref(false)
const catalogError = ref('')
const preferences = reactive(mapPreferences())
const { favoriteActors, favoriteRoles, favoriteLanguages, likedMovies } = toRefs(preferences)
const userMovieLists = ref([])
const favorites = computed(() =>
  userMovieLists.value.map((list) => ({
    id: list.id,
    name: list.name,
    count: list.items.length,
    items: list.items,
  }))
)

const favoritesLoading = ref(false)
const favoritesError = ref('')
const favoritesSuccess = ref('')

const statsModal = ref(null)
const addModal = ref(null)
const showProfileEditor = ref(false)
const {
  selectedGenres: profileGenres, dislikedGenres: dislikedProfileGenres, resetGenres,
  toggleGenre: toggleProfileGenre, toggleDislikedGenre: toggleDislikedProfileGenre,
} = useGenres()

const showActorEditor = ref(false)
const showLanguageEditor = ref(false)
const showRoleEditor = ref(false)
const showMovieEditor = ref(false)

const expandedPlaylistId = ref(null)
const listPlaylistLoading = ref(false)
const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))
const visibleUserMovieLists = computed(() => favorites.value.slice(0, 3))

const profileDisplayName = computed(() => profile.nickname || profile.username || '用户')
const profileAvatar = computed(() => proxyImage(profile.avatar) || createThumb(profileDisplayName.value?.[0] || 'U'))
const genderLabel = computed(() => {
  if (profile.sex === 1) return '男'
  if (profile.sex === 2) return '女'
  return '保密'
})

const applyProfile = (data) => {
  if (!data) return
  profile.id = data.id ?? null
  profile.username = data.username ?? ''
  profile.nickname = data.nickname ?? ''
  profile.email = data.email ?? ''
  profile.sex = data.sex ?? 0
  profile.age = data.age ?? 0
  profile.avatar = data.avatar ?? ''
  profile.city = data.city ?? ''
  profile.personalSignature = data.personalSignature ?? ''
  profile.selfIntroduction = data.selfIntroduction ?? ''
  profile.favoriteGenres = data.favoriteGenres ?? ''
  profile.dislikedGenres = data.dislikedGenres ?? ''
  resetGenres(profile.favoriteGenres, profile.dislikedGenres)
}

const removeActor = (index) => favoriteActors.value.splice(index, 1)
const removeLanguage = (index) => favoriteLanguages.value.splice(index, 1)
const removeRole = (index) => favoriteRoles.value.splice(index, 1)
const removeMovie = (index) => likedMovies.value.splice(index, 1)

const loadProfile = async () => {
  if (!auth.state.token) return
  profileError.value = ''
  profileLoading.value = true
  try {
    const data = await getCurrentUser(auth.state.token, auth.state.tokenType)
    applyProfile(data)
    auth.updateUser(data)
  } catch (error) {
    profileError.value = error.message || '加载资料失败'
  } finally {
    profileLoading.value = false
  }
}

const submitProfile = async () => {
  if (!auth.state.token) return
  profileError.value = ''
  profileSuccess.value = ''
  profileLoading.value = true
  try {
    const payload = {
      nickname: profile.nickname,
      sex: profile.sex,
      age: profile.age,
      avatar: profile.avatar,
      city: profile.city,
      personalSignature: profile.personalSignature,
      selfIntroduction: profile.selfIntroduction,
      favoriteGenres: [...profileGenres.value].join('、'),
      dislikedGenres: [...dislikedProfileGenres.value].join('、'),
    }
    const data = await updateUserSettings(auth.state.token, payload, auth.state.tokenType)
    applyProfile(data)
    auth.updateUser(data)
    profileSuccess.value = '资料已更新'
    showProfileEditor.value = false
  } catch (error) {
    profileError.value = error.message || '更新资料失败'
  } finally {
    profileLoading.value = false
  }
}

const loadCatalogActors = async () => {
  catalogLoading.value = true
  catalogError.value = ''
  try {
    const response = await listActors(1, 100)
    catalogActors.value = response?.items || []
  } catch (error) {
    catalogError.value = error.message || '加载清单失败'
  } finally {
    catalogLoading.value = false
  }
}

const loadPreferences = async () => {
  if (!auth.state.token) return
  favoritesError.value = ''
  favoritesLoading.value = true
  try {
    const data = await getUserPreferences(auth.state.token, auth.state.tokenType)
    Object.assign(preferences, mapPreferences(data))
  } catch (error) {
    favoritesError.value = error.message || '加载偏好摘要失败'
  } finally {
    favoritesLoading.value = false
  }
}

const loadMovieLists = async () => {
  if (!auth.state.token) return
  try {
    const data = await listMovieListItems(auth.state.token, auth.state.tokenType)
    userMovieLists.value = mapMovieLists(data)
  } catch {
    userMovieLists.value = []
  }
}

const expandedPlaylist = computed(() => {
  if (!expandedPlaylistId.value) return null
  return userMovieLists.value.find((l) => l.id === expandedPlaylistId.value) || null
})

const togglePlaylistExpand = (listId) => {
  expandedPlaylistId.value = expandedPlaylistId.value === listId ? null : listId
}

const removePlaylistItem = async (itemId) => {
  if (!auth.state.token) return
  listPlaylistLoading.value = true
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    // 从本地数据中移除
    for (const list of userMovieLists.value) {
      const idx = list.items.findIndex((item) => item.id === itemId)
      if (idx >= 0) {
        list.items.splice(idx, 1)
        break
      }
    }
  } catch (error) {
    favoritesError.value = error.message || '从片单移除影片失败'
  } finally {
    listPlaylistLoading.value = false
  }
}

const savePreferences = async (successMessage, fallbackMessage) => {
  if (!auth.state.token) return
  favoritesError.value = ''
  favoritesSuccess.value = ''
  favoritesLoading.value = true
  try {
    await updateUserPreferences(auth.state.token, buildPreferencePayload(preferences), auth.state.tokenType)
    favoritesSuccess.value = successMessage
  } catch (error) {
    favoritesError.value = error.message || fallbackMessage
  } finally {
    favoritesLoading.value = false
  }
}

const preferenceLists = {
  actor: favoriteActors, role: favoriteRoles, movie: likedMovies, language: favoriteLanguages,
}
const { listModal, openList, closeList, detailModal, openDetail } = useProfileLists(preferenceLists)
const editingList = computed(() => ({
  actor: showActorEditor.value, role: showRoleEditor.value, movie: showMovieEditor.value,
})[listModal.value?.type])

function removePreferences(type, items) {
  const selected = new Set(items)
  const target = preferenceLists[type]
  target.value = target.value.filter((item) => !selected.has(item))
}

function addPreferences(type, items) {
  const target = preferenceLists[type].value
  const existing = new Set(target.map((item) => item.id))
  const additions = items.filter((item) => item.id == null || !existing.has(item.id))
  if (additions.length) {
    target.push(...additions)
    addModal.value = null
  }
}

watch(
  () => auth.state.user,
  (val) => {
    if (val) applyProfile(val)
  },
  { immediate: true }
)

onMounted(() => {
  loadProfile()
  loadCatalogActors()
  loadPreferences()
  loadMovieLists()
})
</script>

<template>
  <div class="two-column">
    <div class="panel">
      <header>
        <div class="row">
          <div
            class="avatar"
            :style="profileAvatar ? { backgroundImage: `url(${profileAvatar})`, color: '#fff', backgroundSize: 'cover' } : {}"
          >
          </div>
          <div>
            <strong>{{ profileDisplayName }}</strong>
            <p class="muted">{{ profile.email || '—' }}</p>
            <RouterLink v-if="profile.id" class="link" :to="`/users/${profile.id}`">查看公开主页</RouterLink>
          </div>
        </div>
        <button class="ghost-btn" type="button" @click="showProfileEditor = !showProfileEditor">
          {{ showProfileEditor ? '取消编辑' : '修改资料' }}
        </button>
      </header>
      <template v-if="showProfileEditor">
        <div class="form-grid">
          <div class="field">
            <label>昵称</label>
            <input v-model="profile.nickname" />
          </div>
          <div class="field">
            <label>城市</label>
            <input v-model="profile.city" />
          </div>
          <div class="field">
            <label>性别</label>
            <select v-model.number="profile.sex">
              <option :value="0">保密</option>
              <option :value="1">男</option>
              <option :value="2">女</option>
            </select>
          </div>
          <div class="field">
            <label>年龄</label>
            <input v-model.number="profile.age" type="number" min="0" max="150" />
          </div>
          <div class="field">
            <label>头像链接</label>
            <input v-model="profile.avatar" />
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>个性签名</label>
            <input v-model="profile.personalSignature" />
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>自我介绍</label>
            <textarea v-model="profile.selfIntroduction"></textarea>
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>喜欢的电影题材（可多选）</label>
            <div class="genre-chips">
              <button
                v-for="genre in GENRE_OPTIONS"
                :key="genre"
                type="button"
                class="genre-chip"
                :class="{ active: profileGenres.has(genre) }"
                @click="toggleProfileGenre(genre)"
              >
                {{ genre }}
              </button>
            </div>
            <p class="muted">已选：{{ [...profileGenres].join('、') || '未选择' }}</p>
          </div>
          <div class="field" style="grid-column: 1 / -1">
            <label>不喜欢的电影题材（可多选）</label>
            <div class="genre-chips">
              <button
                v-for="genre in GENRE_OPTIONS"
                :key="genre"
                type="button"
                class="genre-chip dislike-chip"
                :class="{ active: dislikedProfileGenres.has(genre), liked: profileGenres.has(genre) }"
                @click="toggleDislikedProfileGenre(genre)"
              >
                {{ genre }}
              </button>
            </div>
            <p class="muted">已选：{{ [...dislikedProfileGenres].join('、') || '未选择' }}</p>
          </div>
        </div>
        <div class="form-actions">
          <button class="primary-btn" type="button" :disabled="profileLoading" @click="submitProfile">
            {{ profileLoading ? '保存中...' : '保存资料' }}
          </button>
        </div>
        <p v-if="profileError" class="alert error">{{ profileError }}</p>
        <p v-if="profileSuccess" class="alert success">{{ profileSuccess }}</p>
      </template>
      <div v-else class="profile-display">
        <div class="display-row"><span class="display-label">用户名</span><span>{{ profile.username || '—' }}</span></div>
        <div class="display-row"><span class="display-label">性别</span><span>{{ genderLabel }}</span></div>
        <div class="display-row"><span class="display-label">年龄</span><span>{{ profile.age || '—' }}</span></div>
        <div class="display-row"><span class="display-label">城市</span><span>{{ profile.city || '—' }}</span></div>
        <div class="display-row"><span class="display-label">个性签名</span><span>{{ profile.personalSignature || '—' }}</span></div>
        <div class="display-row"><span class="display-label">头像</span><span class="display-ellipsis">{{ profile.avatar || '—' }}</span></div>
        <div class="display-row"><span class="display-label">自我介绍</span><span>{{ profile.selfIntroduction || '—' }}</span></div>
        <div class="display-row"><span class="display-label">喜欢的电影题材</span><span>{{ profile.favoriteGenres || '—' }}</span></div>
        <div class="display-row"><span class="display-label">不喜欢的电影题材</span><span>{{ profile.dislikedGenres || '—' }}</span></div>
      </div>
    </div>

    <div class="panel">
      <header>
        <div>偏好摘要</div>
      </header>
      <p v-if="catalogLoading" class="muted">偏好清单加载中...</p>
      <p v-if="catalogError" class="alert error">{{ catalogError }}</p>
      <p v-if="favoritesError" class="alert error">{{ favoritesError }}</p>
      <p v-if="favoritesSuccess" class="alert success">{{ favoritesSuccess }}</p>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的演员</h4>
          <div class="section-actions">
            <button v-if="favoriteActors.length > 10" class="ghost-btn tiny" type="button" @click="openList('actor')">显示全部</button>
            <button v-if="showActorEditor" class="ghost-btn tiny" type="button" @click="addModal = 'actor'">添加</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的演员', '更新演员收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showActorEditor = !showActorEditor">
              {{ showActorEditor ? '取消编辑' : '编辑' }}
            </button>
          </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="actor in visibleActors"
            :key="actor.item.name"
            class="pill-card"
            :title="`演员：${actor.item.name}`"
            role="button"
            tabindex="0"
            @click="openDetail('actor', actor.item)"
          >
            <div class="thumb small" :style="{ backgroundImage: `url(${actor.item.image})` }"></div>
            <span>{{ actor.item.name }}</span>
            <button v-if="showActorEditor" class="ghost-btn tiny" type="button" @click.stop="removeActor(actor.idx)">移除</button>
          </div>
        </div>
      </div>
      <div class="mini-card">
        <div class="section-head">
          <h4>喜欢的语种</h4>
          <div class="section-actions">
            <button v-if="showLanguageEditor" class="ghost-btn tiny" type="button" @click="addModal = 'language'">添加</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的语种', '更新语种收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showLanguageEditor = !showLanguageEditor">
              {{ showLanguageEditor ? '取消编辑' : '编辑' }}
            </button>
          </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="(lang, index) in favoriteLanguages"
            :key="lang.name"
            class="pill-card"
            :title="`语种：${lang.name}`"
          >
            <span>{{ lang.name }}</span>
            <button v-if="showLanguageEditor" class="ghost-btn tiny" type="button" @click.stop="removeLanguage(index)">移除</button>
          </div>
        </div>
      </div>
      <div class="mini-card">
        <div class="section-head stats-anchor">
          <h4>喜欢的角色</h4>
          <div class="section-actions">
            <button v-if="favoriteRoles.length > 10" class="ghost-btn tiny" type="button" @click="openList('role')">
              显示全部
            </button>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click="addModal = 'role'">添加</button>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click="addModal = 'customRole'">自定义</button>
            <button
              class="ghost-btn tiny"
              type="button"
              :disabled="favoritesLoading"
              @click="savePreferences('已更新喜欢的角色', '更新角色收藏失败')"
            >
              保存
            </button>
            <button class="ghost-btn tiny" type="button" @click="showRoleEditor = !showRoleEditor">
              {{ showRoleEditor ? '取消编辑' : '编辑' }}
            </button>
          <button class="ghost-btn tiny" type="button" @click="statsModal = 'role'">
            查看统计
          </button>
        </div>
        </div>
        <div class="avatar-grid">
          <div
            v-for="role in visibleRoles"
            :key="role.item.name"
            class="pill-card"
            :title="`角色：${role.item.name} · 来自：${role.item.from}`"
            role="button"
            tabindex="0"
            @click="openDetail('role', role.item)"
          >
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
            </div>
            <button v-if="showRoleEditor" class="ghost-btn tiny" type="button" @click.stop="removeRole(role.idx)">移除</button>
          </div>
        </div>
      </div>
      <div class="section-title stats-anchor" style="margin-top: 16px">
        <div>
          <h2>看过且喜欢的影视</h2>
          <p>影视列表 & 数据统计</p>
        </div>
        <div class="section-actions">
          <button v-if="likedMovies.length > 5" class="ghost-btn tiny" type="button" @click="openList('movie')">
            显示全部
          </button>
          <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click="addModal = 'movie'">添加</button>
          <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click="addModal = 'customMovie'">自定义</button>
          <button
            class="ghost-btn tiny"
            type="button"
            :disabled="favoritesLoading"
            @click="savePreferences('已更新喜欢的影视', '更新影视收藏失败')"
          >
            保存
          </button>
          <button class="ghost-btn tiny" type="button" @click="showMovieEditor = !showMovieEditor">
            {{ showMovieEditor ? '取消编辑' : '编辑' }}
          </button>
          <button class="ghost-btn tiny" type="button" @click="statsModal = 'movie'">
            查看统计
          </button>
        </div>
      </div>
      <ul class="list">
        <li
          v-for="movie in visibleMovies"
          :key="movie.item.title"
          class="list-item"
          :title="`${movie.item.title} · ${movie.item.genre} · ${movie.item.language} · ${movie.item.type}`"
          role="button"
          tabindex="0"
          @click="openDetail('movie', movie.item)"
        >
          <div class="row">
            <div class="thumb large" :style="{ backgroundImage: `url(${movie.item.image})` }"></div>
            <div>
              <strong>{{ movie.item.title }}</strong>
              <p class="muted">{{ movie.item.genre }} · {{ movie.item.language }} · {{ movie.item.type }}</p>
            </div>
          </div>
          <div class="inline-actions">
            <span class="status-dot success"></span>
            <button v-if="showMovieEditor" class="ghost-btn tiny" type="button" @click.stop="removeMovie(movie.idx)">移除</button>
          </div>
        </li>
      </ul>

      <div class="section-title" style="margin-top: 16px">
        <div>
          <h2>我的片单</h2>
          <p>默认显示前 3 个片单</p>
        </div>
        <div class="section-actions">
          <RouterLink v-if="favorites.length" class="ghost-btn tiny" to="/movie-list">
            查看全部
          </RouterLink>
        </div>
      </div>
      <div class="list">
        <div v-for="list in visibleUserMovieLists" :key="list.id">
          <div class="list-item" role="button" tabindex="0" @click="togglePlaylistExpand(list.id)">
            <div style="flex:1;">
              <strong>{{ list.name }}</strong>
              <p class="muted">{{ list.count }} 部影视</p>
            </div>
            <span class="status-dot success"></span>
          </div>

          <!-- 展开的影视列表 -->
          <div v-if="expandedPlaylistId === list.id" class="playlist-expand">
            <div v-if="expandedPlaylist && expandedPlaylist.items.length" class="playlist-movies">
              <div
                v-for="item in expandedPlaylist.items"
                :key="item.id"
                class="playlist-movie-item"
              >
                <div class="playlist-movie-link" role="button" tabindex="0" @click="openDetail('movie', item.movie)">
                  <div
                    class="playlist-movie-poster"
                    :style="{ backgroundImage: `url(${mapMovie(item.movie || {}).image})` }"
                  ></div>
                  <div class="playlist-movie-info">
                    <strong>{{ item.movie?.title || '未知' }}</strong>
                    <span class="muted">{{ item.movie?.genre || '' }} · {{ item.movie?.mainType || '' }}</span>
                    <span v-if="item.note" class="muted">📝 {{ item.note }}</span>
                  </div>
                </div>
                <button
                  class="ghost-btn tiny danger"
                  type="button"
                  :disabled="listPlaylistLoading"
                  @click.stop="removePlaylistItem(item.id)"
                >
                  移除
                </button>
              </div>
            </div>
            <p v-if="expandedPlaylist && !expandedPlaylist.items.length" class="muted" style="padding:8px 0 8px 12px;">
              该片单暂无影视
            </p>
          </div>
        </div>
      </div>
      <p v-if="!favorites.length" class="muted">暂无片单</p>
    </div>
  </div>

  <AddPreferenceModal
    v-if="addModal"
    :type="addModal"
    :catalog-actors="catalogActors"
    :catalog-loading="catalogLoading"
    @add="addPreferences"
    @close="addModal = null"
  />

  <MovieDetailModal
    v-if="detailModal?.type === 'movie'"
    :key="detailModal.item.id ?? detailModal.item.customId"
    :movie-id="detailModal.item.id"
    :fallback-movie="detailModal.item"
    show-movie-tags
    @close="detailModal = null"
  />
  <ProfileDetailModal
    v-else-if="detailModal"
    :key="detailModal.type + (detailModal.item.id ?? detailModal.item.customId)"
    :type="detailModal.type"
    :item="detailModal.item"
    @close="detailModal = null"
  />

  <ProfileListModal
    v-if="listModal"
    v-bind="listModal"
    :editing="editingList"
    @remove="removePreferences"
    @detail="openDetail"
    @close="closeList"
  />

  <PreferenceStatsModal
    v-if="statsModal"
    :type="statsModal"
    :items="statsModal === 'movie' ? likedMovies : favoriteRoles"
    @close="statsModal = null"
  />
</template>

<style scoped>
.stats-anchor {
  position: relative;
}

/* ── Inline expanded playlist ── */
.playlist-expand {
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.02);
  margin: 4px 0 8px;
}

.playlist-movies {
  display: flex;
  flex-direction: column;
}

.playlist-movie-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.05);
  transition: background 0.15s;
}

.playlist-movie-item:last-child {
  border-bottom: none;
}

.playlist-movie-item:hover {
  background: rgba(15, 23, 42, 0.04);
}

.playlist-movie-link {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
  text-decoration: none;
  color: inherit;
  cursor: pointer;
}

.playlist-movie-poster {
  width: 44px;
  height: 62px;
  border-radius: 6px;
  background-size: cover;
  background-position: center;
  background-color: rgba(15, 23, 42, 0.06);
  border: 1px solid rgba(15, 23, 42, 0.10);
  flex-shrink: 0;
}

.playlist-movie-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  font-size: 13px;
}
</style>
