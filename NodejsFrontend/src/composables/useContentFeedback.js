import { onScopeDispose, ref, toValue } from 'vue'
import { submitFeedback } from '../services/authApi'
import { useDetailSession } from './useDetailSession'

/** 电影、演员和角色共用的纠错表单，每次重新打开都清空上一次的状态。 */
export function useContentFeedback(type, item) {
  const { state, requireLogin } = useDetailSession()
  const showFeedbackForm = ref(false)
  const feedbackContent = ref('')
  const feedbackLoading = ref(false)
  const feedbackMessage = ref('')
  const feedbackError = ref('')
  let closeTimer
  let formVersion = 0

  function resetForm() {
    clearTimeout(closeTimer)
    formVersion++
    feedbackContent.value = ''
    feedbackLoading.value = false
    feedbackMessage.value = ''
    feedbackError.value = ''
  }

  function toggleFeedbackForm() {
    if (!requireLogin()) return
    resetForm()
    showFeedbackForm.value = !showFeedbackForm.value
  }

  async function submitFeedbackHandler() {
    const target = toValue(item)
    const content = feedbackContent.value.trim()
    if (!state.token || !content || !target?.id || feedbackLoading.value) return

    const version = formVersion
    const kind = toValue(type)
    const targetType = kind === 'movie' || kind === 'actor' ? kind : 'character'
    clearTimeout(closeTimer)
    feedbackLoading.value = true
    feedbackMessage.value = ''
    feedbackError.value = ''
    try {
      await submitFeedback(state.token, {
        targetId: target.id,
        targetType,
        targetName: targetType === 'movie' ? target.title : target.name,
        content,
      })
      if (version !== formVersion) return
      feedbackContent.value = ''
      feedbackMessage.value = '感谢您的纠错反馈！'
      closeTimer = setTimeout(() => {
        showFeedbackForm.value = false
        feedbackMessage.value = ''
      }, 2000)
    } catch (err) {
      if (version === formVersion) feedbackError.value = err.message || '提交失败，请稍后重试'
    } finally {
      if (version === formVersion) feedbackLoading.value = false
    }
  }

  onScopeDispose(resetForm)
  return {
    showFeedbackForm, feedbackContent, feedbackLoading, feedbackMessage, feedbackError,
    toggleFeedbackForm, submitFeedbackHandler,
  }
}
