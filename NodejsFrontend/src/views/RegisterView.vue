<script setup>
import { ref, computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { register, listActors, listAnimeCharacters } from '../services/authApi'
import { useCatalogSelection } from '../composables/useCatalogSelection'
import { GENRE_OPTIONS, useGenres } from '../composables/useGenres'
import { useAuthStore } from '../stores/authStore'

const step = ref(1)
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const error = ref('')

const account = ref({
  username: '',
  nickname: '',
  email: '',
  password: '',
  confirm: '',
})

const { selectedGenres, dislikedGenres, toggleGenre, toggleDislikedGenre } = useGenres('科幻、悬疑')
const genresDisplay = computed(() => [...selectedGenres.value].join('、') || '未选择')
const dislikedGenresDisplay = computed(() => [...dislikedGenres.value].join('、') || '未选择')

const {
  keyword: actorSearchKeyword, results: actorSearchResults, loading: actorSearchLoading,
  selected: selectedActors, toggle: toggleActor, isSelected: isActorSelected,
} = useCatalogSelection(listActors, 20)
const {
  keyword: roleSearchKeyword, results: roleSearchResults, loading: roleSearchLoading,
  selected: selectedRoles, toggle: toggleRole, isSelected: isRoleSelected,
} = useCatalogSelection(listAnimeCharacters, 50)
const selectedActorsLabel = computed(() => selectedActors.value.map((a) => a.name).join('、') || '未选择')
const selectedRolesLabel = computed(() => selectedRoles.value.map((r) => r.name).join('、') || '未选择')

const steps = [
  { id: 1, title: '账号与密码', desc: '填写基本登录信息' },
  { id: 2, title: '电影偏好', desc: '喜欢的题材 / 不喜欢的题材' },
  { id: 3, title: '角色与演员', desc: '关注的角色/演员' },
]

const isLastStep = computed(() => step.value === steps.length)

const next = () => {
  if (step.value < steps.length) step.value += 1
}

const prev = () => {
  if (step.value > 1) step.value -= 1
}

const validateAccount = () => {
  if (account.value.password !== account.value.confirm) {
    throw new Error('两次输入的密码不一致')
  }
}

const submit = async () => {
  error.value = ''
  loading.value = true

  try {
    validateAccount()
    const response = await register({
      username: account.value.username,
      email: account.value.email,
      password: account.value.password,
      confirmPassword: account.value.confirm,
      nickname: account.value.nickname || account.value.username,
      favoriteGenres: [...selectedGenres.value].join('、'),
      dislikedGenres: [...dislikedGenres.value].join('、'),
      favoriteActorIds: selectedActors.value.map((a) => a.id),
      favoriteRoleIds: selectedRoles.value.map((r) => r.id),
    })
    auth.setSession(response, true)
    router.push('/profile')
  } catch (exception) {
    error.value = exception.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

const handleNext = () => {
  if (!isLastStep.value) {
    next()
    return
  }
  submit()
}
</script>

<template>
  <form class="panel" @submit.prevent="handleNext">
    <header class="section-title">
      <div>
        <h2>注册新账号</h2>
        <p>完善信息后即可获得精准推荐</p>
      </div>
      <RouterLink class="link" to="/login">已有账号？</RouterLink>
    </header>

    <div class="steps">
      <div v-for="item in steps" :key="item.id" class="step" :class="{ active: step >= item.id }">
        <strong>{{ item.title }}</strong>
        <p class="muted">{{ item.desc }}</p>
      </div>
    </div>

    <div v-if="step === 1" class="form-grid step-form">
      <div class="field">
        <label>用户名</label>
        <input v-model.trim="account.username" autocomplete="username" placeholder="英文+数字，不能纯数字" required />
      </div>
      <div class="field">
        <label>昵称</label>
        <input v-model.trim="account.nickname" autocomplete="nickname" placeholder="对外显示的名称" />
      </div>
      <div class="field">
        <label>邮箱</label>
        <input v-model.trim="account.email" autocomplete="email" type="email" placeholder="you@example.com" required />
      </div>
      <div class="field">
        <label>密码</label>
        <input v-model="account.password" autocomplete="new-password" type="password" placeholder="至少 8 位" />
      </div>
      <div class="field">
        <label>确认密码</label>
        <input v-model="account.confirm" autocomplete="new-password" type="password" placeholder="再次输入密码" />
      </div>
    </div>

    <div v-else-if="step === 2" class="step-form">
      <div class="field">
        <label>喜欢的电影题材（可多选）</label>
        <div class="genre-chips">
          <button
            v-for="genre in GENRE_OPTIONS"
            :key="genre"
            type="button"
            class="genre-chip"
            :class="{ active: selectedGenres.has(genre), disliked: dislikedGenres.has(genre) }"
            @click="toggleGenre(genre)"
          >
            {{ genre }}
          </button>
        </div>
        <p class="muted">已选：{{ genresDisplay }}</p>
      </div>
      <div class="field">
        <label>不喜欢的电影题材（可多选）</label>
        <div class="genre-chips">
          <button
            v-for="genre in GENRE_OPTIONS"
            :key="genre"
            type="button"
            class="genre-chip dislike-chip"
            :class="{ active: dislikedGenres.has(genre), liked: selectedGenres.has(genre) }"
            @click="toggleDislikedGenre(genre)"
          >
            {{ genre }}
          </button>
        </div>
        <p class="muted">已选：{{ dislikedGenresDisplay }}</p>
      </div>
    </div>

    <div v-else class="step-form">
      <div class="field">
        <label>关注的角色（搜索并多选）</label>
        <div class="search-box">
          <input
            v-model="roleSearchKeyword" type="search"
            placeholder="输入角色名搜索..." autocomplete="off"
          />
          <div v-if="roleSearchLoading" class="search-hint">搜索中...</div>
          <ul v-else-if="roleSearchResults.length" class="search-results">
            <li
              v-for="role in roleSearchResults" :key="role.id"
              :class="{ selected: isRoleSelected(role) }"
              @click="toggleRole(role)"
            >
              <span class="search-check">{{ isRoleSelected(role) ? '✓' : '' }}</span>
              <span class="search-result-title">{{ role.name }}</span>
            </li>
          </ul>
          <p v-else-if="roleSearchKeyword && !roleSearchLoading" class="search-hint">未找到匹配</p>
        </div>
        <p class="muted">已选：{{ selectedRolesLabel }}</p>
      </div>
      <div class="field">
        <label>喜欢的演员（搜索并多选）</label>
        <div class="search-box">
          <input
            v-model="actorSearchKeyword" type="search"
            placeholder="输入演员姓名搜索..." autocomplete="off"
          />
          <div v-if="actorSearchLoading" class="search-hint">搜索中...</div>
          <ul v-else-if="actorSearchResults.length" class="search-results">
            <li
              v-for="actor in actorSearchResults" :key="actor.id"
              :class="{ selected: isActorSelected(actor) }"
              @click="toggleActor(actor)"
            >
              <span class="search-check">{{ isActorSelected(actor) ? '✓' : '' }}</span>
              <span class="search-result-title">{{ actor.name }}</span>
            </li>
          </ul>
          <p v-else-if="actorSearchKeyword && !actorSearchLoading" class="search-hint">未找到匹配</p>
        </div>
        <p class="muted">已选：{{ selectedActorsLabel }}</p>
      </div>
    </div>

    <p v-if="error" class="alert error">{{ error }}</p>

    <div class="form-actions">
      <button class="ghost-btn" type="button" @click="prev" :disabled="step === 1 || loading">上一步</button>
      <button class="primary-btn" type="submit" :disabled="loading">
        {{ loading ? '提交中...' : isLastStep ? '提交注册' : '下一步' }}
      </button>
    </div>
  </form>
</template>
