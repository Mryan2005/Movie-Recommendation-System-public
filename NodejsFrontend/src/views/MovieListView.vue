<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAuthStore } from '../stores/authStore'
import {
  addMovieListItem,
  deleteMovieListItem,
  listMovieListItems,
  listMovies,
  updateMovieListItem,
} from '../services/authApi'
import { mapMovie } from '../utils/profileMapping'

const auth = useAuthStore()

const listItems = ref([])
const listLoading = ref(false)
const listError = ref('')
const listSuccess = ref('')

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
    listItems.value = (response || [])
      .filter((item) => item?.movie)
      .map((item) => ({
        id: item.id,
        note: item.note || '',
        movie: mapMovie(item.movie),
      }))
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

const addItem = async () => {
  if (!auth.state.token || !newMovieId.value) return
  listError.value = ''
  listSuccess.value = ''
  listLoading.value = true
  try {
    await addMovieListItem(
      auth.state.token,
      { movieId: newMovieId.value, note: newNote.value.trim() },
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

onMounted(() => {
  loadCatalog()
  loadList()
})
</script>

<template>
  <div class="page-stack">
    <div class="panel">
      <header>
        <div>我的片单</div>
        <span class="pill">可编辑</span>
      </header>
      <p class="muted">管理你想收藏的影视清单，支持备注与编辑。</p>
      <div class="form-grid" style="margin-top: 16px">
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
        <button class="primary-btn" type="button" :disabled="listLoading || !newMovieId" @click="addItem">
          {{ listLoading ? '处理中...' : '加入片单' }}
        </button>
        <button class="ghost-btn" type="button" :disabled="listLoading" @click="resetForm">清空</button>
      </div>
      <p v-if="listError" class="alert error">{{ listError }}</p>
      <p v-if="listSuccess" class="alert success">{{ listSuccess }}</p>
    </div>

    <div class="panel">
      <header>
        <div>片单列表</div>
        <span class="pill-blue">{{ listItems.length }} 项</span>
      </header>
      <p v-if="listLoading" class="muted">片单加载中...</p>
      <ul class="list">
        <li v-for="item in listItems" :key="item.id" class="list-item">
          <div class="row">
            <div class="thumb large" :style="{ backgroundImage: `url(${item.movie.image})` }"></div>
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
      <p v-if="!listItems.length && !listLoading" class="muted">还没有添加任何影视</p>
    </div>
  </div>
</template>
