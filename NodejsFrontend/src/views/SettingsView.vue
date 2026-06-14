<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAuthStore } from '../stores/authStore'
import { getCurrentUser, updateUserSettings, changePassword } from '../services/authApi'

const auth = useAuthStore()

const profile = ref(auth.state.user)
const profileLoading = ref(false)
const profileError = ref('')
const profileSuccess = ref('')

const passwordForm = ref({
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
})
const passwordLoading = ref(false)
const passwordError = ref('')
const passwordSuccess = ref('')

const displayName = computed(() => profile.value?.nickname || profile.value?.username || '用户')

const loadProfile = async () => {
  if (!auth.state.token) return
  profileError.value = ''
  profileLoading.value = true
  try {
    const data = await getCurrentUser(auth.state.token, auth.state.tokenType)
    profile.value = data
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
    const data = await updateUserSettings(auth.state.token, {
      username: profile.value.username,
      nickname: profile.value.nickname,
      email: profile.value.email,
      isPublic: profile.value.isPublic,
      useForRecommendation: profile.value.useForRecommendation,
    }, auth.state.tokenType)
    profile.value = data
    auth.updateUser(data)
    profileSuccess.value = '资料已更新'
  } catch (error) {
    profileError.value = error.message || '更新资料失败'
  } finally {
    profileLoading.value = false
  }
}

const submitPassword = async () => {
  if (!auth.state.token) return
  passwordError.value = ''
  passwordSuccess.value = ''
  passwordLoading.value = true
  try {
    await changePassword(
      auth.state.token,
      {
        currentPassword: passwordForm.value.currentPassword,
        newPassword: passwordForm.value.newPassword,
        confirmPassword: passwordForm.value.confirmPassword,
      },
      auth.state.tokenType
    )
    passwordSuccess.value = '密码已更新'
    passwordForm.value = { currentPassword: '', newPassword: '', confirmPassword: '' }
  } catch (error) {
    passwordError.value = error.message || '更新密码失败'
  } finally {
    passwordLoading.value = false
  }
}

onMounted(() => {
  loadProfile()
})
</script>

<template>
  <div class="two-column">
    <div class="panel">
      <header>
        <div>账户资料</div>
        <span class="pill">{{ displayName }}</span>
      </header>
      <form class="form-grid" @submit.prevent="submitProfile">
        <div class="field">
          <label>用户名（可以出现英文、数字、下划线组合，但不可纯数字）</label>
          <input v-model="profile.username" maxlength="30" />
        </div>
        <div class="field">
          <label>昵称</label>
          <input v-model="profile.nickname" />
        </div>
        <div class="field">
          <label>邮箱</label>
          <input v-model="profile.email" type="email" />
        </div>
        <div class="field">
          <label>隐私设置</label>
          <label class="toggle-row">
            <input type="checkbox" v-model="profile.isPublic" />
            <span>公开个人主页（允许其他用户查看）</span>
          </label>
        </div>
        <div class="field">
          <label>推荐设置</label>
          <label class="toggle-row">
            <input type="checkbox" v-model="profile.useForRecommendation" />
            <span>将我的收藏和评论用于推荐算法</span>
          </label>
          <p class="muted">关闭后将使用随机推荐，不会基于您的个人偏好</p>
        </div>
        <div class="form-actions">
          <button class="primary-btn" type="submit" :disabled="profileLoading">
            {{ profileLoading ? '保存中...' : '保存资料' }}
          </button>
        </div>
      </form>
      <p v-if="profileError" class="alert error">{{ profileError }}</p>
      <p v-if="profileSuccess" class="alert success">{{ profileSuccess }}</p>
    </div>

    <div class="panel">
      <header>
        <div>修改密码</div>
        <span class="pill-blue">安全验证</span>
      </header>
      <form class="form-grid" @submit.prevent="submitPassword">
        <div class="field">
          <label>当前密码</label>
          <input v-model="passwordForm.currentPassword" type="password" autocomplete="current-password" />
        </div>
        <div class="field">
          <label>新密码</label>
          <input v-model="passwordForm.newPassword" type="password" autocomplete="new-password" />
        </div>
        <div class="field">
          <label>确认新密码</label>
          <input v-model="passwordForm.confirmPassword" type="password" autocomplete="new-password" />
        </div>
        <div class="form-actions">
          <button class="primary-btn" type="submit" :disabled="passwordLoading">
            {{ passwordLoading ? '更新中...' : '更新密码' }}
          </button>
        </div>
      </form>
      <p v-if="passwordError" class="alert error">{{ passwordError }}</p>
      <p v-if="passwordSuccess" class="alert success">{{ passwordSuccess }}</p>
    </div>
  </div>
</template>
