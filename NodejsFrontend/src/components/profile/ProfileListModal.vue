<script setup lang="ts">
import { computed, ref } from 'vue'
import { useDetailResize } from '../../composables/useDetailResize'
import { filterProfileItems } from '../../composables/useProfileLists'
import { mapMovie } from '../../utils/profileMapping'

const titles = {
  actor: '全部喜欢的演员',
  role: '全部喜欢的角色',
  movie: '全部看过且喜欢的影视',
  movieList: '全部我的片单',
}
type Category = keyof typeof titles
interface Item {
  id?: number
  customId?: number
  name?: string
  title?: string
  from?: string
  image?: string
  genre?: string
  language?: string
  type?: string
  items?: { movie?: { id: number; title: string; genre?: string; language?: string; mainType?: string }; note?: string }[]
}
const props = defineProps<{
  type: Category
  items: Item[]
  initialPlaylistId?: number | null
  publicView?: boolean
  editing?: boolean
}>()
const emit = defineEmits<{
  detail: [type: Category, item: Item]
  remove: [type: Category, items: Item[]]
  close: []
}>()

const { modalStyle: detailModalStyle, startResize } = useDetailResize()
const listSearch = ref('')
const selectedPlaylistId = ref(props.initialPlaylistId)
const selectedPlaylist = computed(() =>
  props.type === 'movieList' && props.items.find((item) => item.id === selectedPlaylistId.value),
)
const filteredListItems = computed<Item[]>(() => filterProfileItems(props.type, props.items, listSearch.value))

// 选择集合跟随条目本身，单独移除其他电影后依然指向原来的电影。
const batchRemoveSet = ref(new Set<Item>())
function toggleBatchMovie(item: Item) {
  if (batchRemoveSet.value.has(item)) batchRemoveSet.value.delete(item)
  else batchRemoveSet.value.add(item)
}
function removeItem(item: Item) {
  batchRemoveSet.value.delete(item)
  emit('remove', props.type, [item])
}
function batchRemoveMovies() {
  emit('remove', props.type, [...batchRemoveSet.value])
  batchRemoveSet.value.clear()
}
</script>

