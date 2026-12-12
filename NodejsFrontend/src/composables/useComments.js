import { computed, ref } from 'vue'
import { useAuthStore } from '../stores/authStore'
import {
  listMovieComments, createMovieComment, toggleCommentLike, deleteMovieComment,
  listCharacterComments, createCharacterComment, toggleCharacterCommentLike, deleteCharacterComment,
} from '../services/authApi'
import { mapComment } from '../utils/comments'

const commentApis = {
  movie: {
    list: listMovieComments,
    create: createMovieComment,
    like: toggleCommentLike,
    remove: deleteMovieComment,
  },
  character: {
    list: listCharacterComments,
    create: createCharacterComment,
    like: toggleCharacterCommentLike,
    remove: deleteCharacterComment,
  },
}

const emptyComment = () => ({ rating: 5, text: '' })

/**
 * Keep each comment thread independent, including sorting, drafts and in-flight requests.
 * @param {'movie'|'character'} type
 * @param {() => number | undefined} getId ID of the currently displayed item
 */
export function useComments(type, getId) {
  const api = commentApis[type]
  const { state } = useAuthStore()
  const currentUserId = computed(() => state.user?.id)
  const comments = ref([])
  const commentsLoading = ref(false)
  const newComment = ref(emptyComment())
  const sortMode = ref('newest')
  const commentError = ref('')
  let requestNumber = 0

  async function loadComments(id = getId()) {
    if (!id) return
    const request = ++requestNumber
    commentsLoading.value = true
    commentError.value = ''
    try {
      const rows = await api.list(id, sortMode.value, state.token)
      if (request === requestNumber && id === getId()) {
        comments.value = (rows || []).map(mapComment)
      }
    } catch (error) {
      if (request === requestNumber && id === getId()) {
        comments.value = []
        commentError.value = error.message || '加载评论失败'
      }
    } finally {
      if (request === requestNumber) commentsLoading.value = false
    }
  }

  function setSort(mode) {
    sortMode.value = mode
    return loadComments()
  }

  async function update(action) {
    const id = getId()
    if (!state.token || !id) return
    commentError.value = ''
    try {
      await action(state.token, id)
      if (getId() === id) await loadComments(id)
    } catch (error) {
      if (getId() === id) commentError.value = error.message || '评论操作失败'
    }
  }

  function submitComment() {
    const { rating, text } = newComment.value
    if (!text) return
    return update(async (token, id) => {
      await api.create(token, id, { rating, content: text })
      if (getId() === id && newComment.value.text === text) newComment.value = emptyComment()
    })
  }

  function toggleLike(comment) {
    return update((token) => api.like(token, comment.id))
  }

  function deleteComment(comment) {
    if (!state.token || !getId() || !confirm('确定删除该评论吗？')) return
    return update((token) => api.remove(token, comment.id))
  }

  return {
    comments, commentsLoading, newComment, sortMode, currentUserId, commentError,
    loadComments, setSort, submitComment, toggleLike, deleteComment,
  }
}
