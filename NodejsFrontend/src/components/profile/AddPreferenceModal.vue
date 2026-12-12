<script setup lang="ts">
import { computed, ref } from 'vue'
import { listAnimeCharacters, listMovies } from '../../services/authApi'
import { createThumb, mapActor, mapCharacter, mapCustomMovie, mapCustomRole, mapMovie, parseTraits } from '../../utils/profileMapping'
import { useCatalogSelection } from '../../composables/useCatalogSelection'
import { useDetailResize } from '../../composables/useDetailResize'

type Category = 'actor' | 'language' | 'role' | 'movie'
type PreferenceItem = ReturnType<typeof mapActor | typeof mapMovie | typeof mapCustomMovie
  | typeof mapCharacter | typeof mapCustomRole> | { name: string; image: string }

const props = defineProps<{
  type: Category | 'customMovie' | 'customRole'
  catalogActors: { id: number; name: string; imageUrl?: string; introduction?: string }[]
  catalogLoading: boolean
}>()
const emit = defineEmits<{
  add: [category: Category, items: PreferenceItem[]]
  close: []
}>()
const { modalStyle, startResize } = useDetailResize()
const titles = {
  actor: '添加演员',
  language: '添加语种',
  role: '添加角色',
  customRole: '添加自定义角色',
  movie: '添加影视',
  customMovie: '添加自定义影视',
}

const newActorId = ref<number | ''>('')
const newLanguageName = ref('')
const newLanguageImage = ref('')
const newCustomRole = ref({ name: '', from: '', traits: '', summary: '', image: '' })
const newCustomMovie = ref({
  title: '', genre: '', language: '', type: '', director: '', year: '', summary: '', image: '',
})

const {
  keyword: roleSearchKeyword, results: roleSearchResults, loading: roleSearchLoading,
  selected: selectedRoles, toggle: selectRole, isSelected: isRoleSelected,
} = useCatalogSelection(listAnimeCharacters, 50)
const {
  keyword: movieSearchKeyword, results: movieSearchResults, loading: movieSearchLoading,
  selected: selectedMovies, toggle: selectMovie, isSelected: isMovieSelected,
} = useCatalogSelection(listMovies, 20)
const selectedRolesLabel = computed(() => selectedRoles.value.map((r) => r.name).join('、'))
const selectedMoviesLabel = computed(() => {
  const count = selectedMovies.value.length
  if (!count) return ''
  if (count === 1) return `已选：${selectedMovies.value[0].title}`
  return `已选 ${count} 部：${selectedMovies.value.map((m) => m.title).join('、')}`
})

function addCustomRole() {
  const role = newCustomRole.value
  const name = role.name.trim()
  const source = role.from.trim()
  if (!name || !source) return
  const item = mapCustomRole({
    id: null, name, source, traits: parseTraits(role.traits),
    summary: role.summary.trim(), imageUrl: role.image.trim() || createThumb(name),
  })
  emit('add', 'role', [{ ...item, sourceType: 'custom' }])
}

function addCustomMovie() {
  const movie = newCustomMovie.value
  const title = movie.title.trim()
  if (!title) return
  const item = mapCustomMovie({
    id: null, title, genre: movie.genre.trim(), language: movie.language.trim(),
    type: movie.type.trim(), director: movie.director.trim(), year: movie.year.trim(),
    summary: movie.summary.trim(), imageUrl: movie.image.trim() || createThumb(title),
  })
  emit('add', 'movie', [{ ...item, sourceType: 'custom' }])
}

