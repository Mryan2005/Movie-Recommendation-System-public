<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useAuthStore } from '../stores/authStore'
import {
  addMovieListItem,
  createMovieList,
  deleteMovieList,
  deleteMovieListItem,
  listMovieListItems,
  listMovies,
  updateMovieListItem,
} from '../services/authApi'
import { mapMovie } from '../utils/profileMapping'

const auth = useAuthStore()

const movieLists = ref([])
const listLoading = ref(false)
const listError = ref('')
const listSuccess = ref('')
const newListName = ref('')
const selectedListId = ref(null)
const newNote = ref('')

const movieSearchKeyword = ref('')
const movieSearchResults = ref([])
const movieSearchLoading = ref(false)
const selectedMovie = ref(null)
let movieSearchTimer = null

const editItemId = ref(null)
const editNote = ref('')

const loadList = async () => {
  if (!auth.state.token) return
  listError.value = ''
  listLoading.value = true
  try {
    const response = await listMovieListItems(auth.state.token, auth.state.tokenType)
    movieLists.value = (response || []).map((list) => ({
      id: list.id,
      name: list.name || '',
      items: (list.items || [])
        .filter((item) => item?.movie)
        .map((item) => ({
          id: item.id,
          listId: item.listId,
          note: item.note || '',
          movie: mapMovie(item.movie),
        })),
    }))
    if (!selectedListId.value || !movieLists.value.some((list) => list.id === selectedListId.value)) {
      selectedListId.value = movieLists.value[0]?.id || null
    }
  } catch (error) {
    listError.value = error.message || '加载片单失败'
  } finally {
    listLoading.value = false
  }
}

const resetForm = () => {
  selectedMovie.value = null
  movieSearchKeyword.value = ''
  movieSearchResults.value = []
  newNote.value = ''
}

const onMovieSearchInput = () => {
  clearTimeout(movieSearchTimer)
  const keyword = movieSearchKeyword.value.trim()
  if (!keyword) {
    movieSearchResults.value = []
    return
  }
  movieSearchLoading.value = true
  movieSearchTimer = setTimeout(async () => {
    try {
      const resp = await listMovies(1, 20, movieSearchKeyword.value.trim())
      movieSearchResults.value = resp?.items || []
    } catch {
      movieSearchResults.value = []
    } finally {
      movieSearchLoading.value = false
    }
  }, 300)
}

const selectMovie = (movie) => {
  selectedMovie.value = movie
  movieSearchKeyword.value = movie.title
  movieSearchResults.value = []
}

const createList = async () => {
  if (!auth.state.token || !newListName.value.trim()) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    const created = await createMovieList(
      auth.state.token,
      { name: newListName.value.trim() },
      auth.state.tokenType
    )
    newListName.value = ''
    listSuccess.value = '片单已创建'
    await loadList()
    if (created?.id) {
      selectedListId.value = created.id
    }
  } catch (error) {
    listError.value = error.message || '创建片单失败'
  } finally {
    listLoading.value = false
  }
}

const addItem = async () => {
  if (!auth.state.token || !selectedListId.value || !selectedMovie.value) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await addMovieListItem(
      auth.state.token,
      { listId: selectedListId.value, movieId: selectedMovie.value.id, note: newNote.value.trim() },
      auth.state.tokenType
    )
    listSuccess.value = '已加入片单'
    resetForm()
    await loadList()
  } catch (error) {
    listError.value = error.message || '加入片单失败'
  } finally {
    listLoading.value = false
  }
}

const startEdit = (item) => {
  editItemId.value = item.id
  editNote.value = item.note || ''
}

const cancelEdit = () => {
  editItemId.value = null
  editNote.value = ''
}

const saveEdit = async (item) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await updateMovieListItem(
      auth.state.token,
      item.id,
      { note: editNote.value.trim() },
      auth.state.tokenType
    )
    listSuccess.value = '片单已更新'
    cancelEdit()
    await loadList()
  } catch (error) {
    listError.value = error.message || '更新片单失败'
  } finally {
    listLoading.value = false
  }
}

const removeItem = async (itemId) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await deleteMovieListItem(auth.state.token, itemId, auth.state.tokenType)
    listSuccess.value = '已移除片单'
    await loadList()
  } catch (error) {
    listError.value = error.message || '移除片单失败'
  } finally {
    listLoading.value = false
  }
}

const removeList = async (listId) => {
  if (!auth.state.token) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await deleteMovieList(auth.state.token, listId, auth.state.tokenType)
    listSuccess.value = '片单已删除'
    await loadList()
  } catch (error) {
    listError.value = error.message || '删除片单失败'
  } finally {
    listLoading.value = false
  }
}

onMounted(() => {
  loadList()
})

