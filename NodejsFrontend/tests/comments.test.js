import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useComments } from '../src/composables/useComments'
import { formatTime, mapComment } from '../src/utils/comments'

const state = vi.hoisted(() => ({ user: { id: 9 }, token: '' }))
vi.mock('../src/stores/authStore', () => ({ useAuthStore: () => ({ state }) }))

const response = (data) => Response.json({ success: true, data })
const request = vi.fn()

beforeEach(() => {
  state.token = 'test'
  vi.stubGlobal('fetch', request.mockReset().mockImplementation(async () => response([])))
})

afterEach(() => vi.unstubAllGlobals())

describe('评论', () => {
  it.each([['movie', 'movies'], ['character', 'anime-characters']])('将 %s 评论操作发到对应接口并刷新', async (type, resource) => {
    const thread = useComments(type, () => 22)
    const path = '/api/' + resource
    thread.newComment.value = { rating: 4, text: '好看' }
    await thread.submitComment()
    expect(request).toHaveBeenCalledWith(expect.stringContaining(path + '/22/comments'), expect.objectContaining({
      method: 'POST',
      headers: expect.objectContaining({ Authorization: 'Bearer test' }),
      body: JSON.stringify({ rating: 4, content: '好看' }),
    }))
    expect(thread.newComment.value).toEqual({ rating: 5, text: '' })
    await thread.toggleLike({ id: 13 })
    expect(request).toHaveBeenCalledWith(expect.stringContaining(path + '/comments/13/like'), expect.objectContaining({ method: 'POST' }))
    vi.stubGlobal('confirm', () => false)
    await thread.deleteComment({ id: 13 })
    expect(request).toHaveBeenCalledTimes(4)
    vi.stubGlobal('confirm', () => true)
    await thread.deleteComment({ id: 13 })
    expect(request).toHaveBeenCalledWith(expect.stringContaining(path + '/comments/13'), expect.objectContaining({ method: 'DELETE' }))
    expect(request).toHaveBeenLastCalledWith(expect.stringContaining(path + '/22/comments?sort=newest'), expect.objectContaining({ method: 'GET' }))
  })

  it('访客可浏览，不能提交、点赞或删除', async () => {
    state.token = ''
    const thread = useComments('movie', () => 3)
    thread.newComment.value.text = '评论'
    await thread.submitComment()
    await thread.toggleLike({ id: 1 })
    await thread.deleteComment({ id: 1 })
    await thread.loadComments()
    expect(request).toHaveBeenCalledTimes(1)
    expect(request.mock.calls[0][1].headers.Authorization).toBeUndefined()
  })

  it('慢请求不会覆盖新的排序或另一部电影', async () => {
    let movie = 1
    const thread = useComments('movie', () => movie)
    const first = Promise.withResolvers()
    request.mockReturnValueOnce(first.promise).mockResolvedValueOnce(response([{ id: 2 }]))
    const initial = thread.loadComments()
    await thread.setSort('hottest')
    expect(request.mock.calls[1][0]).toContain('sort=hottest')
    first.resolve(response([{ id: 1 }]))
    await initial
    expect(thread.comments.value[0].id).toBe(2)
    expect(thread.commentsLoading.value).toBe(false)
    const second = thread.loadComments()
    movie = 2
    await second
    expect(thread.comments.value[0].id).toBe(2)
  })

  it('请求失败时保留草稿，迟到的成功响应也不会清空新草稿', async () => {
    const thread = useComments('movie', () => 3)
    thread.newComment.value.text = '原草稿'
    request.mockResolvedValueOnce(Response.json({ success: false, message: '保存失败' }))
    await thread.submitComment()
    expect(thread.commentError.value).toBe('保存失败')
    expect(thread.newComment.value.text).toBe('原草稿')
    const retry = thread.submitComment()
    thread.newComment.value.text = '新草稿'
    await retry
    expect(thread.newComment.value.text).toBe('新草稿')
    expect(thread.commentError.value).toBe('')
  })

  it('兼容匿名、缺失字段和超出范围的星级', () => {
    expect(mapComment({ rating: -2 })).toMatchObject({ user: '匿名', rating: 0, time: '', liked: false })
    expect(mapComment({ rating: '99', nickname: '甲', username: '乙' })).toMatchObject({ user: '甲', rating: 5 })
  })

  it('在分、时、天和 30 天处切换显示方式', () => {
    const start = new Date('2026-04-01T08:00:00Z')
    const time = (minutes) => formatTime(start, start.getTime() + minutes * 60000)
    expect([0, 1, 59, 60, 1440, 43200].map(time)).toEqual([
      '刚刚', '1 分钟前', '59 分钟前', '1 小时前', '1 天前', start.toLocaleDateString('zh-CN'),
    ])
  })
})
