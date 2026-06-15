const normalizeBaseUrl = (baseUrl) => baseUrl.replace(/\/+$/, '')

const resolveApiBaseUrl = () => {
  const envUrl = import.meta.env.VITE_PORTAL_API_BASE_URL?.trim()
  if (envUrl) return normalizeBaseUrl(envUrl)
  return import.meta.env.DEV ? 'http://localhost:8081' : ''
}

const API_BASE_URL = resolveApiBaseUrl()

const parseResponse = async (response) => {
  const payload = await response.json().catch(() => null)

  if (!response.ok || payload?.success === false) {
    const message = payload?.message || `请求失败：${response.status}`
    const error = new Error(message)
    error.code = payload?.code || response.status
    throw error
  }

  return payload?.data ?? null
}

const buildAuthHeader = (token, tokenType = 'Bearer') => {
  if (!token) return {}
  const normalizedType = tokenType?.trim() || 'Bearer'
  return { Authorization: `${normalizedType} ${token}` }
}

const request = async (path, options = {}) => {
  const headers = {
    'Content-Type': 'application/json',
    ...options.headers,
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers,
  })

  return parseResponse(response)
}

const requestWithAuth = (path, token, options = {}) =>
  request(path, {
    ...options,
    headers: {
      ...buildAuthHeader(token, options.tokenType),
      ...options.headers,
    },
  })

export const register = (payload) =>
  request('/api/auth/register', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const login = (payload) =>
  request('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const getCurrentUser = (token, tokenType) =>
  requestWithAuth('/api/users/me', token, {
    method: 'GET',
    tokenType,
  })

export const logout = (token, tokenType) =>
  requestWithAuth('/api/auth/logout', token, {
    method: 'POST',
    tokenType,
  })

export const updateUserSettings = (token, payload, tokenType) =>
  requestWithAuth('/api/users/me/settings', token, {
    method: 'PATCH',
    body: JSON.stringify(payload),
    tokenType,
  })

export const changePassword = (token, payload, tokenType) =>
  requestWithAuth('/api/users/me/password', token, {
    method: 'PATCH',
    body: JSON.stringify(payload),
    tokenType,
  })

export const getUserPreferences = (token, tokenType) =>
  requestWithAuth('/api/users/me/preferences', token, {
    method: 'GET',
    tokenType,
  })

export const updateUserPreferences = (token, payload, tokenType) =>
  requestWithAuth('/api/users/me/preferences', token, {
    method: 'PUT',
    body: JSON.stringify(payload),
    tokenType,
  })

export const getUserPublicProfile = (userId) => request(`/api/users/${userId}/profile`, { method: 'GET' })

export const listMovieListItems = (token, tokenType) =>
  requestWithAuth('/api/users/me/movie-list', token, {
    method: 'GET',
    tokenType,
  })

export const createMovieList = (token, payload, tokenType) =>
  requestWithAuth('/api/users/me/movie-lists', token, {
    method: 'POST',
    body: JSON.stringify(payload),
    tokenType,
  })

export const deleteMovieList = (token, listId, tokenType) =>
  requestWithAuth(`/api/users/me/movie-lists/${listId}`, token, {
    method: 'DELETE',
    tokenType,
  })

export const addMovieListItem = (token, payload, tokenType) =>
  requestWithAuth('/api/users/me/movie-list', token, {
    method: 'POST',
    body: JSON.stringify(payload),
    tokenType,
  })

export const updateMovieListItem = (token, itemId, payload, tokenType) =>
  requestWithAuth(`/api/users/me/movie-list/${itemId}`, token, {
    method: 'PATCH',
    body: JSON.stringify(payload),
    tokenType,
  })

export const deleteMovieListItem = (token, itemId, tokenType) =>
  requestWithAuth(`/api/users/me/movie-list/${itemId}`, token, {
    method: 'DELETE',
    tokenType,
  })

export const updateFavoriteMovies = (token, ids, tokenType) =>
  requestWithAuth('/api/users/me/favorites/movies', token, {
    method: 'PUT',
    body: JSON.stringify({ ids }),
    tokenType,
  })

export const updateFavoriteAnimeCharacters = (token, ids, tokenType) =>
  requestWithAuth('/api/users/me/favorites/anime-characters', token, {
    method: 'PUT',
    body: JSON.stringify({ ids }),
    tokenType,
  })

export const updateFavoriteActors = (token, ids, tokenType) =>
  requestWithAuth('/api/users/me/favorites/actors', token, {
    method: 'PUT',
    body: JSON.stringify({ ids }),
    tokenType,
  })

const buildQuery = (params) => {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value === undefined || value === null) return
    const text = String(value).trim()
    if (!text) return
    query.set(key, text)
  })
  return query.toString()
}

