import { describe, expect, it } from 'vitest'
import {
  buildActorDetail, buildActorWithPosters, createMovieThumb, createThumb, formatFilmRole,
} from '../src/utils/profileMapping'

const actor = {
  id: 12,
  name: '小青',
  introduction: '简介',
  occupation: '演员',
  highlights: ['代表作品'],
  filmList: [
    { movieId: 1, title: '第一部', role: '主角', year: '2024', posterImageUrl: 'poster.jpg' },
    { movieId: 2, title: '第二部' },
  ],
}

describe('actor details', () => {
  it('keeps the profile modal’s initial and extended fields separate from the actor page', () => {
    const profile = buildActorDetail(actor, { profile: true })
    const page = buildActorDetail(actor)
    expect(profile).toMatchObject({
      image: createThumb('小'), bio: actor.introduction,
      occupation: actor.occupation, highlights: actor.highlights,
    })
    expect(decodeURIComponent(page.image)).toContain('>小青</text>')
    expect(page).toMatchObject({ occupation: '', highlights: [] })
    expect(profile.films).toEqual(page.films)
    expect(page.films).toEqual([
      { movieId: 1, title: '第一部', role: '主角', year: '2024' },
      { movieId: 2, title: '第二部', role: '', year: '' },
    ])
  })

  it('proxies images and fills missing posters using the current view’s thumbnail', () => {
    const page = buildActorWithPosters({ ...actor, imageUrl: 'photo.jpg' })
    expect(page.image).toBe('/image-proxy?url=photo.jpg')
    expect(page.films[0].poster).toBe('/image-proxy?url=poster.jpg')
    expect(decodeURIComponent(page.films[1].poster)).toContain('>第二部</text>')
    const modal = buildActorWithPosters(actor, createMovieThumb)
    expect(modal.image).toBe(createMovieThumb(actor.name))
    expect(modal.films[1].poster).toBe(createMovieThumb('第二部'))
  })

  it('handles missing profile data and film lists', () => {
    expect(buildActorDetail({}, { profile: true })).toMatchObject({
      image: createThumb('A'), films: [], highlights: [], bio: '暂无简介。',
    })
    expect(buildActorWithPosters({ id: 1, name: '测试' }).films).toEqual([])
  })
})

it('distinguishes job titles from character names using the original credit rules', () => {
  for (const role of ['演员', '配音', '导演']) {
    expect(formatFilmRole(role)).toBe(role)
    expect(formatFilmRole(role, 'compact')).toBe(role)
  }
  expect(formatFilmRole('Co-director')).toBe('Co-director')
  expect(formatFilmRole('编剧')).toBe('编剧')
  expect(formatFilmRole('编剧', 'compact')).toBe('饰 编剧')
  expect(formatFilmRole('主角')).toBe('饰 主角')
  expect(formatFilmRole('')).toBe('')
})
