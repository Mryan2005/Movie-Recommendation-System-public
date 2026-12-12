import { effectScope, nextTick, ref } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { filterProfileItems, useProfileLists } from '../src/composables/useProfileLists'
import { useGenres } from '../src/composables/useGenres'
import { useCatalogSelection } from '../src/composables/useCatalogSelection'
import { buildPreferencePayload, mapPreferences } from '../src/utils/preferences'
import { buildMovieDetail } from '../src/utils/profileMapping'

describe('偏好数据', () => {
  it('只把目录 ID 写入收藏，自定义电影和角色即使 ID 重叠也能保留', () => {
    const url = 'https://example.org/poster.jpg'
    const data = {
      favoriteMovies: [{ id: 3, title: '电影' }],
      favoriteActors: [{ id: 8, name: '演员' }],
      favoriteRoles: [{ id: 9, name: '角色' }],
      favoriteLanguages: [{ name: '国语', imageUrl: url }],
      customMovies: [{ id: 3, title: '自定义', genre: '剧情', imageUrl: url }],
      customRoles: [{ id: 9, name: '小明', source: '自定义', traits: ['友善'], imageUrl: url }],
    }
    const preferences = mapPreferences(data)
    expect(preferences.likedMovies[1].id).toBeUndefined()
    expect(preferences.likedMovies[1].image).toBe('/image-proxy?url=' + url)
    const payload = buildPreferencePayload(preferences)
    expect(payload).toMatchObject({
      favoriteMovieIds: [3], favoriteActorIds: [8], favoriteRoleIds: [9],
      favoriteLanguages: data.favoriteLanguages,
      customMovies: [{ title: '自定义', genre: '剧情', imageUrl: url }],
      customRoles: [{ name: '小明', source: '自定义', traits: ['友善'], imageUrl: url }],
    })
  })

  it('整组保存时保留旧版角色，不回传服务端分配的 ID', () => {
    const role = { name: '小明', source: '电影', imageUrl: 'https://example.org/role' }
    const data = mapPreferences({ cosplayRoles: [{ id: 9, ...role }] })
    data.favoriteLanguages.push({ name: '国语', image: '' })
    expect(buildPreferencePayload(data).cosplayRoles).toEqual([role])
  })

  it('清除旧图片地址的重复代理前缀，保留内嵌图片', () => {
    const data = mapPreferences({ favoriteLanguages: [
      { name: '国语', imageUrl: '/image-proxy?url=/image-proxy?url=https://example.org/a' },
      { name: '英语', imageUrl: 'data:image/svg+xml,abc' },
    ] })
    expect(buildPreferencePayload(data).favoriteLanguages.map((item) => item.imageUrl))
      .toEqual(['https://example.org/a', 'data:image/svg+xml,abc'])
  })

  it('电影演职员优先使用结构化数据并兼容旧字符串', () => {
    const movie = { title: '电影', cast: '甲 / 乙，丙、 丁', releasePremiere: '2021-05-06' }
    expect(buildMovieDetail(movie).cast.map(({ name }) => name)).toEqual(['甲', '乙', '丙', '丁'])
    const credits = [{ name: '演员', actorId: 12, role: '主角' }]
    expect(buildMovieDetail({ ...movie, castList: credits })).toMatchObject({
      year: '2021', cast: [{ name: '演员', id: 12, role: '主角' }],
    })
  })

  it('新选择的题材会从另一组移除，支持多种分隔符与重置', () => {
    const genres = useGenres('科幻，动作, 剧情、动作')
    expect([...genres.selectedGenres.value]).toEqual(['科幻', '动作', '剧情'])
    genres.toggleDislikedGenre('剧情')
    expect(genres.selectedGenres.value.has('剧情')).toBe(false)
    expect(genres.dislikedGenres.value.has('剧情')).toBe(true)
    genres.toggleGenre('剧情')
    expect(genres.dislikedGenres.value.size).toBe(0)
    genres.toggleGenre('剧情')
    expect(genres.selectedGenres.value.has('剧情')).toBe(false)
    genres.resetGenres(null, '音乐')
    expect(genres.selectedGenres.value.size).toBe(0)
    expect([...genres.dislikedGenres.value]).toEqual(['音乐'])
  })
})

describe('目录搜索', () => {
  afterEach(() => vi.useRealTimers())

  it('快速输入只查最后一个关键词，过期结果不会覆盖新结果或已选项', async () => {
    vi.useFakeTimers()
    const pending = Promise.withResolvers()
    const list = vi.fn().mockReturnValueOnce(pending.promise).mockResolvedValue({ items: [{ id: 2 }] })
    const scope = effectScope()
    const search = scope.run(() => useCatalogSelection(list, 20))
    search.keyword.value = 'a'
    await nextTick()
    search.keyword.value = 'abc '
    await vi.advanceTimersByTimeAsync(300)
    expect(list).toHaveBeenCalledExactlyOnceWith(1, 20, 'abc')
    search.toggle({ id: 1 })
    search.keyword.value = '其他'
    await vi.advanceTimersByTimeAsync(300)
    pending.resolve({ items: [{ id: 1 }] })
    await nextTick()
    expect(search.results.value).toEqual([{ id: 2 }])
    expect(search.loading.value).toBe(false)
    expect(search.isSelected({ id: 1 })).toBe(true)
    search.toggle({ id: 1 })
    expect(search.selected.value).toHaveLength(0)
    scope.stop()
  })

  it('清空或卸载取消未发送的搜索，错误时解除加载状态', async () => {
    vi.useFakeTimers()
    const list = vi.fn().mockRejectedValue(new Error('断网'))
    const scope = effectScope()
    const search = scope.run(() => useCatalogSelection(list, 50))
    search.keyword.value = '甲'
    await vi.advanceTimersByTimeAsync(300)
    expect(search.loading.value).toBe(false)
    expect(search.results.value).toEqual([])
    search.keyword.value = '乙'
    await nextTick()
    search.keyword.value = ' '
    await vi.advanceTimersByTimeAsync(300)
    expect(search.loading.value).toBe(false)
    search.keyword.value = '丙'
    await nextTick()
    scope.stop()
    await vi.advanceTimersByTimeAsync(300)
    expect(list).toHaveBeenCalledTimes(1)
  })
})

describe('主页列表', () => {
  it('按导演筛选并按对象身份定位同名电影', () => {
    const movies = ref([{ title: '同名', director: 'A' }, { title: '同名', director: 'B' }])
    const { openList, listModal } = useProfileLists({ movie: movies })
    openList('movie')
    const filtered = filterProfileItems('movie', listModal.value.items, ' b ')
    expect(filtered).toHaveLength(1)
    expect(filtered[0]).toBe(movies.value[1])
    movies.value = movies.value.filter((item) => !filtered.includes(item))
    expect(listModal.value.items).toEqual([{ title: '同名', director: 'A' }])
  })

  it('片单支持按片名查询，打开影片不重置底层片单', () => {
    const list = { id: 15, name: '收藏', items: [{ movie: { id: 31, title: '星期日' } }] }
    const { openList, listModal, openDetail, detailModal, closeList } = useProfileLists({ movieList: ref([list]) })
    openList('movieList', list.id)
    expect(filterProfileItems('movieList', listModal.value.items, '星期日')).toHaveLength(1)
    openDetail('movie', list.items[0].movie)
    expect(detailModal.value.item.id).toBe(31)
    expect(listModal.value.initialPlaylistId).toBe(15)
    closeList()
    expect(listModal.value).toBeNull()
  })
})
