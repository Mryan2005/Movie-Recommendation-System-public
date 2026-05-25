<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { logout as requestLogout } from './services/authApi'
import { useAuthStore } from './stores/authStore'

const open = ref(false)
const dropdownRef = ref(null)
const router = useRouter()
const auth = useAuthStore()
const isLoggedIn = auth.isLoggedIn

const menuItems = computed(() =>
  isLoggedIn.value
    ? [
        { label: '个人主页', to: '/profile' },
        { label: '我的片单', to: '/movie-list' },
        { label: '设置', to: '/settings' },
      ]
    : [
        { label: '登录', to: '/login' },
        { label: '注册', to: '/register' },
      ]
)

const toggle = () => {
  open.value = !open.value
}

const close = () => {
  open.value = false
}

const handleClickOutside = (event) => {
  if (!dropdownRef.value) return
  if (!dropdownRef.value.contains(event.target)) {
    close()
  }
}

const logout = async () => {
  const token = auth.state.token
  auth.clearSession()
  close()
  router.push('/')
  if (token) {
    requestLogout(token).catch(() => {})
  }
}

onMounted(() => {
  auth.hydrate()
  document.addEventListener('click', handleClickOutside)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleClickOutside)
})
</script>

<template>
  <div class="app-shell">
    <header class="top-bar">
      <div class="top-bar-left">
        <RouterLink to="/" class="brand">
          🎬 Movie<span>Rec</span>
        </RouterLink>
        <nav class="main-nav">
          <RouterLink to="/">首页</RouterLink>
          <RouterLink to="/search">搜索</RouterLink>
        </nav>
      </div>
      <div class="actions">
        <div ref="dropdownRef" class="dropdown">
          <button class="dropdown-button" type="button" @click="toggle">
            {{ isLoggedIn ? auth.state.user?.nickname || auth.state.user?.username : '账号' }}
            <span class="caret">▾</span>
          </button>
          <div v-if="open" class="dropdown-menu">
            <RouterLink v-for="item in menuItems" :key="item.to" :to="item.to" class="dropdown-item" @click="close">
              {{ item.label }}
            </RouterLink>
            <button v-if="isLoggedIn" class="dropdown-item dropdown-action" type="button" @click="logout">
              退出登录
            </button>
          </div>
        </div>
      </div>
    </header>

    <main class="page">
      <RouterView />
    </main>

    <footer class="footer">
      <div class="footer-left">
        <div class="brand">MovieRec</div>
        <p>用个性化的推荐，帮你找到下一部必看的电影。</p>
        <span class="footer-meta">© 2026 MovieRec</span>
      </div>
      <div class="footer-links">
        <RouterLink to="/">主页</RouterLink>
        <RouterLink to="/search">搜索</RouterLink>
        <RouterLink to="/profile">个人中心</RouterLink>
        <RouterLink to="/movie-list">我的片单</RouterLink>
        <RouterLink to="/settings">设置</RouterLink>
      </div>
    </footer>
  </div>
</template>
