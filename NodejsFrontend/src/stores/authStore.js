import { computed, reactive } from 'vue'
import { getCurrentUser } from '../services/authApi'

const TOKEN_KEY = 'movie_rec_auth_token'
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
  const user = readJson(localStorage, USER_KEY) || readJson(sessionStorage, USER_KEY)
  return { token, user }
}

const storedSession = readStoredSession()

const state = reactive({
  token: storedSession.token,
  user: storedSession.user,
  hydrated: false,
  loading: false,
})

const isLoggedIn = computed(() => Boolean(state.token && state.user))

const persistSession = ({ token, user }, remember) => {
  const target = remember ? localStorage : sessionStorage
  const stale = remember ? sessionStorage : localStorage

  stale.removeItem(TOKEN_KEY)
  stale.removeItem(USER_KEY)
  target.setItem(TOKEN_KEY, token)
  target.setItem(USER_KEY, JSON.stringify(user))
}

const clearPersistedSession = () => {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(USER_KEY)
}

const setSession = (authResponse, remember) => {
  state.token = authResponse.token
  state.user = authResponse.user
  state.hydrated = true
  persistSession(authResponse, remember)
}

const clearSession = () => {
  state.token = ''
  state.user = null
  state.hydrated = true
  clearPersistedSession()
}

const hydrate = async () => {
  if (!state.token || state.hydrated || state.loading) return

  state.loading = true
  try {
    state.user = await getCurrentUser(state.token)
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
  hydrate,
})
