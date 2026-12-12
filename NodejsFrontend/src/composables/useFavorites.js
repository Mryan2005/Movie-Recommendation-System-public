import { ref, toValue } from 'vue'
import {
  getUserPreferences, updateFavoriteActors, updateFavoriteAnimeCharacters, updateFavoriteMovies,
} from '../services/authApi'
import { useDetailSession } from './useDetailSession'

const movies = {
  entries: (prefs) => prefs?.favoriteMovies,
  update: updateFavoriteMovies,
  added: '已标记为看过且喜欢',
  removed: '已取消喜欢',
}

const actors = {
  entries: (prefs) => prefs?.favoriteActors,
  update: updateFavoriteActors,
  added: '已添加到喜欢的演员',
  removed: '已从喜欢的演员中移除',
}

const characters = {
  entries: (prefs) => prefs?.favoriteRoles ?? prefs?.favoriteCharacters,
  update: updateFavoriteAnimeCharacters,
  added: '已添加到喜欢的角色',
  removed: '已从喜欢的角色中移除',
}

const categories = { movie: movies, actor: actors, character: characters, role: characters, cos: characters }

// 个人资料弹窗与简版页面原有的提示文案不同，收藏请求本身共用一套逻辑。
function messagesFor(category, profile, compact) {
  if (profile) {
    return {
      added: category === movies ? category.added : '已添加到喜欢',
      removed: '已取消喜欢',
      addFailed: '收藏失败',
      removeFailed: '操作失败',
    }
  }
  if (compact) {
    return {
      added: category.added,
      removed: '已取消收藏',
      addFailed: category === actors ? '收藏失败' : '操作失败',
      removeFailed: '操作失败',
    }
  }
  return {
    added: category.added,
    removed: category.removed,
    addFailed: '收藏失败，请稍后重试',
    removeFailed: category === movies ? '取消收藏失败，请稍后重试' : '移除失败，请稍后重试',
  }
}

async function loadIds(category, token, tokenType) {
  const prefs = await getUserPreferences(token, tokenType)
  return (category.entries(prefs) || []).map((item) => item.id).filter(Boolean)
}

/** 收藏接口会覆盖该类型的全部 ID，每次修改前都要重新读取用户的最新偏好。 */
export function useFavorites(type, item, { profile = false, compact = false } = {}) {
  const { state, requireLogin } = useDetailSession()
  const isFavorited = ref(false)
  const favoriteLoading = ref(false)
  const favoriteMessage = ref('')
  const favoriteError = ref('')
  let revision = 0

  async function checkFavoriteStatus(id = toValue(item)?.id) {
    const category = categories[toValue(type)]
    if (!category || !id || !state.token) return
    const request = ++revision
    try {
      const ids = await loadIds(category, state.token, state.tokenType)
      if (request === revision) isFavorited.value = ids.includes(id)
    } catch {
      // 查询失败不覆盖当前状态，用户仍可主动收藏。
    }
  }

  async function setFavorite(add) {
    const category = categories[toValue(type)]
    const id = toValue(item)?.id
    if (!category || !id || favoriteLoading.value || !requireLogin()) return
    const messages = messagesFor(category, profile, compact)
    const { token, tokenType } = state
    revision++
    favoriteLoading.value = true
    favoriteError.value = ''
    favoriteMessage.value = ''
    try {
      const existing = await loadIds(category, token, tokenType)
      if (state.token !== token) return
      const ids = add
        ? [...new Set([...existing, id])]
        : existing.filter((value) => value !== id)
      await category.update(token, ids, tokenType)
      isFavorited.value = add
      favoriteMessage.value = add ? messages.added : messages.removed
    } catch (err) {
      const error = err.message || (add ? messages.addFailed : messages.removeFailed)
      if (compact) favoriteMessage.value = error
      else favoriteError.value = error
    } finally {
      favoriteLoading.value = false
    }
  }

  return {
    isFavorited, favoriteLoading, favoriteMessage, favoriteError, checkFavoriteStatus,
    addToFavorites: () => setFavorite(true),
    removeFromFavorites: () => setFavorite(false),
  }
}