export const listMovies = (page = 1, size = 20, keywordOrFilters = '') => {
  const filters =
    typeof keywordOrFilters === 'string'
      ? { keyword: keywordOrFilters }
      : (keywordOrFilters ?? {})
  const query = buildQuery({ page, size, ...filters })
  return request(`/api/movies?${query}`, { method: 'GET' })
}

export const listLatestMovies = () => request('/api/movies/latest', { method: 'GET' })

export const getMovie = (id) => request(`/api/movies/${id}`, { method: 'GET' })

export const getMovieCharacters = (id) => request(`/api/movies/${id}/characters`, { method: 'GET' })

export const createMovieComment = (token, movieId, payload) =>
  requestWithAuth(`/api/movies/${movieId}/comments`, token, {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const listMovieComments = (movieId, sort = 'newest', token) => {
  const headers = token ? buildAuthHeader(token) : {}
  return request(`/api/movies/${movieId}/comments?sort=${sort}`, { method: 'GET', headers })
}

export const toggleCommentLike = (token, commentId) =>
  requestWithAuth(`/api/movies/comments/${commentId}/like`, token, { method: 'POST' })

export const deleteMovieComment = (token, commentId) =>
  requestWithAuth(`/api/movies/comments/${commentId}`, token, { method: 'DELETE' })

export const listMyComments = (token) =>
  requestWithAuth('/api/movies/comments/my', token, { method: 'GET' })

export const listAnimeCharacters = (page = 1, size = 20, keyword = '') =>
  request(`/api/anime-characters?${buildQuery({ page, size, keyword })}`, { method: 'GET' })

export const getAnimeCharacter = (id) => request(`/api/anime-characters/${id}`, { method: 'GET' })

export const getAnimeCharacterMovies = (id) => request(`/api/anime-characters/${id}/movies`, { method: 'GET' })

export const createCharacterComment = (token, characterId, payload) =>
  requestWithAuth(`/api/anime-characters/${characterId}/comments`, token, { method: 'POST', body: JSON.stringify(payload) })

export const listCharacterComments = (characterId, sort = 'newest', token) => {
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  return request(`/api/anime-characters/${characterId}/comments?sort=${sort}`, { method: 'GET', headers })
}

export const toggleCharacterCommentLike = (token, commentId) =>
  requestWithAuth(`/api/anime-characters/comments/${commentId}/like`, token, { method: 'POST' })

export const deleteCharacterComment = (token, commentId) =>
  requestWithAuth(`/api/anime-characters/comments/${commentId}`, token, { method: 'DELETE' })

export const listActors = (page = 1, size = 20, keyword = '') =>
  request(`/api/actors?${buildQuery({ page, size, keyword })}`, { method: 'GET' })

export const getActor = (id) => request(`/api/actors/${id}`, { method: 'GET' })

export const listUsers = (page = 1, size = 20, options = {}) =>
  request(`/api/users/search?${buildQuery({ page, size, ...options })}`, { method: 'GET' })

// ---- RecommendationModule (Vite proxy → port 8082, 不走 API_BASE_URL) ----

const requestRecommend = (path) =>
  fetch(`${import.meta.env.DEV ? '' : (API_BASE_URL || '')}${path}`)
    .then(async (r) => {
      if (!r.ok) throw new Error(`Recommend API error: ${r.status}`)
      const json = await r.json()
      // 兼容 code=0 或 code=200
      if (json.code === 0 || json.code === 200) return json.data
      return Promise.reject(new Error(json.message))
    })

export const getRecommendations = (userId, topK = 20, type = '') =>
  requestRecommend(`/api/recommendations?userId=${userId}&topK=${topK}${type ? `&type=${encodeURIComponent(type)}` : ''}`)

export const submitFeedback = (token, payload) =>
  requestWithAuth('/api/feedback', token, {
    method: 'POST',
    body: JSON.stringify(payload),
  })
