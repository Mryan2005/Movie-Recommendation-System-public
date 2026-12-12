import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, originalImage, proxyImage } from './profileMapping'

/** Custom items have independent IDs and must never be sent as catalog IDs. */
export function mapPreferences(data) {
  return {
    // 偏好接口按整组替换，当前表单未展示的旧版角色也必须随请求保留。
    cosplayRoles: (data?.cosplayRoles || []).map(({ name, source, imageUrl }) => ({ name, source, imageUrl })),
    favoriteActors: (data?.favoriteActors || []).map(mapActor),
    favoriteRoles: [
      ...(data?.favoriteRoles || []).map((role) => ({ ...mapCharacter(role), sourceType: 'catalog' })),
      ...(data?.customRoles || []).map((role) => ({ ...mapCustomRole(role), sourceType: 'custom' })),
    ],
    likedMovies: [
      ...(data?.favoriteMovies || []).map((movie) => ({ ...mapMovie(movie), sourceType: 'catalog' })),
      ...(data?.customMovies || []).map((movie) => ({ ...mapCustomMovie(movie), sourceType: 'custom' })),
    ],
    favoriteLanguages: (data?.favoriteLanguages || []).map((lang) => ({
      id: lang.id,
      name: lang.name,
      image: lang.imageUrl ? proxyImage(lang.imageUrl) : createThumb(lang.name),
    })),
  }
}

export const mapMovieLists = (lists) => (lists || []).map((list) => ({
  id: list.id,
  name: list.name || '',
  items: list.items || [],
}))

export const buildPreferencePayload = ({
  favoriteActors, favoriteRoles, likedMovies, favoriteLanguages, cosplayRoles,
}) => ({
  cosplayRoles,
  favoriteActorIds: favoriteActors.map((item) => item.id),
  favoriteRoleIds: favoriteRoles.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteMovieIds: likedMovies.filter((item) => item.sourceType !== 'custom').map((item) => item.id),
  favoriteLanguages: favoriteLanguages.map((item) => ({ name: item.name, imageUrl: originalImage(item.image) })),
  customRoles: favoriteRoles
    .filter((item) => item.sourceType === 'custom')
    .map((item) => ({
      name: item.name,
      source: item.from,
      summary: item.summary,
      traits: item.traits || [],
      imageUrl: originalImage(item.image),
    })),
  customMovies: likedMovies
    .filter((item) => item.sourceType === 'custom')
    .map((item) => ({
      title: item.title,
      genre: item.genre,
      language: item.language,
      type: item.type,
      director: item.director,
      summary: item.summary,
      year: item.year,
      imageUrl: originalImage(item.image),
    })),
})
