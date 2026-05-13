import { computed, reactive } from 'vue'
import { getCurrentUser } from '../services/authApi'

const TOKEN_KEY = 'movie_rec_auth_token'
const TOKEN_TYPE_KEY = 'movie_rec_auth_token_type'
const USER_KEY = 'movie_rec_auth_user'

const readJson = (storage, key) => {
  try {
    const value = storage.getItem(key)
    return value ? JSON.parse(value) : null
  } catch {
    return null
  }
}

const readStoredSession = () => {
  const token = localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY) || ''
  const tokenType = localStorage.getItem(TOKEN_TYPE_KEY) || sessionStorage.getItem(TOKEN_TYPE_KEY) || 'Bearer'
  const user = readJson(localStorage, USER_KEY) || readJson(sessionStorage, USER_KEY)
  return { token, tokenType, user }
}

const storedSession = readStoredSession()

const state = reactive({
  token: storedSession.token,
  tokenType: storedSession.tokenType,
  user: storedSession.user,
  hydrated: false,
  loading: false,
})

const isLoggedIn = computed(() => Boolean(state.token && state.user))

const persistSession = ({ token, tokenType, user }, remember) => {
  const target = remember ? localStorage : sessionStorage
  const stale = remember ? sessionStorage : localStorage

  stale.removeItem(TOKEN_KEY)
  stale.removeItem(TOKEN_TYPE_KEY)
  stale.removeItem(USER_KEY)
  target.setItem(TOKEN_KEY, token)
  target.setItem(TOKEN_TYPE_KEY, tokenType || 'Bearer')
  target.setItem(USER_KEY, JSON.stringify(user))
}

const clearPersistedSession = () => {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(TOKEN_TYPE_KEY)
  localStorage.removeItem(USER_KEY)
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(TOKEN_TYPE_KEY)
  sessionStorage.removeItem(USER_KEY)
}

const setSession = (authResponse, remember) => {
  state.token = authResponse.token
  state.tokenType = authResponse.tokenType || 'Bearer'
  state.user = authResponse.user
  state.hydrated = true
  persistSession(
    {
      token: authResponse.token,
      tokenType: authResponse.tokenType || 'Bearer',
      user: authResponse.user,
    },
    remember
  )
}

const clearSession = () => {
  state.token = ''
  state.tokenType = 'Bearer'
  state.user = null
  state.hydrated = true
  clearPersistedSession()
}

const resolveRememberPreference = () => {
  if (localStorage.getItem(TOKEN_KEY)) return true
  if (sessionStorage.getItem(TOKEN_KEY)) return false
  return true
}

const updateUser = (user) => {
  if (!user) return
  state.user = user
  const remember = resolveRememberPreference()
  persistSession(
    {
      token: state.token,
      tokenType: state.tokenType,
      user,
    },
    remember
  )
}

const hydrate = async () => {
  if (!state.token || state.hydrated || state.loading) return

  state.loading = true
  try {
    state.user = await getCurrentUser(state.token, state.tokenType)
    state.hydrated = true
  } catch {
    clearSession()
  } finally {
    state.loading = false
  }
}

export const useAuthStore = () => ({
  state,
  isLoggedIn,
  setSession,
  clearSession,
  updateUser,
  hydrate,
})