onBeforeUnmount(() => {
  clearTimeout(movieSearchTimer)
})
</script>

<template>
  <div class="page-stack">
    <div class="panel">
      <header>
        <div>创建片单</div>
        <span class="pill">支持多个片单</span>
      </header>
      <p class="muted">一个用户可创建多个片单，每个片单内电影不可重复。</p>
      <div class="form-grid" style="margin-top: 16px">
        <div class="field">
          <label>片单名称</label>
          <input v-model.trim="newListName" placeholder="例如：周末观影、科幻合集" />
        </div>
      </div>
      <div class="form-actions">
        <button class="primary-btn" type="button" :disabled="listLoading || !newListName" @click="createList">
          {{ listLoading ? '处理中...' : '创建片单' }}
        </button>
      </div>
      <p v-if="listError" class="alert error">{{ listError }}</p>
      <p v-if="listSuccess" class="alert success">{{ listSuccess }}</p>
    </div>

    <div class="panel">
      <header>
        <div>添加电影到片单</div>
        <span class="pill">可编辑</span>
      </header>
      <div class="form-grid" style="margin-top: 16px">
        <div class="field">
          <label>选择片单</label>
          <select v-model.number="selectedListId" :disabled="listLoading || !movieLists.length">
            <option value="">选择片单</option>
            <option v-for="list in movieLists" :key="list.id" :value="list.id">{{ list.name }}</option>
          </select>
        </div>
        <div class="field">
          <label>选择影视</label>
          <div class="search-wrapper">
            <input
              v-model="movieSearchKeyword"
              type="search"
              placeholder="输入关键词搜索影视..."
              autocomplete="off"
              @input="onMovieSearchInput"
              @focus="selectedMovie = null; movieSearchKeyword = ''"
            />
            <div v-if="movieSearchLoading" class="search-hint">搜索中...</div>
            <ul v-else-if="movieSearchResults.length" class="search-results">
              <li
                v-for="movie in movieSearchResults"
                :key="movie.id"
                @click="selectMovie(movie)"
              >
                <div class="search-result-info">
                  <span class="search-result-title">{{ movie.title }}</span>
                  <span class="search-result-meta">{{ [movie.genre, movie.language, movie.type, movie.year].filter(Boolean).join(' · ') }}</span>
                </div>
              </li>
            </ul>
            <p v-else-if="movieSearchKeyword && !movieSearchLoading" class="search-hint">未找到匹配的影视</p>
          </div>
          <p v-if="selectedMovie" class="search-selected">已选：{{ selectedMovie.title }}</p>
        </div>
        <div class="field">
          <label>备注</label>
          <input v-model="newNote" placeholder="想看的原因、标签或备注" />
        </div>
      </div>
      <div class="form-actions">
        <button
          class="primary-btn"
          type="button"
          :disabled="listLoading || !selectedListId || !selectedMovie"
          @click="addItem"
        >
          {{ listLoading ? '处理中...' : '加入片单' }}
        </button>
        <button class="ghost-btn" type="button" :disabled="listLoading" @click="resetForm">清空</button>
      </div>
    </div>

    <div class="panel">
      <header>
        <div>片单列表</div>
        <span class="pill-blue">{{ movieLists.length }} 个片单</span>
      </header>
      <p v-if="listLoading" class="muted">片单加载中...</p>
      <div class="page-stack">
        <div v-for="list in movieLists" :key="list.id" class="mini-card">
          <div class="section-head">
            <h4>{{ list.name }}</h4>
            <div class="section-actions">
              <span class="pill-blue">{{ list.items.length }} 项</span>
              <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="removeList(list.id)">
                删除片单
              </button>
            </div>
          </div>
          <ul class="list">
            <li v-for="item in list.items" :key="item.id" class="list-item">
              <div class="row">
                <img class="thumb large" :src="item.movie.image" referrerpolicy="never" />
                <div>
                  <strong>{{ item.movie.title }}</strong>
                  <p class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</p>
                  <p v-if="item.note" class="muted">备注：{{ item.note }}</p>
                  <div v-if="editItemId === item.id" class="inline-form">
                    <input v-model="editNote" placeholder="更新备注" />
                    <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="saveEdit(item)">保存</button>
                    <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="cancelEdit">取消</button>
                  </div>
                </div>
              </div>
              <div class="inline-actions">
                <button v-if="editItemId !== item.id" class="ghost-btn tiny" type="button" @click="startEdit(item)">编辑</button>
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="removeItem(item.id)">移除</button>
              </div>
            </li>
          </ul>
          <p v-if="!list.items.length" class="muted">该片单暂无影视</p>
        </div>
      </div>
      <p v-if="!movieLists.length && !listLoading" class="muted">还没有创建任何片单</p>
    </div>
  </div>
</template>
