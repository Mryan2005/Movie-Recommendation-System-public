<script setup>
import { ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

const router = useRouter()

const form = ref({
  username: '',
  password: '',
  remember: true,
})

const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const clearMessages = () => {
  errorMessage.value = ''
  successMessage.value = ''
}

const validateForm = () => {
  if (!form.value.username.trim()) return '请输入用户名'
  if (!form.value.password.trim()) return '请输入密码'
  return ''
}

const handleLogin = async () => {
  clearMessages()

  const validationError = validateForm()
  if (validationError) {
    errorMessage.value = validationError
    return
  }

  loading.value = true

  try {
    const response = await fetch('/api/auth/login', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        username: form.value.username.trim(),
        password: form.value.password,
      }),
    })
    const result = await response.json()

    if (!response.ok || !result.success) {
      errorMessage.value = result.message || '登录失败'
      return
    }

    if (form.value.remember && result.data) {
      localStorage.setItem('movie-rec-current-user', JSON.stringify(result.data))
    }

    successMessage.value = result.message || '登录成功'
    window.setTimeout(() => {
      router.push('/')
    }, 600)
  } catch (error) {
    errorMessage.value = '无法连接登录服务，请确认后端已启动'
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
      <form class="form-grid" @submit.prevent="handleLogin">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" autocomplete="username" placeholder="请输入用户名" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" autocomplete="current-password" placeholder="••••••••" />
        </div>
        <div class="field">
          <label class="row">
            <input v-model="form.remember" type="checkbox" /> 记住我
          </label>
        </div>
        <p
          v-if="errorMessage || successMessage"
          class="muted"
          :style="{ color: errorMessage ? '#b42318' : '#137333' }"
          role="alert"
        >
          {{ errorMessage || successMessage }}
        </p>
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
