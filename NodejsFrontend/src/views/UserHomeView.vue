<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getUserPublicProfile } from '../services/authApi'
import { mapMovieLists, mapPreferences } from '../utils/preferences'
import { createThumb, proxyImage } from '../utils/profileMapping'
import { useProfileLists } from '../composables/useProfileLists'
import ProfileListModal from '../components/profile/ProfileListModal.vue'
import ProfileDetailModal from '../components/profile/ProfileDetailModal.vue'
import MovieDetailModal from '../components/MovieDetailModal.vue'

const route = useRoute()
const profile = ref(null)
const preferences = ref(mapPreferences())
const favoriteActors = computed(() => preferences.value.favoriteActors)
const favoriteRoles = computed(() => preferences.value.favoriteRoles)
const favoriteLanguages = computed(() => preferences.value.favoriteLanguages)
const likedMovies = computed(() => preferences.value.likedMovies)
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
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))
const visibleMovieLists = computed(() => movieLists.value.slice(0, 3))

const { listModal, openList, closeList, detailModal, openDetail } = useProfileLists({
  movie: likedMovies, movieList: movieLists,
})

watch(() => route.params.id, async (userId, previous, onCleanup) => {
  closeList()
  detailModal.value = null
  if (!userId) return
  let active = true
  onCleanup(() => { active = false })
  error.value = ''
  loading.value = true
  try {
    const data = await getUserPublicProfile(userId)
    if (!active) return
    profile.value = data?.profile || null
    preferences.value = mapPreferences(data?.preferences)
    movieLists.value = mapMovieLists(data?.movieLists)
  } catch (err) {
    if (active) error.value = err.message || '加载用户主页失败'
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })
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
          <div v-for="actor in visibleActors" :key="actor.item.name" class="pill-card" role="button" tabindex="0" @click="openDetail('actor', actor.item)">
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
          <div v-for="role in visibleRoles" :key="role.item.name" class="pill-card" role="button" tabindex="0" @click="openDetail('role', role.item)">
            <div class="thumb small" :style="{ backgroundImage: `url(${role.item.image})` }"></div>
            <div>
              <div>{{ role.item.name }}</div>
            </div>
          </div>
        </div>
        <p v-if="!favoriteRoles.length" class="muted">暂无偏好</p>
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
        <li v-for="list in visibleMovieLists" :key="list.id" class="list-item" role="button" tabindex="0" @click="openList('movieList', list.id)">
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

  <ProfileListModal
    v-if="listModal"
    v-bind="listModal"
    public-view
    @detail="openDetail"
    @close="closeList"
  />

  <MovieDetailModal
    v-if="detailModal?.type === 'movie'"
    :key="detailModal.item.id ?? detailModal.item.customId"
    :movie-id="detailModal.item.id"
    :fallback-movie="detailModal.item"
    show-movie-tags
    open-in-new-tab
    @close="detailModal = null"
  />
  <ProfileDetailModal
    v-else-if="detailModal"
    :key="detailModal.type + (detailModal.item.id ?? detailModal.item.customId)"
    :type="detailModal.type"
    :item="detailModal.item"
    @close="detailModal = null"
  />
</template>
