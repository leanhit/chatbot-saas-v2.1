<template>
  <div class="p-6">
    <div class="flex justify-between items-center mb-6">
      <h1 class="text-2xl font-bold text-gray-900 dark:text-white">{{ t('customer.title') }}</h1>
      <div class="flex items-center gap-2">
        <button
          @click="viewMode = viewMode === 'list' ? 'pipeline' : 'list'"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-700 dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-700"
        >
          <Icon :icon="viewMode === 'list' ? 'mdi:view-kanban' : 'mdi:view-list'" class="inline-block mr-2" />
          {{ viewMode === 'list' ? t('customer.pipeline.openBoard') : t('customer.pipeline.backToList') }}
        </button>
        <button
          v-if="canManagePipeline"
          @click="exportCsv"
          :disabled="exporting"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-700 dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-700 disabled:opacity-50"
        >
          <Icon icon="mdi:file-delimited" class="inline-block mr-2" />
          {{ exporting ? '...' : 'Export CSV' }}
        </button>
        <button
          v-if="canManagePipeline"
          @click="openImportModal"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-700 dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-700"
        >
          <Icon icon="mdi:upload" class="inline-block mr-2" />
          Import
        </button>
        <button
          @click="openCreateModal"
          class="px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors"
        >
          <Icon icon="mdi:plus" class="inline-block mr-2" />
          {{ t('customer.addCustomer') }}
        </button>
      </div>
    </div>

    <!-- Filters -->
    <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-4 mb-6">
      <div class="flex flex-wrap gap-4">
        <div class="flex-1 min-w-[200px]">
          <input
            v-model="searchQuery"
            type="text"
            :placeholder="t('customer.searchPlaceholder')"
            class="w-full px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
          />
        </div>
        <select
          v-model="filterStatus"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
        >
          <option value="">{{ t('common.all') }}</option>
          <option value="ACTIVE">{{ t('customer.statusOptions.active') }}</option>
          <option value="INACTIVE">{{ t('customer.statusOptions.inactive') }}</option>
          <option value="BLOCKED">{{ t('customer.statusOptions.blocked') }}</option>
          <option value="CHURNED">{{ t('customer.statusOptions.churned') }}</option>
        </select>
        <select
          v-model="filterTier"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
        >
          <option value="">{{ t('common.all') }}</option>
          <option value="FREE">{{ t('customer.tierOptions.free') }}</option>
          <option value="BASIC">{{ t('customer.tierOptions.basic') }}</option>
          <option value="PREMIUM">{{ t('customer.tierOptions.premium') }}</option>
          <option value="ENTERPRISE">{{ t('customer.tierOptions.enterprise') }}</option>
        </select>
        <select
          v-model="filterTag"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
        >
          <option :value="null">{{ t('customer.allTags') }}</option>
          <option v-for="tag in allTags" :key="tag.id" :value="tag.id">{{ tag.name }}</option>
        </select>
      </div>
    </div>

    <!-- Customer List -->
    <div v-if="loading" class="text-center py-8">
      <Icon icon="mdi:loading" class="animate-spin text-4xl text-blue-600" />
      <p class="mt-2 text-gray-600 dark:text-gray-400">{{ t('common.loading') }}</p>
    </div>

    <div v-else-if="error" class="bg-red-100 dark:bg-red-900 text-red-800 dark:text-red-200 p-4 rounded-lg">
      {{ error }}
    </div>

    <section v-else-if="viewMode === 'pipeline'" class="space-y-3">
      <p v-if="pipelineError" class="bg-red-100 dark:bg-red-900 text-red-800 dark:text-red-200 p-3 rounded-lg">
        {{ pipelineError }}
      </p>
      <p v-if="canManagePipeline" class="text-sm text-gray-500 dark:text-gray-400">
        {{ t('customer.pipeline.dragHint') }}
      </p>
      <div class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6 gap-4">
        <section
          v-for="stage in pipelineStages"
          :key="stage"
          class="min-h-64 bg-gray-100 dark:bg-gray-900/50 rounded-lg p-3"
          @dragover.prevent
          @drop.prevent="dropCustomerOnStage(stage)"
        >
          <header class="flex items-center justify-between mb-3">
            <h2 class="font-semibold text-sm text-gray-800 dark:text-gray-200">
              {{ t(`customer.pipeline.stages.${stage.toLowerCase()}`) }}
            </h2>
            <span class="text-xs px-2 py-1 bg-white dark:bg-gray-700 rounded-full">
              {{ customersForStage(stage).length }}
            </span>
          </header>
          <div class="space-y-2">
            <article
              v-for="customer in customersForStage(stage)"
              :key="customer.id"
              :draggable="canManagePipeline && movingCustomerId !== customer.id"
              @dragstart="startCustomerDrag(customer.id)"
              @dragend="clearCustomerDrag"
              class="bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 rounded-lg p-3 shadow-sm"
              :class="canManagePipeline ? 'cursor-grab active:cursor-grabbing' : ''"
            >
              <button
                type="button"
                @click="viewCustomer(customer)"
                class="text-left text-sm font-medium text-gray-900 dark:text-white hover:text-blue-600 dark:hover:text-blue-400"
              >
                {{ customer.name }}
              </button>
              <p class="text-xs text-gray-500 dark:text-gray-400 truncate mt-1">{{ customer.email || customer.externalId }}</p>
              <p class="text-xs text-gray-500 dark:text-gray-400 mt-2">
                {{ customer.totalConversations || 0 }} {{ t('customer.conversations').toLowerCase() }}
              </p>
              <select
                v-if="canManagePipeline"
                :value="customer.stage || 'NEW'"
                :disabled="movingCustomerId === customer.id"
                @change="moveCustomerToStage(customer.id, $event.target.value)"
                @click.stop
                @dragstart.stop
                class="mt-3 w-full px-2 py-1 text-xs border border-gray-300 dark:border-gray-600 rounded dark:bg-gray-700 dark:text-white disabled:opacity-50"
              >
                <option v-for="option in pipelineStages" :key="option" :value="option">
                  {{ t(`customer.pipeline.stages.${option.toLowerCase()}`) }}
                </option>
              </select>
            </article>
          </div>
        </section>
      </div>
    </section>

    <div v-else-if="filteredCustomers.length === 0" class="text-center py-8 text-gray-600 dark:text-gray-400">
      <Icon icon="mdi:account-off" class="text-4xl mb-2" />
      <p>{{ t('customer.noCustomers') }}</p>
    </div>

    <div v-else class="bg-white dark:bg-gray-800 rounded-lg shadow overflow-hidden">
      <table class="w-full">
        <thead class="bg-gray-50 dark:bg-gray-700">
          <tr>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.name') }}
            </th>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.email') }}
            </th>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.status') }}
            </th>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.tier') }}
            </th>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.conversations') }}
            </th>
            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('customer.lastContact') }}
            </th>
            <th class="px-6 py-3 text-right text-xs font-medium text-gray-500 dark:text-gray-300 uppercase tracking-wider">
              {{ t('common.actions') }}
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-gray-200 dark:divide-gray-700">
          <tr v-for="customer in filteredCustomers" :key="customer.id" class="hover:bg-gray-50 dark:hover:bg-gray-700">
            <td class="px-6 py-4 whitespace-nowrap">
              <div class="flex items-center gap-3">
                <img v-if="customer.avatarUrl" :src="customer.avatarUrl" class="h-10 w-10 rounded-full object-cover" />
                <div v-else class="h-10 w-10 rounded-full bg-gradient-to-br from-blue-400 to-indigo-600 flex items-center justify-center flex-shrink-0">
                  <span class="text-white text-sm font-semibold">{{ customer.name?.charAt(0)?.toUpperCase() || '?' }}</span>
                </div>
                <div>
                  <div class="flex items-center gap-2 flex-wrap">
                    <span class="text-sm font-medium text-gray-900 dark:text-white">{{ customer.name }}</span>
                    <VIPBadge :tier="customer.tier" />
                    <span
                      v-for="tag in (customer.customerTags || []).slice(0, 3)"
                      :key="tag.id"
                      class="px-1.5 py-0.5 text-[10px] rounded-full border"
                      :style="tagChipStyle(tag)"
                    >
                      {{ tag.name }}
                    </span>
                    <span
                      v-if="(customer.customerTags || []).length > 3"
                      class="text-[10px] text-gray-400"
                    >+{{ customer.customerTags.length - 3 }}</span>
                  </div>
                  <div class="text-xs text-gray-500 dark:text-gray-400">{{ customer.externalId }}</div>
                </div>
              </div>
            </td>
            <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-900 dark:text-white">
              {{ customer.email || '-' }}
            </td>
            <td class="px-6 py-4 whitespace-nowrap">
              <span :class="getStatusClass(customer.status)" class="px-2 py-1 text-xs font-medium rounded-full">
                {{ t(`customer.statusOptions.${customer.status?.toLowerCase()}`) }}
              </span>
            </td>
            <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-900 dark:text-white">
              {{ t(`customer.tierOptions.${customer.tier?.toLowerCase()}`) }}
            </td>
            <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-900 dark:text-white">
              {{ customer.totalConversations || 0 }}
            </td>
            <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-500 dark:text-gray-400">
              {{ formatDate(customer.lastContactAt) }}
            </td>
            <td class="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
              <button
                @click="viewCustomer(customer)"
                class="text-blue-600 hover:text-blue-900 dark:text-blue-400 dark:hover:text-blue-300 mr-3"
                :title="t('common.view')"
              >
                <Icon icon="mdi:eye" class="inline-block" />
              </button>
              <button
                @click="editCustomer(customer)"
                class="text-indigo-600 hover:text-indigo-900 dark:text-indigo-400 dark:hover:text-indigo-300 mr-3"
                :title="t('common.edit')"
              >
                <Icon icon="mdi:pencil" class="inline-block" />
              </button>
              <button
                @click="confirmDelete(customer)"
                class="text-red-600 hover:text-red-900 dark:text-red-400 dark:hover:text-red-300"
                :title="t('common.delete')"
              >
                <Icon icon="mdi:delete" class="inline-block" />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- Create/Edit Modal -->
    <div v-if="showModal" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow-xl max-w-2xl w-full mx-4 max-h-[90vh] overflow-y-auto">
        <div class="p-6">
          <h2 class="text-xl font-bold text-gray-900 dark:text-white mb-4">
            {{ isEdit ? t('customer.editCustomer') : t('customer.addCustomer') }}
          </h2>
          <form @submit.prevent="saveCustomer">
            <div class="grid grid-cols-2 gap-4">
              <div class="col-span-2">
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.name') }} *
                </label>
                <input
                  v-model="formData.name"
                  type="text"
                  required
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                />
              </div>
              <div class="col-span-2">
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.externalId') }} *
                </label>
                <input
                  v-model="formData.externalId"
                  type="text"
                  required
                  :disabled="isEdit"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white disabled:opacity-50"
                />
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.email') }}
                </label>
                <input
                  v-model="formData.email"
                  type="email"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                />
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.phone') }}
                </label>
                <input
                  v-model="formData.phone"
                  type="text"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                />
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.status') }}
                </label>
                <select
                  v-model="formData.status"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                >
                  <option value="ACTIVE">{{ t('customer.statusOptions.active') }}</option>
                  <option value="INACTIVE">{{ t('customer.statusOptions.inactive') }}</option>
                  <option value="BLOCKED">{{ t('customer.statusOptions.blocked') }}</option>
                  <option value="CHURNED">{{ t('customer.statusOptions.churned') }}</option>
                </select>
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.tier') }}
                </label>
                <select
                  v-model="formData.tier"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                >
                  <option value="FREE">{{ t('customer.tierOptions.free') }}</option>
                  <option value="BASIC">{{ t('customer.tierOptions.basic') }}</option>
                  <option value="PREMIUM">{{ t('customer.tierOptions.premium') }}</option>
                  <option value="ENTERPRISE">{{ t('customer.tierOptions.enterprise') }}</option>
                </select>
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.language') }}
                </label>
                <input
                  v-model="formData.preferredLanguage"
                  type="text"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                />
              </div>
              <div>
                <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  {{ t('customer.timezone') }}
                </label>
                <input
                  v-model="formData.timezone"
                  type="text"
                  class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg dark:bg-gray-700 dark:text-white"
                />
              </div>
            </div>
            <div class="mt-6 flex justify-end space-x-3">
              <button
                type="button"
                @click="closeModal"
                class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-gray-700"
              >
                {{ t('common.cancel') }}
              </button>
              <button
                type="submit"
                class="px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700"
              >
                {{ t('common.save') }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>

    <!-- Import Modal -->
    <div v-if="showImportModal" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow-xl max-w-2xl w-full mx-4 max-h-[90vh] overflow-y-auto">
        <div class="p-6">
          <h2 class="text-xl font-bold text-gray-900 dark:text-white mb-2">Import khách hàng</h2>
          <p class="text-sm text-gray-500 dark:text-gray-400 mb-4">
            Hỗ trợ .csv / .xlsx / .xls (tối đa 5MB, 5000 dòng). Cột bắt buộc: <b>externalId</b>, <b>name</b>.
            Cột tùy chọn: email, phone, avatarUrl, status, tier, preferredLanguage, timezone, pipelineStage.
          </p>

          <div class="mb-4">
            <input type="file" accept=".csv,.xlsx,.xls" @change="onImportFileChange"
              class="block w-full text-sm text-gray-500 file:mr-4 file:py-2 file:px-4 file:rounded-lg file:border-0 file:bg-blue-50 file:text-blue-700 dark:file:bg-blue-900/30 dark:file:text-blue-300" />
          </div>

          <div v-if="importPreview" class="mb-4 border border-gray-200 dark:border-gray-700 rounded-lg p-4">
            <p class="text-sm font-medium text-gray-900 dark:text-white mb-2">Kết quả kiểm tra (dry-run)</p>
            <div class="grid grid-cols-4 gap-2 text-center text-sm mb-3">
              <div class="bg-gray-50 dark:bg-gray-700 rounded p-2"><div class="text-lg font-bold">{{ importPreview.totalRows }}</div><div class="text-xs text-gray-500">Tổng dòng</div></div>
              <div class="bg-green-50 dark:bg-green-900/30 rounded p-2"><div class="text-lg font-bold text-green-600">{{ importPreview.validRows }}</div><div class="text-xs text-gray-500">Hợp lệ</div></div>
              <div class="bg-blue-50 dark:bg-blue-900/30 rounded p-2"><div class="text-lg font-bold text-blue-600">{{ importPreview.skipped }}</div><div class="text-xs text-gray-500">Sẽ bỏ qua</div></div>
              <div class="bg-red-50 dark:bg-red-900/30 rounded p-2"><div class="text-lg font-bold text-red-600">{{ importPreview.failed }}</div><div class="text-xs text-gray-500">Lỗi</div></div>
            </div>
            <div v-if="importPreview.errors?.length" class="max-h-40 overflow-y-auto text-xs space-y-1">
              <div v-for="(e, i) in importPreview.errors" :key="i" class="text-red-600 dark:text-red-400">
                Dòng {{ e.row }}{{ e.column !== '-' ? ' · ' + e.column : '' }}: {{ e.message }}
              </div>
            </div>
          </div>

          <div v-if="importResult" class="mb-4 border border-green-200 dark:border-green-800 bg-green-50 dark:bg-green-900/20 rounded-lg p-4 text-sm">
            <p class="font-medium text-green-800 dark:text-green-200">
              Import xong: {{ importResult.imported }} tạo mới, {{ importResult.skipped }} bỏ qua (đã tồn tại), {{ importResult.failed }} lỗi.
            </p>
          </div>

          <div v-if="importError" class="mb-4 text-sm text-red-600 dark:text-red-400">{{ importError }}</div>

          <div class="flex justify-end space-x-3">
            <button type="button" @click="closeImportModal"
              class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-gray-700">
              Đóng
            </button>
            <button v-if="!importResult" type="button" @click="runImportPreview" :disabled="!importFile || importLoading"
              class="px-4 py-2 border border-blue-300 text-blue-600 rounded-lg hover:bg-blue-50 disabled:opacity-50">
              {{ importLoading ? 'Đang kiểm tra...' : 'Kiểm tra (dry-run)' }}
            </button>
            <button v-if="importPreview && !importPreview.errors?.length && !importResult" type="button"
              @click="runImportExecute" :disabled="importLoading"
              class="px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700 disabled:opacity-50">
              {{ importLoading ? 'Đang import...' : 'Xác nhận import' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Confirm Delete Modal -->
    <ConfirmModal
      v-model="showDeleteConfirm"
      :title="t('customer.confirmDeleteTitle')"
      :message="t('customer.confirmDelete')"
      :confirm-text="t('common.delete')"
      :cancel-text="t('common.cancel')"
      variant="danger"
      @confirm="executeDelete"
    />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Icon } from '@iconify/vue'
import { useI18n } from 'vue-i18n'
import customerProfileApi from '@/api/customerProfileApi'
import customerTagApi from '@/api/customerTagApi'
import VIPBadge from '@/components/customer/VIPBadge.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'
import { useGatewayTenantStore } from '@/stores/tenant/gateway/myTenantStore'

const { t } = useI18n()
const router = useRouter()
const tenantStore = useGatewayTenantStore()

const customers = ref([])
const loading = ref(true)
const error = ref(null)
const searchQuery = ref('')
const filterStatus = ref('')
const filterTier = ref('')
const filterTag = ref(null)
const allTags = ref([])
const showModal = ref(false)
const isEdit = ref(false)
const showDeleteConfirm = ref(false)
const customerToDelete = ref(null)
const viewMode = ref('list')
const pipelineError = ref(null)
const draggedCustomerId = ref(null)
const movingCustomerId = ref(null)

// Import/export state (Epic 2.6)
const showImportModal = ref(false)
const importFile = ref(null)
const importPreview = ref(null)
const importResult = ref(null)
const importLoading = ref(false)
const importError = ref('')
const exporting = ref(false)
const pipelineStages = ['NEW', 'CONTACTED', 'QUALIFIED', 'NEGOTIATION', 'WON', 'LOST']
const canManagePipeline = computed(() =>
  ['OWNER', 'EDITOR'].includes(tenantStore.currentTenant?.role)
)

const emptyForm = () => ({
  id: null,
  externalId: '',
  name: '',
  email: '',
  phone: '',
  status: 'ACTIVE',
  tier: 'FREE',
  preferredLanguage: '',
  timezone: '',
})

const formData = ref(emptyForm())

const filteredCustomers = computed(() => {
  return customers.value.filter(customer => {
    const q = searchQuery.value.toLowerCase()
    if (q && !customer.name?.toLowerCase().includes(q) && !customer.email?.toLowerCase().includes(q)) return false
    if (filterStatus.value && customer.status !== filterStatus.value) return false
    if (filterTier.value && customer.tier !== filterTier.value) return false
    if (filterTag.value && !(customer.customerTags || []).some(t => t.id === filterTag.value)) return false
    return true
  })
})

const customersForStage = (stage) =>
  filteredCustomers.value.filter(customer => (customer.stage || 'NEW') === stage)

const startCustomerDrag = (customerId) => {
  if (canManagePipeline.value) draggedCustomerId.value = customerId
}

const clearCustomerDrag = () => {
  draggedCustomerId.value = null
}

const dropCustomerOnStage = (stage) => {
  if (draggedCustomerId.value !== null) {
    moveCustomerToStage(draggedCustomerId.value, stage)
  }
  clearCustomerDrag()
}

const moveCustomerToStage = async (customerId, stage) => {
  const customer = customers.value.find(item => item.id === customerId)
  if (!customer || !canManagePipeline.value || customer.stage === stage || movingCustomerId.value !== null) return

  pipelineError.value = null
  movingCustomerId.value = customerId
  try {
    await customerProfileApi.updateCustomerStage(customerId, {
      stage,
      expectedVersion: customer.version ?? 0
    })
    await loadCustomers()
  } catch (err) {
    pipelineError.value = err.response?.status === 409
      ? t('customer.pipeline.staleUpdate')
      : err.message || t('customer.pipeline.updateFailed')
    await loadCustomers()
  } finally {
    movingCustomerId.value = null
  }
}

const onImportFileChange = (e) => {
  importFile.value = e.target.files?.[0] || null
  importPreview.value = null
  importResult.value = null
  importError.value = ''
}

const openImportModal = () => {
  importFile.value = null
  importPreview.value = null
  importResult.value = null
  importError.value = ''
  showImportModal.value = true
}

const closeImportModal = () => {
  showImportModal.value = false
}

const runImportPreview = async () => {
  if (!importFile.value) return
  importLoading.value = true
  importError.value = ''
  importResult.value = null
  try {
    importPreview.value = await customerProfileApi.importPreview(importFile.value)
  } catch (e) {
    importError.value = e?.response?.data?.message || e?.message || 'Kiểm tra file thất bại'
  } finally {
    importLoading.value = false
  }
}

const runImportExecute = async () => {
  if (!importFile.value) return
  importLoading.value = true
  importError.value = ''
  try {
    importResult.value = await customerProfileApi.importExecute(importFile.value)
    await loadCustomers()
  } catch (e) {
    importError.value = e?.response?.data?.message || e?.message || 'Import thất bại'
  } finally {
    importLoading.value = false
  }
}

const exportCsv = async () => {
  exporting.value = true
  try {
    const res = await customerProfileApi.exportCsv()
    const blob = new Blob([res.data], { type: 'text/csv' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'customers.csv'
    link.click()
    URL.revokeObjectURL(url)
  } catch (e) {
    console.error('Export CSV failed:', e)
  } finally {
    exporting.value = false
  }
}

function tagChipStyle(tag) {
  const color = tag.color || '#6B7280'
  return {
    backgroundColor: color + '22',
    color: color,
    borderColor: color + '55',
  }
}

async function loadTags() {
  try {
    allTags.value = await customerTagApi.getTags()
  } catch {
    allTags.value = []
  }
}

const loadCustomers = async () => {
  try {
    loading.value = true
    error.value = null
    customers.value = await customerProfileApi.getCustomerProfiles()
  } catch (err) {
    error.value = err.message
    console.error('Load customers error:', err)
  } finally {
    loading.value = false
  }
}

const getStatusClass = (status) => {
  const classes = {
    ACTIVE: 'bg-green-100 text-green-800 dark:bg-green-900 dark:text-green-200',
    INACTIVE: 'bg-gray-100 text-gray-800 dark:bg-gray-700 dark:text-gray-200',
    BLOCKED: 'bg-red-100 text-red-800 dark:bg-red-900 dark:text-red-200',
    CHURNED: 'bg-yellow-100 text-yellow-800 dark:bg-yellow-900 dark:text-yellow-200',
  }
  return classes[status] || 'bg-gray-100 text-gray-800'
}

const formatDate = (date) => {
  if (!date) return '-'
  return new Date(date).toLocaleDateString('vi-VN')
}

const openCreateModal = () => {
  isEdit.value = false
  formData.value = emptyForm()
  showModal.value = true
}

const editCustomer = (customer) => {
  isEdit.value = true
  formData.value = {
    id: customer.id,
    externalId: customer.externalId,
    name: customer.name,
    email: customer.email,
    phone: customer.phone,
    status: customer.status,
    tier: customer.tier,
    preferredLanguage: customer.preferredLanguage,
    timezone: customer.timezone,
  }
  showModal.value = true
}

// Fix: navigate to detail page instead of console.log
const viewCustomer = (customer) => {
  router.push({ name: 'customer-profile-detail', params: { id: customer.id } })
}

const saveCustomer = async () => {
  try {
    if (isEdit.value) {
      // Fix: use formData.value.id (was undefined before)
      await customerProfileApi.updateCustomerProfile(formData.value.id, formData.value)
    } else {
      await customerProfileApi.createCustomerProfile(formData.value)
    }
    closeModal()
    await loadCustomers()
  } catch (err) {
    error.value = err.message
    console.error('Save customer error:', err)
  }
}

// Fix: use ConfirmModal + only call deleteCustomerProfile (removed wrong updateCustomerStats call)
const confirmDelete = (customer) => {
  customerToDelete.value = customer
  showDeleteConfirm.value = true
}

const executeDelete = async () => {
  if (!customerToDelete.value) return
  try {
    await customerProfileApi.deleteCustomerProfile(customerToDelete.value.id)
    await loadCustomers()
  } catch (err) {
    error.value = err.message
    console.error('Delete customer error:', err)
  } finally {
    customerToDelete.value = null
  }
}

const closeModal = () => {
  showModal.value = false
  formData.value = emptyForm()
}

onMounted(() => {
  loadCustomers()
  loadTags()
})
</script>
