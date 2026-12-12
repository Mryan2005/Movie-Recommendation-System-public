import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/authStore'

/** 详情操作从全局会话读取令牌，登录后回到原路由。 */
export function useDetailSession() {
  const { state } = useAuthStore()
  const router = useRouter()

  function requireLogin() {
    if (state.token) return true
    router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return false
  }

  return { state, requireLogin }
}
