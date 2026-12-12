import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { effectScope, ref } from 'vue'
import { useContentFeedback } from '../src/composables/useContentFeedback'
import { useFavorites } from '../src/composables/useFavorites'
import { useMoviePlaylists } from '../src/composables/useMoviePlaylists'
import * as api from '../src/services/authApi'

const session = { token: '', tokenType: 'Bearer' }
const push = vi.fn()
vi.mock('../src/stores/authStore', () => ({ useAuthStore: () => ({ state: session }) }))
vi.mock('vue-router', () => ({
  useRouter: () => ({ push, currentRoute: ref({ fullPath: '/movie/8?source=home' }) }),
}))
vi.mock('../src/services/authApi', () => ({
  submitFeedback: vi.fn(), listMovieListItems: vi.fn(), addMovieListItem: vi.fn(),
  getUserPreferences: vi.fn(), updateFavoriteActors: vi.fn(),
  updateFavoriteMovies: vi.fn(), updateFavoriteAnimeCharacters: vi.fn(),
}))

const movie = { id: 8, title: '测试影片' }
let scope
beforeEach(() => {
  vi.resetAllMocks()
  vi.useFakeTimers()
  session.token = 'session'
  scope = effectScope()
})
afterEach(() => {
  scope.stop()
  vi.useRealTimers()
})

it('redirects guests to login with the current path and makes no writes', async () => {
  session.token = ''
  const favorites = useFavorites('movie', movie)
  await favorites.addToFavorites()
  scope.run(() => useContentFeedback('movie', movie)).toggleFeedbackForm()
  scope.run(() => useMoviePlaylists(movie)).togglePlaylistPicker()
  expect(push).toHaveBeenCalledTimes(3)
  expect(push).toHaveBeenCalledWith({ name: 'login', query: { redirect: '/movie/8?source=home' } })
  expect(api.getUserPreferences).not.toHaveBeenCalled()
  expect(api.listMovieListItems).not.toHaveBeenCalled()
})

describe('favorites', () => {
  it.each([
    ['movie', 'favoriteMovies', 'updateFavoriteMovies'],
    ['actor', 'favoriteActors', 'updateFavoriteActors'],
    ['role', 'favoriteRoles', 'updateFavoriteAnimeCharacters'],
    ['cos', 'favoriteRoles', 'updateFavoriteAnimeCharacters'],
  ])('preserves other %s favorites when adding and removing', async (type, field, action) => {
    const favorites = useFavorites(() => type, ref({ id: 8 }))
    api.getUserPreferences.mockResolvedValue({ [field]: [{ id: 7 }, { id: 7 }, {}] })
    await favorites.checkFavoriteStatus()
    expect(favorites.isFavorited.value).toBe(false)
    await favorites.addToFavorites()
    expect(api[action]).toHaveBeenCalledWith('session', [7, 8], 'Bearer')
    expect(favorites.isFavorited.value).toBe(true)
    api.getUserPreferences.mockResolvedValue({ [field]: [{ id: 8 }, { id: 9 }] })
    await favorites.removeFromFavorites()
    expect(api[action]).toHaveBeenLastCalledWith('session', [9], 'Bearer')
    expect(favorites.isFavorited.value).toBe(false)
  })

  it('does not overwrite preferences after a session change', async () => {
    const favorites = useFavorites('movie', movie)
    api.getUserPreferences.mockResolvedValue({ favoriteMovies: [] })
    const saving = favorites.addToFavorites()
    session.token = 'changed'
    await saving
    expect(api.updateFavoriteMovies).not.toHaveBeenCalled()
    expect(favorites.favoriteLoading.value).toBe(false)
  })

  it('keeps the previous state if a write fails', async () => {
    const favorites = useFavorites('movie', movie)
    api.getUserPreferences.mockResolvedValue({ favoriteMovies: [movie] })
    api.updateFavoriteMovies.mockRejectedValue(new Error('无法保存'))
    await favorites.checkFavoriteStatus()
    await favorites.removeFromFavorites()
    expect(favorites.isFavorited.value).toBe(true)
    expect(favorites.favoriteError.value).toBe('无法保存')
    expect(favorites.favoriteLoading.value).toBe(false)
  })
})

describe('content feedback', () => {
  it.each([['role', 'character'], ['cos', 'character'], ['actor', 'actor'], ['movie', 'movie']])(
    'maps %s to the API target and closes on success', async (type, targetType) => {
      const target = { ...movie, name: '名字' }
      const form = scope.run(() => useContentFeedback(() => type, () => target))
      form.toggleFeedbackForm()
      form.feedbackContent.value = '   '
      await form.submitFeedbackHandler()
      expect(api.submitFeedback).not.toHaveBeenCalled()
      form.feedbackContent.value = '  内容有误  '
      await form.submitFeedbackHandler()
      expect(api.submitFeedback).toHaveBeenCalledWith('session', {
        targetType, targetId: 8, targetName: type === 'movie' ? '测试影片' : '名字', content: '内容有误',
      })
      expect(form.showFeedbackForm.value).toBe(true)
      vi.advanceTimersByTime(2000)
      expect(form.showFeedbackForm.value).toBe(false)
    },
  )

  it('keeps a new draft when the previous submission finishes late', async () => {
    const form = scope.run(() => useContentFeedback('movie', movie))
    form.toggleFeedbackForm()
    form.feedbackContent.value = '旧稿'
    const first = form.submitFeedbackHandler()
    form.toggleFeedbackForm()
    form.toggleFeedbackForm()
    form.feedbackContent.value = '新稿'
    await first
    vi.advanceTimersByTime(2000)
    expect(form.showFeedbackForm.value).toBe(true)
    expect(form.feedbackContent.value).toBe('新稿')
  })
})

it('updates playlist counts only on success and clears the timer on disposal', async () => {
  const picker = scope.run(() => useMoviePlaylists(ref(movie)))
  api.listMovieListItems.mockResolvedValue([{ id: 2, name: '片单' }])
  await picker.loadUserMovieLists()
  picker.togglePlaylistPicker()
  api.addMovieListItem.mockRejectedValueOnce(new Error('添加失败'))
  expect(await picker.addToPlaylist(2, '片单')).toBe(false)
  expect(picker.showPlaylistPicker.value).toBe(true)
  expect(picker.userMovieLists.value[0].items).toBeUndefined()
  expect(await picker.addToPlaylist(2, '片单')).toBe(true)
  expect(api.addMovieListItem).toHaveBeenCalledWith('session', { listId: 2, movieId: 8, note: '' }, 'Bearer')
  expect(picker.userMovieLists.value[0].items).toEqual([{ movieId: 8 }])
  expect(picker.showPlaylistPicker.value).toBe(false)
  expect(picker.playlistError.value).toBe('')
  scope.stop()
  expect(vi.getTimerCount()).toBe(0)
})