function handleAddConfirm() {
  switch (props.type) {
    case 'actor': {
      const actor = props.catalogActors.find(({ id }) => id === newActorId.value)
      if (actor) emit('add', 'actor', [mapActor(actor)])
      break
    }
    case 'language': {
      const name = newLanguageName.value.trim()
      if (name) emit('add', 'language', [{ name, image: newLanguageImage.value.trim() || createThumb(name) }])
      break
    }
    case 'movie':
      emit('add', 'movie', selectedMovies.value.map((movie) => ({ ...mapMovie(movie), sourceType: 'catalog' })))
      selectedMovies.value = []
      movieSearchKeyword.value = ''
      break
    case 'role':
      emit('add', 'role', selectedRoles.value.map((role) => ({ ...mapCharacter(role), sourceType: 'catalog' })))
      selectedRoles.value = []
      roleSearchKeyword.value = ''
      break
    case 'customMovie':
      addCustomMovie()
      break
    case 'customRole':
      addCustomRole()
      break
  }
}
</script>

<template>
  <div class="detail-backdrop add-layer" @click.self="emit('close')">
    <div class="detail-modal" :style="modalStyle">
      <button class="close-btn" type="button" aria-label="关闭" @click="emit('close')">
        <span aria-hidden="true">×</span>
      </button>
      <h3>{{ titles[type] }}</h3>
      <div class="form-grid">
        <template v-if="type === 'actor'">
          <div class="field">
            <label>演员</label>
            <select v-model.number="newActorId" :disabled="catalogLoading || !catalogActors.length">
              <option value="">选择演员</option>
              <option v-for="actor in catalogActors" :key="actor.id" :value="actor.id">{{ actor.name }}</option>
            </select>
          </div>
          <p v-if="!catalogLoading && !catalogActors.length" class="muted">暂无演员数据</p>
        </template>
        <template v-else-if="type === 'language'">
          <div class="field">
            <label>语种</label>
            <input v-model="newLanguageName" placeholder="添加语种，如 英语/国语" />
          </div>
          <div class="field">
            <label>图片链接（可选）</label>
            <input v-model="newLanguageImage" placeholder="图片链接（可选）" />
          </div>
        </template>
        <template v-else-if="type === 'role'">
          <div class="field">
            <label>搜索角色</label>
            <div class="search-wrapper">
              <input
                v-model="roleSearchKeyword"
                type="search"
                placeholder="输入关键词搜索角色..."
                autocomplete="off"
              />
              <div v-if="roleSearchLoading" class="search-hint">搜索中...</div>
              <ul v-else-if="roleSearchResults.length" class="search-results">
                <li
                  v-for="role in roleSearchResults"
                  :key="role.id"
                  :class="{ selected: isRoleSelected(role) }"
                  @click="selectRole(role)"
                >
                  <span class="search-check">{{ isRoleSelected(role) ? '✓' : '' }}</span>
                  <div class="search-result-info">
                    <span class="search-result-title">{{ role.name }}</span>
                    <span class="search-result-meta">{{ role.from || '' }}</span>
                  </div>
                </li>
              </ul>
              <p v-else-if="roleSearchKeyword && !roleSearchLoading" class="search-hint">未找到匹配的角色</p>
            </div>
          </div>
          <div v-if="selectedRoles.length" class="field">
            <span class="search-selected">已选：{{ selectedRolesLabel }}</span>
          </div>
        </template>
        <template v-else-if="type === 'customRole'">
          <div class="field">
            <label>角色名</label>
            <input v-model="newCustomRole.name" placeholder="角色名" />
          </div>
          <div class="field">
            <label>来源/作品</label>
            <input v-model="newCustomRole.from" placeholder="来源/作品" />
          </div>
          <div class="field">
            <label>性格特点</label>
            <input v-model="newCustomRole.traits" placeholder="逗号分隔的性格标签" />
          </div>
          <div class="field">
            <label>简介</label>
            <textarea v-model="newCustomRole.summary" placeholder="角色简介"></textarea>
          </div>
          <div class="field">
            <label>图片链接（可选）</label>
            <input v-model="newCustomRole.image" placeholder="图片链接（可选）" />
          </div>
        </template>
        <template v-else-if="type === 'movie'">
          <div class="field">
            <label>影视</label>
            <div class="search-wrapper">
              <input
                v-model="movieSearchKeyword"
                type="search"
                placeholder="输入关键词搜索影视..."
                autocomplete="off"
              />
              <div v-if="movieSearchLoading" class="search-hint">搜索中...</div>
              <ul v-else-if="movieSearchResults.length" class="search-results">
                <li
                  v-for="movie in movieSearchResults"
                  :key="movie.id"
                  :class="{ selected: isMovieSelected(movie) }"
                  @click="selectMovie(movie)"
                >
                  <span class="search-check">{{ isMovieSelected(movie) ? '✓' : '' }}</span>
                  <div class="search-result-info">
                    <span class="search-result-title">{{ movie.title }}</span>
                    <span class="search-result-meta">{{ [movie.genre, movie.language, movie.type, movie.year].filter(Boolean).join(' · ') }}</span>
                  </div>
                </li>
              </ul>
              <p v-else-if="movieSearchKeyword && !movieSearchLoading" class="search-hint">未找到匹配的影视</p>
            </div>
          </div>
          <div v-if="selectedMovies.length" class="field">
            <span class="search-selected">{{ selectedMoviesLabel }}</span>
          </div>
        </template>
        <template v-else-if="type === 'customMovie'">
          <div class="field">
            <label>片名</label>
            <input v-model="newCustomMovie.title" placeholder="影视名称" />
          </div>
          <div class="field">
            <label>题材</label>
            <input v-model="newCustomMovie.genre" placeholder="题材/类型" />
          </div>
          <div class="field">
            <label>语种</label>
            <input v-model="newCustomMovie.language" placeholder="语种" />
          </div>
          <div class="field">
            <label>类别</label>
            <input v-model="newCustomMovie.type" placeholder="电影/电视剧/动漫等" />
          </div>
          <div class="field">
            <label>导演</label>
            <input v-model="newCustomMovie.director" placeholder="导演" />
          </div>
          <div class="field">
            <label>年份</label>
            <input v-model="newCustomMovie.year" placeholder="年份" />
          </div>
          <div class="field full-width">
            <label>简介</label>
            <textarea v-model="newCustomMovie.summary" placeholder="剧情简介"></textarea>
          </div>
          <div class="field full-width">
            <label>图片链接（可选）</label>
            <input v-model="newCustomMovie.image" placeholder="图片链接（可选）" />
          </div>
        </template>
      </div>
      <div class="form-actions">
        <button class="primary-btn" type="button" @click="handleAddConfirm">添加</button>
        <button class="ghost-btn" type="button" @click="emit('close')">取消</button>
      </div>
      <div class="resize-handle" @mousedown="startResize"></div>
    </div>
  </div>
