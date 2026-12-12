/** Show relative times within 30 days and local dates for older reviews. */
export const formatTime = (dateStr, now = Date.now()) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  const minutes = Math.floor((now - date) / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  return days < 30 ? `${days} 天前` : date.toLocaleDateString('zh-CN')
}

export const mapComment = (comment) => ({
  id: comment.id,
  userId: comment.userId,
  user: comment.nickname || comment.username || '匿名',
  rating: Math.min(5, Math.max(0, Math.trunc(Number(comment.rating)) || 0)),
  text: comment.content,
  time: formatTime(comment.createdAt),
  likesCount: comment.likesCount || 0,
  liked: comment.likedByCurrentUser || false,
  emotionTag: comment.emotionTag || '',
  sentiment: comment.sentiment || '',
})
