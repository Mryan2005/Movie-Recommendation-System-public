<script setup>
import { ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { login } from '../services/authApi'
import { useAuthStore } from '../stores/authStore'

const form = ref({
  account: '',
  password: '',
  remember: true,
})

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const error = ref('')

const submit = async () => {
  error.value = ''
  loading.value = true

  try {
    const response = await login({
      account: form.value.account,
      password: form.value.password,
      remember: form.value.remember,
    })
    auth.setSession(response, form.value.remember)
    router.push(route.query.redirect || '/profile')
  } catch (exception) {
    error.value = exception.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div id="login" class="two-column">
    <div class="panel">
      <header>
        <div>
          <div class="chip">安全登录</div>
          <h2>欢迎回来</h2>
        </div>
        <RouterLink class="link" to="/register">还没有账号？</RouterLink>
      </header>
      <form class="form-grid" @submit.prevent="submit">
        <div class="field">
          <label>邮箱或用户名</label>
          <input v-model.trim="form.account" autocomplete="username" placeholder="you@example.com" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" autocomplete="current-password" type="password" placeholder="••••••••" />
        </div>
        <div class="field">
          <label class="row">
            <input v-model="form.remember" type="checkbox" /> 记住我
          </label>
        </div>
        <p v-if="error" class="alert error">{{ error }}</p>
        <div class="form-actions">
          <RouterLink class="ghost-btn" to="/forgot-password">忘记密码？</RouterLink>
          <button class="primary-btn" type="submit" :disabled="loading">
            {{ loading ? '登录中...' : '登录' }}
          </button>
        </div>
      </form>
    </div>

    <div class="panel">
      <header>
        <div>推荐摘要</div>
        <span class="pill">预览</span>
      </header>
      <p class="muted">登录后将根据你的偏好实时刷新推荐列表。</p>
      <ul class="list">
        <li class="list-item">
          <div>
            <strong>个性化首页</strong>
            <p class="muted">基于历史观影生成的主页卡片</p>
          </div>
          <span class="status-dot success"></span>
        </li>
        <li class="list-item">
          <div>
            <strong>关注演员更新</strong>
            <p class="muted">订阅演员/角色的新片档期</p>
          </div>
          <span class="status-dot success"></span>
        </li>
        <li class="list-item">
          <div>
            <strong>跨端同步</strong>
            <p class="muted">云端保存偏好与观影清单</p>
          </div>
          <span class="status-dot success"></span>
        </li>
      </ul>
    </div>
  </div>
</template>