</template>

<style scoped>
h3 { margin-top: 0; }
.full-width { grid-column: 1 / -1; }

/* ── Search input & results dropdown ── */
.search-wrapper {
  position: relative;
}

.search-results {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  z-index: 100;
  max-height: 240px;
  overflow-y: auto;
  margin: 4px 0 0;
  padding: 0;
  list-style: none;
  background: var(--panel-2, #fff);
  border: 1px solid var(--border);
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12);
}

.search-results li {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 14px;
  cursor: pointer;
  transition: background 0.15s;
}

.search-results li:first-child {
  border-radius: 11px 11px 0 0;
}

.search-results li:last-child {
  border-radius: 0 0 11px 11px;
}

.search-results li:hover,
.search-results li.selected {
  background: rgba(15, 23, 42, 0.06);
}

.search-check {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-top: 1px;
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
}

.search-results li.selected .search-check {
  background: #0f172a;
  border-color: #0f172a;
}

.search-result-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.search-result-title {
  font-weight: 600;
  color: var(--text);
  font-size: 14px;
}

.search-result-meta {
  font-size: 12px;
  color: var(--muted);
}

.search-hint {
  margin-top: 6px;
  font-size: 13px;
  color: var(--muted);
}

.search-selected {
  display: block;
  padding: 8px 14px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.05);
  border: 1px solid rgba(15, 23, 42, 0.10);
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
  word-break: break-all;
}
</style>