<template>
  <div class="detail-backdrop list-layer" @click.self="emit('close')">
    <div class="detail-modal list-modal" :style="detailModalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="emit('close')">
        <span aria-hidden="true">×</span>
      </button>
      <div class="list-modal-head">
        <template v-if="selectedPlaylist">
          <button class="ghost-btn tiny" type="button" @click="selectedPlaylistId = null">← 返回片单列表</button>
        </template>
        <template v-else>
          <h3>{{ titles[type] }}</h3>
          <p class="muted">共 {{ items.length }} {{ publicView ? '部' : '项' }}</p>
        </template>
      </div>
      <div v-if="!selectedPlaylist" class="list-search">
        <input
          v-model="listSearch"
          type="search"
          :placeholder="publicView ? '搜索影视名称、题材、语种...' : '搜索名字、出处或标签'"
          aria-label="搜索列表"
        />
      </div>
      <div class="list-modal-body">
        <template v-if="['actor', 'role'].includes(type)">
          <div class="avatar-grid">
            <div
              v-for="(entry, index) in filteredListItems"
              :key="entry.id ?? `custom-${entry.customId ?? index}`"
              class="pill-card"
              :title="type === 'actor' ? `演员：${entry.name}` : `角色：${entry.name} · 来自：${entry.from}`"
              role="button"
              tabindex="0"
              @click="emit('detail', type, entry)"
            >
              <div class="thumb small" :style="{ backgroundImage: `url(${entry.image})` }"></div>
              <div>
                <div>{{ entry.name }}</div>
                <p v-if="type !== 'actor'" class="muted">{{ entry.from }}</p>
              </div>
              <button v-if="editing" class="ghost-btn tiny" type="button" @click.stop="removeItem(entry)">
                移除
              </button>
            </div>
          </div>
          <p v-if="!filteredListItems.length" class="muted">没有匹配的项目</p>
        </template>
        <template v-else-if="type === 'movieList'">
          <!-- 片单列表 -->
          <ul v-if="!selectedPlaylist" class="list">
            <li
              v-for="entry in filteredListItems"
              :key="entry.id"
              class="list-item"
              role="button"
              tabindex="0"
              @click="selectedPlaylistId = entry.id"
            >
              <div class="playlist-summary">
                <strong>{{ entry.name }}</strong>
                <p class="muted">{{ entry.items?.length || 0 }} 部影视</p>
                <p class="muted">
                  {{
                    (entry.items || [])
                      .map((row) => row?.movie?.title)
                      .filter(Boolean)
                      .slice(0, 3)
                      .join('、') || '暂无影视'
                  }}
                </p>
              </div>
              <span class="status-dot success"></span>
            </li>
          </ul>

          <!-- 选中片单的影视列表 -->
          <template v-else-if="selectedPlaylist">
            <div class="list-modal-head">
              <h3>{{ selectedPlaylist.name }}</h3>
              <p class="muted">共 {{ (selectedPlaylist.items || []).length }} 部</p>
            </div>
            <ul class="list">
              <li
                v-for="(entry, idx) in selectedPlaylist.items"
                :key="idx"
                class="list-item"
                role="button"
                tabindex="0"
                @click="entry.movie && emit('detail', 'movie', mapMovie(entry.movie))"
              >
                <div class="row">
                  <div class="thumb large" :style="{ backgroundImage: `url(${mapMovie(entry.movie || {}).image})` }"></div>
                  <div>
                    <strong>{{ entry.movie?.title || '未知影视' }}</strong>
                    <p class="muted">{{ entry.movie?.genre || '' }} · {{ entry.movie?.language || '' }} · {{ entry.movie?.mainType || '' }}</p>
                    <p v-if="entry.note" class="muted">📝 {{ entry.note }}</p>
                  </div>
                </div>
                <span class="status-dot success"></span>
              </li>
            </ul>
            <p v-if="!(selectedPlaylist.items || []).length" class="muted">该片单暂无影视</p>
          </template>

          <p v-if="!filteredListItems.length && !selectedPlaylist" class="muted">没有匹配的片单</p>
        </template>
        <template v-else>
          <div v-if="editing" class="batch-actions">
            <button
              class="ghost-btn"
              type="button"
              :disabled="!batchRemoveSet.size"
              @click="batchRemoveMovies"
            >
              批量移除{{ batchRemoveSet.size ? ` (${batchRemoveSet.size})` : '' }}
            </button>
          </div>
          <ul class="list">
            <li
              v-for="(entry, index) in filteredListItems"
              :key="entry.id ?? `custom-${entry.customId ?? index}`"
              class="list-item"
              :title="`${entry.title} · ${entry.genre} · ${entry.language} · ${entry.type}`"
              role="button"
              tabindex="0"
              @click="editing ? toggleBatchMovie(entry) : emit('detail', 'movie', entry)"
            >
              <div class="row">
                <span v-if="editing" class="batch-check" :class="{ checked: batchRemoveSet.has(entry) }">
                  {{ batchRemoveSet.has(entry) ? '✓' : '' }}
                </span>
                <div class="thumb large" :style="{ backgroundImage: `url(${entry.image})` }"></div>
                <div>
                  <strong>{{ entry.title }}</strong>
                  <p class="muted">{{ entry.genre }} · {{ entry.language }} · {{ entry.type }}</p>
                </div>
              </div>
              <span v-if="publicView" class="status-dot success"></span>
              <div v-else class="inline-actions">
                <span class="status-dot success"></span>
                <button v-if="!editing" class="ghost-btn tiny" type="button" @click.stop="emit('detail', 'movie', entry)">
                  详情
                </button>
                <button v-if="editing" class="ghost-btn tiny" type="button" @click.stop="removeItem(entry)">
                  移除
                </button>
              </div>
            </li>
          </ul>
          <p v-if="!filteredListItems.length" class="muted">没有匹配的项目</p>
        </template>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
.playlist-summary { flex: 1; }

/* ── Batch remove in list modal ── */
.batch-actions {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border);
}

.batch-check {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  border-radius: 4px;
  border: 2px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: transparent;
  transition: all 0.15s;
  margin-right: 4px;
}

.batch-check.checked {
  background: #0f172a;
  border-color: #0f172a;
}
</style>
