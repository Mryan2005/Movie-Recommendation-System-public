const IMAGE_PROXY = '/image-proxy?url='

export const proxyImage = (url) => {
  if (!url) return ''
  if (url.startsWith('data:') || url.startsWith(IMAGE_PROXY)) return url
  if (url.includes('wsrv.nl/')) return url
  return IMAGE_PROXY + url
}

/** 保存偏好时只提交源地址，并兼容历史数据中的重复代理前缀。 */
export function originalImage(url) {
  while (url?.startsWith(IMAGE_PROXY)) url = url.slice(IMAGE_PROXY.length)
  return url
}

export const createThumb = (label, color = '#334155') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='14' fill='${color}'/><text x='50%' y='55%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='20' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

export const parseTraits = (raw) => {
  if (!raw) return []
  return raw
    .split(/[，,]/)
    .map((item) => item.trim())
    .filter(Boolean)
}

export const mapActor = (actor) => ({
  id: actor.id,
  name: actor.name,
  image: actor.imageUrl ? proxyImage(actor.imageUrl) : createThumb(actor.name),
  bio: actor.introduction || '',
  highlights: [],
  films: [],
})

const createActorThumb = (label) =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='180'><rect width='100%' height='100%' rx='12' fill='#1e3a8a'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='18' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const actorSummary = (data, thumbnail) => ({
  id: data.id,
  name: data.name,
  image: data.imageUrl ? proxyImage(data.imageUrl) : thumbnail(data.name),
  bio: data.introduction || '暂无简介。',
})

const filmCredit = (film) => ({
  movieId: film.movieId,
  title: film.title,
  year: film.year || '',
  role: film.role || '',
})

/** 个人资料弹窗使用首字头像，并展示演员的扩展资料。 */
export function buildActorDetail(data, { profile = false } = {}) {
  const info = profile ? data : {}
  const thumbnail = profile ? (name) => createThumb(name?.[0] || 'A') : createActorThumb
  return {
    ...actorSummary(data, thumbnail),
    enName: info.enName || '',
    nationality: info.nationality || '',
    birthdate: info.birthdate || '',
    birthplace: info.birthplace || '',
    occupation: info.occupation || '',
    highlights: info.highlights || [],
    films: (data.filmList || []).map(filmCredit),
  }
}

/** 演员独立页和电影页的作品卡片使用各自尺寸的占位图。 */
export const buildActorWithPosters = (data, thumbnail = createActorThumb) => ({
  ...actorSummary(data, thumbnail),
  films: (data.filmList || []).map((film) => ({
    ...filmCredit(film),
    poster: film.posterImageUrl ? proxyImage(film.posterImageUrl) : thumbnail(film.title),
  })),
})

const compactCredits = new Set(['演员', '配音', '导演'])
const credits = new Set([
  ...compactCredits, '编剧', '自己', '制片人', '摄影', '剪辑', '音乐', '作曲', '监制',
  '摄影指导', '原著作者', '联合执导', '总导演', '联合导演', '演出', 'Co-director',
])

/** 作品卡片只保留三种职务原文，代表作品列表还会识别其他幕后职务。 */
export function formatFilmRole(role, mode = 'full') {
  if (!role) return ''
  const labels = mode === 'compact' ? compactCredits : credits
  return labels.has(role) ? role : `饰 ${role}`
}

export const mapCharacter = (character) => ({
  id: character.id,
  name: character.name,
  from: character.attributes || '',
  attributes: character.attributes || '',
  image: character.imageUrl ? proxyImage(character.imageUrl) : createThumb(character.name),
  summary: character.content || '',
  traits: parseTraits(character.attributes),
})

export const mapCustomRole = (role) => ({
  customId: role.id,
  name: role.name,
  from: role.source || '',
  image: role.imageUrl ? proxyImage(role.imageUrl) : createThumb(role.name),
  summary: role.summary || '',
  traits: Array.isArray(role.traits) ? role.traits : [],
})

export const mapMovie = (movie) => ({
  id: movie.id,
  title: movie.title,
  genre: movie.genre || movie.mainType || '',
  language: movie.language || '',
  type: movie.mainType || '',
  image: movie.posterImageUrl ? proxyImage(movie.posterImageUrl) : createThumb(movie.title),
  director: movie.director || '',
  summary: movie.synopsis || '',
  year: movie.releasePremiere?.slice(0, 4),
  movieTags: movie.movieTags || movie.movie_tags || '',
})

export const mapCustomMovie = (movie) => ({
  customId: movie.id,
  title: movie.title,
  genre: movie.genre || '',
  language: movie.language || '',
  type: movie.type || '',
  image: movie.imageUrl ? proxyImage(movie.imageUrl) : createThumb(movie.title),
  director: movie.director || '',
  summary: movie.summary || '',
  year: movie.year || '',
  movieTags: movie.movieTags || movie.movie_tags || '',
})

export const createMovieThumb = (label, color = '#1e3a8a') =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns='http://www.w3.org/2000/svg' width='140' height='200'><rect width='100%' height='100%' rx='10' fill='${color}'/><text x='50%' y='52%' dominant-baseline='middle' text-anchor='middle' fill='white' font-size='16' font-family='Inter, sans-serif'>${label}</text></svg>`
  )}`

const movieCast = ({ castList, cast }) => {
  if (castList?.length) {
    return castList.map(({ actorId, name, role, imageUrl }) => ({
      id: actorId,
      name,
      role: role || '',
      image: imageUrl ? proxyImage(imageUrl) : createMovieThumb(name),
    }))
  }
  return (cast || '')
    .split(/[、/,，]/)
    .map((name) => name.trim())
    .filter(Boolean)
    .map((name) => ({ id: null, name, role: '', image: createMovieThumb(name) }))
}

/** Normalize both structured credits and legacy cast strings for every movie detail view. */
export const buildMovieDetail = (data) => ({
  id: data.id,
  title: data.title,
  originalTitle: data.aka || '',
  year: data.releasePremiere?.slice(0, 4) || '',
  duration: data.runtime ? `${data.runtime} 分钟` : '',
  genres: [data.genre, data.mainType].filter(Boolean),
  director: data.director || '',
  rating: null,
  ratingCount: '',
  summary: data.synopsis || '暂无简介。',
  movieTags: data.movieTags || data.movie_tags || '',
  cast: movieCast(data),
  image: data.posterImageUrl ? proxyImage(data.posterImageUrl) : createMovieThumb(data.title),
  country: data.countryRegion || '',
  language: data.language || '',
  releaseDate: data.releasePremiere || '',
})
