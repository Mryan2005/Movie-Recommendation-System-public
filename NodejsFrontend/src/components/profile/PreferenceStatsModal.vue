<script setup lang="ts">
import { computed, reactive } from 'vue'

interface StatItem {
  genre?: string
  language?: string
  type?: string
  traits?: string[]
  from?: string
}

const props = defineProps<{
  type: 'movie' | 'role'
  items: StatItem[]
}>()
const emit = defineEmits<{ close: [] }>()
const collapsed = reactive(new Set<string>())
const splitLabels = (text?: string) => (text || '').split('/').map((s) => s.trim())

function section(key: string, label: string, labels: (string | undefined)[], empty = '暂无数据') {
  const counts = new Map<string, number>()
  for (const value of labels) {
    if (value) counts.set(value, (counts.get(value) || 0) + 1)
  }
  const items = Array.from(counts, ([label, count]) => ({ label, count }))
  items.sort((a, b) => b.count - a.count)
  return { key, label, items, empty, max: items[0]?.count || 1 }
}

const sections = computed(() => {
  if (props.type === 'movie') {
    return [
      section('genres', '题材', props.items.flatMap((movie) => splitLabels(movie.genre))),
      section('languages', '语种', props.items.flatMap((movie) => splitLabels(movie.language))),
      section('types', '类型', props.items.map((movie) => movie.type)),
    ]
  }
  return [
    section('traits', '角色特征', props.items.flatMap((role) => role.traits || []), '暂无特征统计'),
    section('sources', '出处', props.items.map((role) => role.from), '暂无出处统计'),
  ]
})

function toggle(key: string) {
  if (collapsed.has(key)) collapsed.delete(key)
  else collapsed.add(key)
}
</script>

<template>
  <div class="detail-backdrop stats-layer" @click.self="emit('close')">
    <div class="detail-modal stats-modal">
      <button class="close-btn" type="button" aria-label="关闭" @click="emit('close')">
        <span aria-hidden="true">×</span>
      </button>
      <h3>{{ type === 'movie' ? '影视数据统计' : '角色数据统计' }}</h3>
      <div class="stats-grid">
        <div v-for="section in sections" :key="section.key" class="field collapsible-field">
          <button class="collapse-head" type="button" @click="toggle(section.key)">
            <span>{{ section.label }}</span>
            <span class="caret" :class="{ open: !collapsed.has(section.key) }">⌄</span>
          </button>
          <div v-show="!collapsed.has(section.key)" class="bar-chart">
            <div v-for="item in section.items" :key="item.label" class="bar">
              <span class="bar-label">{{ item.label }} · {{ item.count }}</span>
              <div class="bar-track">
                <div class="bar-fill" :style="{ width: Math.max(8, item.count / section.max * 100) + '%' }"></div>
              </div>
            </div>
            <p v-if="!section.items.length" class="muted">{{ section.empty }}</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
h3 { margin-top: 0; }

.collapsible-field {
  margin-top: 8px;
  margin-bottom: 8px;
}

.bar-chart {
  padding: 8px;
}
</style>
