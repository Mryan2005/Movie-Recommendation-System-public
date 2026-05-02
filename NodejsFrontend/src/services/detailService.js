const DETAIL_ENDPOINT = '/api/search'
const SUPPORTED_DETAIL_TYPES = new Set(['movie', 'actor', 'role'])

export class DetailServiceError extends Error {
  constructor(code, message, status) {
    super(message)
    this.name = 'DetailServiceError'
    this.code = code
    this.status = status
  }
}

export const createPlaceholderImage = (label, color = '#1e3a8a', width = 140, height = 180) =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='${width}' height='${height}'><rect width='100%' height='100%' rx='12' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='20' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

export const displayImage = (detail, color = '#1e3a8a') => {
  if (detail?.imageUrl) return detail.imageUrl
  const title = typeof detail?.title === 'string' && detail.title.trim() ? detail.title.trim().slice(0, 2) : '详情'
  return createPlaceholderImage(title, color)
}

export const fetchDetail = async (type, id, { signal } = {}) => {
  const normalizedType = typeof type === 'string' ? type.trim().toLowerCase() : ''
  const normalizedId = typeof id === 'string' ? id.trim() : ''
  if (!SUPPORTED_DETAIL_TYPES.has(normalizedType) || !normalizedId) {
    throw new DetailServiceError('INVALID_DETAIL_REQUEST', '详情请求参数无效', 400)
  }

  const response = await fetch(
    `${DETAIL_ENDPOINT}/${encodeURIComponent(normalizedType)}/${encodeURIComponent(normalizedId)}`,
    {
      headers: {
        Accept: 'application/json',
      },
      signal,
    }
  )

  let payload
  try {
    payload = await response.json()
  } catch (error) {
    throw new DetailServiceError('INVALID_DETAIL_RESPONSE', '详情服务返回了无法解析的数据', response.status)
  }

  if (!response.ok || !payload?.success) {
    throw new DetailServiceError(
      payload?.code || `HTTP_${response.status}`,
      payload?.message || '详情服务暂时不可用',
      response.status
    )
  }

  return payload.data
}
