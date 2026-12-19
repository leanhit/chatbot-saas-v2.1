<template>
  <div>
    <!-- Toolbar -->
    <div class="flex flex-wrap items-center gap-3 mb-4">
      <div class="relative flex-1 min-w-[200px]">
        <Icon icon="mdi:magnify" class="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
        <input v-model="query" @input="onSearch" type="text" placeholder="Tìm theo tên, shortcut, nội dung..."
          class="w-full pl-9 pr-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white text-sm" />
      </div>
      <select v-model="filterCategory" @change="load"
        class="px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white text-sm">
        <option value="">Tất cả category</option>
        <option v-for="c in categories" :key="c" :value="c">{{ c }}</option>
      </select>
      <button @click="openCreate"
        class="inline-flex items-center px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 text-sm">
        <Icon icon="mdi:plus" class="mr-1" /> Thêm Quick Reply
      </button>
    </div>

    <!-- Loading -->
    <div v-if="loading" class="text-center py-10 text-gray-400">
      <Icon icon="mdi:loading" class="animate-spin inline mr-2" /> Đang tải...
    </div>

    <!-- Empty -->
    <div v-else-if="items.length === 0" class="text-center py-10">
      <Icon icon="mdi:lightning-bolt-outline" class="h-12 w-12 text-gray-300 mx-auto mb-3" />
      <p class="text-gray-500 dark:text-gray-400">Chưa có quick reply nào</p>
    </div>

    <!-- List -->
    <div v-else class="space-y-2">
      <div v-for="item in items" :key="item.templateId"
        class="bg-white dark:bg-gray-800 rounded-lg border border-gray-200 dark:border-gray-700 p-4 flex items-start justify-between gap-4">
        <div class="min-w-0 flex-1">
          <div class="flex items-center gap-2 flex-wrap">
            <span class="font-medium text-gray-900 dark:text-white">{{ item.name }}</span>
            <span v-if="item.shortcut" class="text-[10px] px-1.5 py-0.5 bg-blue-100 text-blue-700 dark:bg-blue-900/40 dark:text-blue-300 rounded font-mono">{{ item.shortcut }}</span>
            <span v-if="item.category" class="text-[10px] px-1.5 py-0.5 bg-gray-100 text-gray-600 dark:bg-gray-700 dark:text-gray-300 rounded">{{ item.category }}</span>
            <span class="text-[10px] px-1.5 py-0.5 bg-purple-100 text-purple-700 dark:bg-purple-900/40 dark:text-purple-300 rounded">{{ item.scope || 'BOT' }}</span>
            <span :class="['text-[10px] px-1.5 py-0.5 rounded', item.isActive ? 'bg-green-100 text-green-700 dark:bg-green-900/40 dark:text-green-300' : 'bg-gray-100 text-gray-500 dark:bg-gray-700 dark:text-gray-400']">
              {{ item.isActive ? 'Active' : 'Inactive' }}
            </span>
          </div>
          <p class="text-sm text-gray-600 dark:text-gray-400 mt-1 truncate">{{ item.templateText }}</p>
          <p class="text-xs text-gray-400 mt-1">{{ item.language }} · priority {{ item.priority }} · used {{ item.usageCount || 0 }}</p>
        </div>
        <div class="flex items-center gap-2 shrink-0">
          <button @click="toggleActive(item)" :disabled="toggling === item.templateId"
            :class="['text-xs font-medium', item.isActive ? 'text-red-600 hover:text-red-700' : 'text-green-600 hover:text-green-700']">
            {{ item.isActive ? 'Tắt' : 'Bật' }}
          </button>
          <button @click="openEdit(item)" class="text-xs text-blue-600 hover:text-blue-700 font-medium">Sửa</button>
          <button @click="askDelete(item)" class="text-xs text-red-600 hover:text-red-700 font-medium">Xóa</button>
        </div>
      </div>
    </div>

    <!-- Modal -->
    <QuickReplyModal
      v-if="showModal"
      :bot="bot"
      :template="editing"
      @close="showModal = false"
      @saved="onSaved"
    />

    <!-- Delete confirm -->
    <div v-if="deleting" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow-xl p-6 max-w-md w-full mx-4">
        <h3 class="text-lg font-semibold text-gray-900 dark:text-white mb-2">Xóa Quick Reply?</h3>
        <p class="text-gray-600 dark:text-gray-400 mb-6">"{{ deleting.name }}" sẽ bị vô hiệu hóa.</p>
        <div class="flex justify-end gap-3">
          <button @click="deleting = null" class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md text-gray-700 dark:text-gray-200">Hủy</button>
          <button @click="confirmDelete" :disabled="deleteBusy" class="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 disabled:opacity-50">
            {{ deleteBusy ? 'Đang xóa...' : 'Xóa' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { ref, computed, onMounted, watch } from 'vue'
import { Icon } from '@iconify/vue'
import quickReplyApi from '@/api/quickReplyApi'
import { useToast } from '@/composables/useToast'
import QuickReplyModal from './QuickReplyModal.vue'

export default {
  name: 'QuickRepliesPanel',
  components: { Icon, QuickReplyModal },
  props: {
    bot: { type: Object, required: true }
  },
  setup(props) {
    const toast = useToast()
    const items = ref([])
    const allItems = ref([])
    const loading = ref(false)
    const query = ref('')
    const filterCategory = ref('')
    const showModal = ref(false)
    const editing = ref(null)
    const deleting = ref(null)
    const deleteBusy = ref(false)
    const toggling = ref(null)
    let debounce = null

    const botId = computed(() => props.bot.id || props.bot.botId)
    const categories = computed(() =>
      [...new Set(allItems.value.map(i => i.category).filter(Boolean))].sort()
    )

    const applyFilters = () => {
      let list = allItems.value
      if (query.value) {
        const q = query.value.toLowerCase()
        list = list.filter(i =>
          (i.name || '').toLowerCase().includes(q) ||
          (i.shortcut || '').toLowerCase().includes(q) ||
          (i.templateText || '').toLowerCase().includes(q))
      }
      if (filterCategory.value) {
        list = list.filter(i => i.category === filterCategory.value)
      }
      items.value = list
    }

    const load = async () => {
      if (!botId.value) return
      loading.value = true
      try {
        const res = await quickReplyApi.list(botId.value)
        allItems.value = Array.isArray(res) ? res : []
        applyFilters()
      } catch (e) {
        console.error('Load quick replies failed:', e)
        toast.error('Không tải được danh sách quick reply')
      } finally {
        loading.value = false
      }
    }

    const onSearch = () => {
      clearTimeout(debounce)
      debounce = setTimeout(applyFilters, 250)
    }

    const openCreate = () => { editing.value = null; showModal.value = true }
    const openEdit = (item) => { editing.value = item; showModal.value = true }
    const onSaved = () => { showModal.value = false; editing.value = null; load() }

    const toggleActive = async (item) => {
      toggling.value = item.templateId
      try {
        await quickReplyApi.update(botId.value, item.templateId, { isActive: !item.isActive })
        item.isActive = !item.isActive
        toast.success(item.isActive ? 'Đã bật' : 'Đã tắt')
      } catch (e) {
        toast.error('Cập nhật thất bại')
      } finally {
        toggling.value = null
      }
    }

    const askDelete = (item) => { deleting.value = item }
    const confirmDelete = async () => {
      if (!deleting.value) return
      deleteBusy.value = true
      try {
        await quickReplyApi.remove(botId.value, deleting.value.templateId)
        toast.success('Đã xóa quick reply')
        deleting.value = null
        load()
      } catch (e) {
        toast.error('Xóa thất bại')
      } finally {
        deleteBusy.value = false
      }
    }

    watch(() => props.bot, load)
    onMounted(load)

    return {
      items, loading, query, filterCategory, categories,
      showModal, editing, deleting, deleteBusy, toggling,
      load, onSearch, openCreate, openEdit, onSaved,
      toggleActive, askDelete, confirmDelete
    }
  }
}
</script>
