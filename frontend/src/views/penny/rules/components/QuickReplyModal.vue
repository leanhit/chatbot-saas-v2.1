<template>
  <div class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
    <div class="bg-white dark:bg-gray-800 rounded-lg shadow-xl w-full max-w-2xl max-h-[90vh] overflow-y-auto">
      <div class="p-6 border-b dark:border-gray-700">
        <h3 class="text-lg font-semibold text-gray-900 dark:text-white">
          {{ isEdit ? 'Chỉnh sửa Quick Reply' : 'Tạo Quick Reply mới' }}
        </h3>
      </div>

      <form @submit.prevent="submit" class="p-6 space-y-4">
        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Tên *</label>
            <input v-model="form.name" required maxlength="255"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white" />
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Shortcut (gõ tắt)</label>
            <input v-model="form.shortcut" maxlength="50" placeholder="/gia"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white" />
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Category</label>
            <input v-model="form.category" maxlength="100" placeholder="chào-hỏi, báo-giá..."
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white" />
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Scope</label>
            <select v-model="form.scope"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white">
              <option value="BOT">BOT</option>
              <option value="TENANT">TENANT</option>
            </select>
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Ngôn ngữ</label>
            <select v-model="form.language"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white">
              <option value="vi">Tiếng Việt</option>
              <option value="en">English</option>
            </select>
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Priority</label>
            <input v-model.number="form.priority" type="number" min="0"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white" />
          </div>
          <div class="md:col-span-2">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Intent</label>
            <input v-model="form.intent" maxlength="255" placeholder="vd: greeting, pricing"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white" />
          </div>
        </div>

        <div>
          <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">Nội dung mẫu *</label>
          <textarea v-model="form.templateText" required rows="5"
            placeholder="Xin chào {{customerName}}! ..."
            class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"></textarea>
          <p class="text-xs text-gray-500 mt-1">Biến dùng dạng {'{{tên_biến}}'}.</p>
        </div>

        <div v-if="isEdit">
          <label class="flex items-center gap-2 text-sm text-gray-700 dark:text-gray-300">
            <input v-model="form.isActive" type="checkbox" class="rounded" />
            Đang hoạt động
          </label>
        </div>

        <div v-if="error" class="text-sm text-red-600 dark:text-red-400">{{ error }}</div>

        <div class="flex justify-end gap-3 pt-2">
          <button type="button" @click="$emit('close')"
            class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md text-gray-700 dark:text-gray-200 hover:bg-gray-50 dark:hover:bg-gray-700">
            Hủy
          </button>
          <button type="submit" :disabled="saving"
            class="px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 disabled:opacity-50">
            {{ saving ? 'Đang lưu...' : (isEdit ? 'Cập nhật' : 'Tạo mới') }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<script>
import { ref, computed, reactive } from 'vue'
import quickReplyApi from '@/api/quickReplyApi'
import { useToast } from '@/composables/useToast'

export default {
  name: 'QuickReplyModal',
  props: {
    bot: { type: Object, required: true },
    template: { type: Object, default: null }
  },
  emits: ['close', 'saved'],
  setup(props, { emit }) {
    const toast = useToast()
    const saving = ref(false)
    const error = ref('')
    const isEdit = computed(() => !!props.template)

    const emptyForm = () => ({
      name: '', shortcut: '', category: '', scope: 'BOT',
      language: 'vi', intent: '', priority: 0,
      templateText: '', isActive: true
    })
    const form = reactive(props.template ? { ...emptyForm(), ...props.template } : emptyForm())

    const submit = async () => {
      error.value = ''
      saving.value = true
      const botId = props.bot.id || props.bot.botId
      const payload = {
        name: form.name,
        description: form.description || null,
        intent: form.intent || 'general',
        templateText: form.templateText,
        templateType: 'TEXT',
        language: form.language,
        priority: form.priority ?? 0,
        shortcut: form.shortcut || null,
        category: form.category || null,
        scope: form.scope || 'BOT'
      }
      try {
        if (isEdit.value) {
          payload.isActive = form.isActive
          await quickReplyApi.update(botId, props.template.templateId, payload)
          toast.success('Đã cập nhật quick reply')
        } else {
          await quickReplyApi.create(botId, payload)
          toast.success('Đã tạo quick reply')
        }
        emit('saved')
      } catch (e) {
        error.value = e?.response?.data?.message || e?.message || 'Lưu thất bại'
      } finally {
        saving.value = false
      }
    }

    return { form, isEdit, saving, error, submit }
  }
}
</script>
