<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getUserPublicProfile } from '../services/authApi'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie } from '../utils/profileMapping'

const route = useRoute()

const profile = ref(null)
const favoriteActors = ref([])
const favoriteRoles = ref([])
const cosplayRoles = ref([])
const favoriteLanguages = ref([])
const likedMovies = ref([])

const loading = ref(false)
const error = ref('')

const displayName = computed(() => profile.value?.nickname || profile.value?.username || '用户')
const avatar = computed(() => profile.value?.avatar || createThumb(displayName.value?.[0] || 'U'))
const genderLabel = computed(() => {
  if (profile.value?.sex === 1) return '男'
  if (profile.value?.sex === 2) return '女'
  return '保密'
})

const visibleActors = computed(() => favoriteActors.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleRoles = computed(() => favoriteRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleCos = computed(() => cosplayRoles.value.map((item, idx) => ({ item, idx })).slice(0, 10))
const visibleMovies = computed(() => likedMovies.value.map((item, idx) => ({ item, idx })).slice(0, 5))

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
    favoriteLanguages.value = (data?.preferences?.favoriteLanguages || []).map((lang) => ({
      name: lang.name,
      image: lang.imageUrl || createThumb(lang.name),
    }))
    cosplayRoles.value = (data?.preferences?.cosplayRoles || []).map((role) => ({
      name: role.name,
      from: role.source || '',
      image: role.imageUrl || createThumb(role.name),
    }))
  } catch (err) {
    error.value = err.message || '加载用户主页失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => route.params.id,
  () => loadProfile()
)

onMounted(() => {
  loadProfile()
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
          <p>精选记录</p>
        </div>
      </div>
      <ul class="list">
        <li v-for="movie in visibleMovies" :key="movie.item.title" class="list-item">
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
    </div>
  </div>
</template>
