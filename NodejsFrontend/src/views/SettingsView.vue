<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAuthStore } from '../stores/authStore'
import { getCurrentUser, changePassword } from '../services/authApi'

const auth = useAuthStore()

const profile = ref(auth.state.user)
const profileLoading = ref(false)
const profileError = ref('')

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
      <div class="form-grid">
        <div class="field">
          <label>用户名</label>
          <input :value="profile?.username || ''" readonly />
        </div>
        <div class="field">
          <label>昵称</label>
          <input :value="profile?.nickname || ''" readonly />
        </div>
        <div class="field">
          <label>邮箱</label>
          <input :value="profile?.email || ''" readonly />
        </div>
        <div class="field">
          <label>城市</label>
          <input :value="profile?.city || ''" readonly />
        </div>
      </div>
      <div class="form-actions">
        <button class="ghost-btn" type="button" :disabled="profileLoading" @click="loadProfile">
          {{ profileLoading ? '加载中...' : '刷新资料' }}
        </button>
      </div>
      <p v-if="profileError" class="alert error">{{ profileError }}</p>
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
