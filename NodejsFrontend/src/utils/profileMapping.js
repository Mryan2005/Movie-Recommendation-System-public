const IMAGE_PROXY = '/image-proxy?url='

export const proxyImage = (url) => {
  if (!url) return ''
  if (url.startsWith('data:')) return url
  if (url.includes('wsrv.nl/')) return url
  return IMAGE_PROXY + url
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
