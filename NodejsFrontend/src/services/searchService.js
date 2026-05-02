const SEARCH_ENDPOINT = '/api/search'
const SUPPORTED_TYPES = new Set(['all', 'movie', 'actor', 'role'])

export class SearchServiceError extends Error {
  constructor(code, message) {
    super(message)
    this.name = 'SearchServiceError'
    this.code = code
  }
}

export const normalizeSearchType = (type) => {
  const value = typeof type === 'string' ? type.trim().toLowerCase() : 'all'
  return SUPPORTED_TYPES.has(value) ? value : 'all'
}

export const searchItems = async ({ query, type = 'all', signal } = {}) => {
  const keyword = typeof query === 'string' ? query.trim() : ''
  const normalizedType = normalizeSearchType(type)

  if (!keyword) {
    return {
      query: '',
      type: normalizedType,
      results: [],
    }
  }

  const params = new URLSearchParams({ q: keyword, type: normalizedType })
  const response = await fetch(`${SEARCH_ENDPOINT}?${params.toString()}`, {
    headers: {
      Accept: 'application/json',
    },
    signal,
  })

  let payload
  try {
    payload = await response.json()
  } catch (error) {
    throw new SearchServiceError('INVALID_SEARCH_RESPONSE', '搜索服务返回了无法解析的数据')
  }

  if (!response.ok || !payload?.success) {
    throw new SearchServiceError(
      payload?.code || `HTTP_${response.status}`,
      payload?.message || '搜索服务暂时不可用'
    )
  }

  const data = payload.data || {}
  return {
    query: typeof data.query === 'string' ? data.query : keyword,
    type: normalizeSearchType(data.type),
    results: Array.isArray(data.results) ? data.results : [],
  }
}
