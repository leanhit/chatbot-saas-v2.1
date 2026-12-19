<template>
  <div class="p-6">
    <div class="flex flex-wrap items-center justify-between gap-4 mb-6">
      <div>
        <h1 class="text-2xl font-bold text-gray-900 dark:text-white">CRM Report</h1>
        <p class="text-gray-600 dark:text-gray-400 mt-1">Báo cáo hội thoại, lead conversion, response time và workload agent</p>
      </div>
      <div class="flex items-center gap-2 flex-wrap">
        <input v-model="from" type="date" class="px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white text-sm" />
        <span class="text-gray-400">→</span>
        <input v-model="to" type="date" class="px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white text-sm" />
        <button @click="loadAll" :disabled="loading"
          class="px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 text-sm disabled:opacity-50">
          {{ loading ? 'Đang tải...' : 'Áp dụng' }}
        </button>
        <button @click="exportCsv" :disabled="exporting"
          class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md text-gray-700 dark:text-gray-200 hover:bg-gray-50 dark:hover:bg-gray-700 text-sm disabled:opacity-50">
          <Icon icon="mdi:file-delimited" class="inline mr-1" />
          {{ exporting ? 'Đang xuất...' : 'Export CSV' }}
        </button>
      </div>
    </div>

    <div v-if="error" class="mb-4 p-3 bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-lg text-sm text-red-700 dark:text-red-300">
      {{ error }}
    </div>

    <!-- Overview -->
    <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6 mb-6">
      <h2 class="text-lg font-semibold text-gray-900 dark:text-white mb-4">Tổng quan hội thoại</h2>
      <div v-if="overview" class="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div>
          <p class="text-sm text-gray-500 mb-2">Theo kênh</p>
          <div v-for="(count, ch) in overview.byChannel" :key="ch" class="flex justify-between text-sm py-1">
            <span class="text-gray-600 dark:text-gray-400">{{ ch }}</span>
            <span class="font-medium text-gray-900 dark:text-white">{{ count }}</span>
          </div>
          <p v-if="!Object.keys(overview.byChannel).length" class="text-sm text-gray-400">Không có dữ liệu</p>
        </div>
        <div>
          <p class="text-sm text-gray-500 mb-2">Theo trạng thái</p>
          <div v-for="(count, st) in overview.byStatus" :key="st" class="flex justify-between text-sm py-1">
            <span class="text-gray-600 dark:text-gray-400">{{ st }}</span>
            <span class="font-medium text-gray-900 dark:text-white">{{ count }}</span>
          </div>
          <p v-if="!Object.keys(overview.byStatus).length" class="text-sm text-gray-400">Không có dữ liệu</p>
        </div>
        <div>
          <p class="text-sm text-gray-500 mb-2">Theo resolution</p>
          <div v-for="(count, rs) in overview.byResolutionStatus" :key="rs" class="flex justify-between text-sm py-1">
            <span class="text-gray-600 dark:text-gray-400">{{ rs || 'pending' }}</span>
            <span class="font-medium text-gray-900 dark:text-white">{{ count }}</span>
          </div>
          <p v-if="!Object.keys(overview.byResolutionStatus).length" class="text-sm text-gray-400">Không có dữ liệu</p>
        </div>
      </div>
      <div v-else class="text-center py-6 text-gray-400">{{ loading ? 'Đang tải...' : 'Chưa có dữ liệu' }}</div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6 mb-6">
      <!-- Lead conversion -->
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
        <h2 class="text-lg font-semibold text-gray-900 dark:text-white mb-4">Lead conversion</h2>
        <div v-if="leadConversion" class="space-y-3">
          <div class="flex gap-4 text-sm mb-2">
            <span class="text-gray-600 dark:text-gray-400">Won rate: <b class="text-green-600">{{ leadConversion.wonRate.toFixed(1) }}%</b></span>
            <span class="text-gray-600 dark:text-gray-400">Qualified+: <b class="text-blue-600">{{ leadConversion.qualifiedRate.toFixed(1) }}%</b></span>
            <span class="text-gray-600 dark:text-gray-400">Total: <b>{{ leadConversion.totalCustomers }}</b></span>
          </div>
          <div v-for="(count, stage) in leadConversion.byStage" :key="stage" class="flex items-center gap-3">
            <span class="w-28 text-xs text-gray-600 dark:text-gray-400 truncate">{{ stage }}</span>
            <div class="flex-1 bg-gray-200 dark:bg-gray-700 rounded-full h-4">
              <div class="bg-blue-500 h-4 rounded-full"
                :style="{ width: leadConversion.totalCustomers ? (count / leadConversion.totalCustomers * 100) + '%' : '0%' }" />
            </div>
            <span class="w-12 text-right text-sm font-medium text-gray-900 dark:text-white">{{ count }}</span>
          </div>
        </div>
        <div v-else class="text-center py-6 text-gray-400">{{ loading ? 'Đang tải...' : 'Chưa có dữ liệu' }}</div>
      </div>

      <!-- Response times -->
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
        <h2 class="text-lg font-semibold text-gray-900 dark:text-white mb-4">Response & resolution time</h2>
        <div v-if="responseTimes" class="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div class="bg-gray-50 dark:bg-gray-700/50 rounded-lg p-4 text-center">
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ formatDuration(responseTimes.avgFirstAgentResponseSeconds) }}</p>
            <p class="text-xs text-gray-500 mt-1">First agent response</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700/50 rounded-lg p-4 text-center">
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ formatDuration(responseTimes.avgFirstBotResponseSeconds) }}</p>
            <p class="text-xs text-gray-500 mt-1">First bot response</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700/50 rounded-lg p-4 text-center">
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ formatDuration(responseTimes.avgResolutionSeconds) }}</p>
            <p class="text-xs text-gray-500 mt-1">Avg resolution ({{ responseTimes.resolvedCount }} resolved)</p>
          </div>
        </div>
        <div v-else class="text-center py-6 text-gray-400">{{ loading ? 'Đang tải...' : 'Chưa có dữ liệu' }}</div>
      </div>
    </div>

    <!-- Agent workload -->
    <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
      <h2 class="text-lg font-semibold text-gray-900 dark:text-white mb-4">Agent workload (leaderboard)</h2>
      <div v-if="agentWorkload.length" class="overflow-x-auto">
        <table class="w-full text-sm">
          <thead>
            <tr class="text-left text-gray-500 dark:text-gray-400 border-b dark:border-gray-700">
              <th class="py-2 pr-4">#</th>
              <th class="py-2 pr-4">Agent</th>
              <th class="py-2 pr-4 text-right">Total</th>
              <th class="py-2 pr-4 text-right">Resolved</th>
              <th class="py-2 pr-4 text-right">Rate</th>
              <th class="py-2 pr-4 text-right">Avg first resp</th>
              <th class="py-2 text-right">Open</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(a, i) in agentWorkload" :key="a.agentId" class="border-b dark:border-gray-700/50">
              <td class="py-2 pr-4 text-gray-500">{{ i + 1 }}</td>
              <td class="py-2 pr-4 font-medium text-gray-900 dark:text-white">{{ a.agentName }}</td>
              <td class="py-2 pr-4 text-right">{{ a.totalConversations }}</td>
              <td class="py-2 pr-4 text-right text-green-600">{{ a.resolvedCount }}</td>
              <td class="py-2 pr-4 text-right">{{ a.resolutionRate.toFixed(1) }}%</td>
              <td class="py-2 pr-4 text-right">{{ formatDuration(a.avgFirstResponseSeconds) }}</td>
              <td class="py-2 text-right">{{ a.openCount }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="text-center py-6 text-gray-400">{{ loading ? 'Đang tải...' : 'Không có dữ liệu agent' }}</div>
    </div>
  </div>
</template>

<script>
import { ref, onMounted } from 'vue'
import { Icon } from '@iconify/vue'
import crmReportApi from '@/api/crmReportApi'
import { useToast } from '@/composables/useToast'

export default {
  name: 'CrmReport',
  components: { Icon },
  setup() {
    const toast = useToast()
    const today = new Date().toISOString().slice(0, 10)
    const monthAgo = new Date(Date.now() - 30 * 86400000).toISOString().slice(0, 10)
    const from = ref(monthAgo)
    const to = ref(today)
    const loading = ref(false)
    const exporting = ref(false)
    const error = ref('')
    const overview = ref(null)
    const leadConversion = ref(null)
    const responseTimes = ref(null)
    const agentWorkload = ref([])

    const formatDuration = (sec) => {
      if (sec == null) return '—'
      if (sec < 60) return `${Math.round(sec)}s`
      if (sec < 3600) return `${Math.round(sec / 60)}m`
      return `${(sec / 3600).toFixed(1)}h`
    }

    const loadAll = async () => {
      if (!from.value || !to.value) {
        error.value = 'Vui lòng chọn đủ from/to'
        return
      }
      loading.value = true
      error.value = ''
      try {
        const [o, l, r, a] = await Promise.all([
          crmReportApi.overview(from.value, to.value),
          crmReportApi.leadConversion(from.value, to.value),
          crmReportApi.responseTimes(from.value, to.value),
          crmReportApi.agentWorkload(from.value, to.value)
        ])
        overview.value = o
        leadConversion.value = l
        responseTimes.value = r
        agentWorkload.value = Array.isArray(a) ? a : []
      } catch (e) {
        error.value = e?.response?.data?.message || e?.message || 'Không tải được report'
      } finally {
        loading.value = false
      }
    }

    const exportCsv = async () => {
      exporting.value = true
      try {
        const res = await crmReportApi.exportCsv(from.value, to.value)
        const blob = new Blob([res.data], { type: 'text/csv' })
        const url = URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.download = `crm-report-${from.value}-${to.value}.csv`
        link.click()
        URL.revokeObjectURL(url)
      } catch (e) {
        toast.error('Export CSV thất bại')
      } finally {
        exporting.value = false
      }
    }

    onMounted(loadAll)

    return { from, to, loading, exporting, error, overview, leadConversion, responseTimes, agentWorkload, formatDuration, loadAll, exportCsv }
  }
}
</script>
