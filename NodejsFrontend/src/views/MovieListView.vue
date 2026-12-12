<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import MovieDetailModal from '../components/MovieDetailModal.vue'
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
const selectedMovieId = ref(null)

const movieLists = ref([])
const listLoading = ref(false)
const listError = ref('')
const listSuccess = ref('')
const newListName = ref('')
const selectedListId = ref(null)

const catalogMovies = ref([])
const catalogLoading = ref(false)
const catalogError = ref('')
const newMovieId = ref(null)
const newNote = ref('')

const editItemId = ref(null)
const editNote = ref('')

const movieOptions = computed(() => catalogMovies.value.map((movie) => mapMovie(movie)))

const loadCatalog = async () => {
  catalogError.value = ''
  catalogLoading.value = true
  try {
    const response = await listMovies(1, 100)
    catalogMovies.value = response?.items || []
  } catch (error) {
    catalogError.value = error.message || '加载影视清单失败'
  } finally {
    catalogLoading.value = false
  }
}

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
  newMovieId.value = null
  newNote.value = ''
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
  if (!auth.state.token || !selectedListId.value || !newMovieId.value) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await addMovieListItem(
      auth.state.token,
      { listId: selectedListId.value, movieId: newMovieId.value, note: newNote.value.trim() },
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
  loadCatalog()
  loadList()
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
          <select v-model.number="newMovieId" :disabled="catalogLoading || !movieOptions.length">
            <option value="">选择影视</option>
            <option v-for="movie in movieOptions" :key="movie.id" :value="movie.id">{{ movie.title }}</option>
          </select>
          <p v-if="catalogError" class="alert error">{{ catalogError }}</p>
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
          :disabled="listLoading || !selectedListId || !newMovieId"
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
            <h4>
              <RouterLink :to="`/playlist/${list.id}`" class="playlist-link">{{ list.name }}</RouterLink>
            </h4>
            <div class="section-actions">
              <span class="pill-blue">{{ list.items.length }} 项</span>
              <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="removeList(list.id)">
                删除片单
              </button>
            </div>
          </div>
          <ul class="list">
            <li v-for="item in list.items" :key="item.id" class="list-item">
              <div class="row" style="flex:1; min-width:0; cursor:pointer;" role="button" tabindex="0" @click="selectedMovieId = item.movie.id">
                <div class="thumb large" :style="{ backgroundImage: `url(${item.movie.image})` }"></div>
                <div>
                  <strong>{{ item.movie.title }}</strong>
                  <p class="muted">{{ item.movie.genre }} · {{ item.movie.language }} · {{ item.movie.type }}</p>
                  <p v-if="item.note" class="muted">备注：{{ item.note }}</p>
                </div>
              </div>
              <div v-if="editItemId === item.id" class="inline-form" style="flex:1; min-width:0;">
                <input v-model="editNote" placeholder="更新备注" />
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="saveEdit(item)">保存</button>
                <button class="ghost-btn tiny" type="button" :disabled="listLoading" @click="cancelEdit">取消</button>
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

  <MovieDetailModal
    v-if="selectedMovieId"
    :key="selectedMovieId"
    :movie-id="selectedMovieId"
    @playlist-added="loadList"
    @close="selectedMovieId = null"
  />
</template>

<style scoped>
.playlist-link {
  color: #0f172a;
  text-decoration: none;
}
.playlist-link:hover {
  color: #2563eb;
  text-decoration: underline;
}
</style>
