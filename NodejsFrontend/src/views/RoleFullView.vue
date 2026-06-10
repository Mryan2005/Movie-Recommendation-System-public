<script setup>
import { ref, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { getAnimeCharacter, getAnimeCharacterMovies, getUserPreferences, updateFavoriteAnimeCharacters } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'
import { proxyImage } from '../utils/profileMapping'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const createThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='18' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const role = ref(null)
const movies = ref([])
const loading = ref(true)
const error = ref('')
const isFavorited = ref(false)
const favoriteLoading = ref(false)
const favoriteMessage = ref('')

const buildRole = (data) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : createThumb(data.name),
  source: data.attributes || '',
  summary: data.content || '暂无简介。',
  traits: (data.attributes || '').split(/[，,]/).map((t) => t.trim()).filter(Boolean),
})

const fetchRole = async () => {
  const id = Number(route.params.id)
  if (!id) { error.value = '无效的角色编号'; loading.value = false; return }
  loading.value = true
  try {
    const data = await getAnimeCharacter(id)
    role.value = buildRole(data)
    getAnimeCharacterMovies(id).then((m) => { movies.value = m || [] }).catch(() => {})
    checkFavoriteStatus()
  } catch (e) { error.value = e.message || '加载失败' }
  finally { loading.value = false }
}

const checkFavoriteStatus = async () => {
  if (!role.value?.id || !auth.state.token) return
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const existingIds = (prefs?.favoriteRoles || []).map((item) => item.id).filter(Boolean)
    isFavorited.value = existingIds.includes(role.value.id)
  } catch { /* silent */ }
}

const addToFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = Array.from(new Set([...(prefs?.favoriteRoles || []).map((i) => i.id).filter(Boolean), role.value.id]))
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = true
    favoriteMessage.value = '已添加到喜欢的角色'
  } catch (e) { favoriteMessage.value = e.message || '操作失败' }
  finally { favoriteLoading.value = false }
}

const removeFromFavorites = async () => {
  if (!role.value?.id) return
  if (!auth.state.token) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  favoriteLoading.value = true
  try {
    const prefs = await getUserPreferences(auth.state.token, auth.state.tokenType)
    const ids = (prefs?.favoriteRoles || []).map((i) => i.id).filter(Boolean).filter((id) => id !== role.value.id)
    await updateFavoriteAnimeCharacters(auth.state.token, ids, auth.state.tokenType)
    isFavorited.value = false
    favoriteMessage.value = '已取消收藏'
  } catch (e) { favoriteMessage.value = e.message || '操作失败' }
  finally { favoriteLoading.value = false }
}

const goBack = () => {
  if (window.history.length > 1) router.back()
  else router.push('/')
}

onMounted(() => fetchRole())
</script>

<template>
  <div class="rf-page">
    <div class="rf-container">
      <button class="rf-back" type="button" @click="goBack">← 返回</button>
      <div v-if="loading" class="rf-loading">加载中...</div>
      <p v-else-if="error" class="alert error">{{ error }}</p>
      <div v-else-if="role" class="rf-inner">
        <div class="rf-left">
          <div class="rf-photo" :style="{ backgroundImage: `url(${role.image})` }"></div>
          <h3 class="rf-name">{{ role.name }}</h3>
          <template v-if="auth.isLoggedIn.value">
            <button v-if="isFavorited" class="ghost-btn tiny danger" type="button" :disabled="favoriteLoading" @click="removeFromFavorites">{{ favoriteLoading ? '处理中...' : '取消收藏' }}</button>
            <button v-else class="ghost-btn tiny" type="button" :disabled="favoriteLoading" @click="addToFavorites">{{ favoriteLoading ? '添加中...' : '添加到喜欢的角色' }}</button>
            <p v-if="favoriteMessage" class="alert success" style="margin-top:4px;">{{ favoriteMessage }}</p>
          </template>
          <div v-if="movies.length" class="rf-source">
            <span class="rf-source-label">来源</span>
            <template v-for="(m, i) in movies" :key="m.id">
              <RouterLink :to="`/movie/${m.id}`" class="rf-source-link">{{ m.title }}</RouterLink><span v-if="i < movies.length - 1">、</span>
            </template>
          </div>
        </div>
        <div class="rf-right">
          <div class="rf-section">
            <h4 class="rf-section-head">角色属性</h4>
            <p class="rf-text">{{ role.source || '暂无' }}</p>
          </div>
          <div class="rf-section">
            <h4 class="rf-section-head">角色简介</h4>
            <p class="rf-text">{{ role.summary }}</p>
          </div>
          <div v-if="role.traits?.length" class="rf-section">
            <h4 class="rf-section-head">性格特点</h4>
            <div class="rf-tags">
              <span v-for="t in role.traits" :key="t" class="rf-tag">{{ t }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.rf-page { min-height: 100vh; background: var(--bg, #f8fafc); padding: 24px 32px; }
.rf-container { max-width: 860px; margin: 0 auto; }
.rf-back { background: none; border: none; font-size: 14px; color: rgba(15,23,42,0.55); cursor: pointer; padding: 0; margin-bottom: 20px; transition: color 0.15s; }
.rf-back:hover { color: #0f172a; }
.rf-loading { padding: 16px 0; font-weight: 600; color: rgba(15,23,42,0.7); }
.rf-inner { display: flex; gap: 32px; }
.rf-left { width: 200px; flex-shrink: 0; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.rf-photo { width: 160px; height: 210px; border-radius: 12px; background-size: cover; background-position: center; background-color: rgba(15,23,42,0.06); border: 2px solid rgba(15,23,42,0.12); }
.rf-name { margin: 0; font-size: 22px; font-weight: 800; color: #0f172a; text-align: center; }
.rf-source { width: 100%; border-top: 1px solid rgba(15,23,42,0.10); padding-top: 8px; font-size: 12px; color: rgba(15,23,42,0.60); display: flex; flex-wrap: wrap; gap: 4px; justify-content: center; }
.rf-source-label { color: rgba(15,23,42,0.40); flex-shrink: 0; }
.rf-source-link { color: #2563eb; text-decoration: underline; text-underline-offset: 2px; }
.rf-right { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 20px; }
.rf-section { border-bottom: 1px solid rgba(15,23,42,0.10); padding-bottom: 16px; }
.rf-section-head { margin: 0 0 10px; font-size: 16px; font-weight: 700; color: #0f172a; }
.rf-text { margin: 0; font-size: 14px; line-height: 1.7; color: rgba(15,23,42,0.72); white-space: pre-wrap; }
.rf-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.rf-tag { padding: 4px 12px; border-radius: 999px; background: rgba(15,23,42,0.06); border: 1px solid rgba(15,23,42,0.10); font-size: 13px; color: #334155; }
</style>
