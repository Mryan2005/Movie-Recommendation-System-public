<script setup lang="ts">
import { useContentFeedback } from '../composables/useContentFeedback'

interface FeedbackItem {
  id?: number | string
  title?: string
  name?: string
}

interface Props {
  type: 'movie' | 'actor' | 'character' | 'role' | 'cos'
  item?: FeedbackItem | null
  placeholder?: string
  ghost?: boolean
}

const props = defineProps<Props>()
const placeholders = {
  movie: '请描述内容中的错误，例如：上映日期有误、导演信息不正确…',
  actor: '请描述内容中的错误，例如：简介信息有误、作品列表不完整…',
  character: '请描述内容中的错误，例如：角色简介有误、属性信息不正确…',
}
const {
  showFeedbackForm, feedbackContent, feedbackLoading, feedbackMessage, feedbackError,
  toggleFeedbackForm, submitFeedbackHandler,
} = useContentFeedback(() => props.type, () => props.item)
</script>

<template>
  <div>
    <button class="ghost-btn tiny" type="button" @click="toggleFeedbackForm">
      {{ showFeedbackForm ? '取消纠错' : '📝 内容纠错' }}
    </button>
    <div v-if="showFeedbackForm" class="feedback-form">
      <textarea
        v-model="feedbackContent"
        :placeholder="placeholder || placeholders[type === 'movie' || type === 'actor' ? type : 'character']"
        class="feedback-textarea"
        rows="3"
      ></textarea>
      <div class="feedback-actions">
        <button
          :class="ghost ? 'ghost-btn tiny' : 'feedback-submit'"
          type="button"
          :disabled="feedbackLoading || !feedbackContent.trim()"
          @click="submitFeedbackHandler"
        >
          {{ feedbackLoading ? '提交中...' : '提交' }}
        </button>
      </div>
      <p v-if="feedbackMessage" class="alert success">{{ feedbackMessage }}</p>
      <p v-if="feedbackError" class="alert error">{{ feedbackError }}</p>
    </div>
  </div>
</template>

<style scoped>
.feedback-form {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.feedback-textarea {
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.15);
  background: rgba(15, 23, 42, 0.04);
  color: #1e293b;
  font-size: 13px;
  outline: none;
  resize: vertical;
  font-family: inherit;
}
.feedback-textarea::placeholder {
  color: rgba(15, 23, 42, 0.38);
}
.feedback-actions {
  display: flex;
  gap: 6px;
}
.feedback-submit {
  padding: 6px 14px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.14);
  background: rgba(15, 23, 42, 0.08);
  color: #1e293b;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.15s ease;
}
.feedback-submit:hover {
  background: rgba(15, 23, 42, 0.14);
}
.feedback-form .alert {
  margin-top: 6px;
}
</style>
