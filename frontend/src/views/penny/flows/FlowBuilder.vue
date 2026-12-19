<template>
  <div class="penny-flow-builder p-6">
    <div class="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4 mb-6 pb-4 border-b border-gray-200 dark:border-gray-700">
      <div>
        <h1 class="text-2xl font-bold text-gray-900 dark:text-white flex items-center gap-2">
          <Icon icon="mdi:source-branch" class="text-purple-500" />
          Chatbot Flow Builder
        </h1>
        <p class="text-sm text-gray-500 dark:text-gray-400 mt-0.5">
          Graph node/edge typed — draft/published, validation, dry-run, rollback, import/export JSON.
        </p>
      </div>
      <select v-model="selectedBotId" @change="onBotChange"
        class="px-3.5 py-2 border border-gray-300 dark:border-gray-600 rounded-lg bg-white dark:bg-gray-800 text-gray-900 dark:text-white text-sm">
        <option value="" disabled>-- Chọn Penny Bot --</option>
        <option v-for="bot in availableBots" :key="bot.id || bot.botId" :value="bot.id || bot.botId">
          {{ bot.botName }}
        </option>
      </select>
    </div>

    <div v-if="!selectedBotId" class="text-sm text-gray-400">Chọn bot để quản lý flows.</div>

    <div v-else class="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <!-- Flow list -->
      <div class="bg-white dark:bg-gray-800 rounded-lg border border-gray-200 dark:border-gray-700 p-4">
        <div class="flex items-center justify-between mb-3">
          <h2 class="font-semibold text-gray-900 dark:text-white">Flows</h2>
          <button @click="createFlow" class="text-xs px-2 py-1 bg-primary text-white rounded">+ New</button>
        </div>
        <div v-if="flows.length === 0" class="text-xs text-gray-400">Chưa có flow nào.</div>
        <div v-for="f in flows" :key="f.id"
          @click="selectFlow(f)"
          class="p-2 rounded cursor-pointer mb-1 text-sm flex items-center justify-between"
          :class="selectedFlow?.id === f.id ? 'bg-purple-100 dark:bg-purple-900/40' : 'hover:bg-gray-100 dark:hover:bg-gray-700'">
          <span class="text-gray-800 dark:text-gray-200">{{ f.name }}</span>
          <span class="text-xs px-1.5 py-0.5 rounded"
            :class="f.status === 'PUBLISHED' ? 'bg-green-100 text-green-700' : 'bg-gray-100 text-gray-600'">
            {{ f.status }} v{{ f.currentVersion }}
          </span>
        </div>
      </div>

      <!-- Editor -->
      <div class="lg:col-span-2 bg-white dark:bg-gray-800 rounded-lg border border-gray-200 dark:border-gray-700 p-4">
        <div v-if="!selectedFlow" class="text-sm text-gray-400">Chọn hoặc tạo flow để chỉnh sửa.</div>
        <template v-else>
          <div class="flex flex-wrap items-center gap-2 mb-3">
            <input v-model="flowName" class="px-3 py-1.5 border rounded text-sm bg-white dark:bg-gray-700 dark:text-white" placeholder="Flow name" />
            <button @click="saveDraft" :disabled="saving" class="px-3 py-1.5 text-sm border rounded disabled:opacity-50">Save draft</button>
            <button @click="doValidate" class="px-3 py-1.5 text-sm border rounded">Validate</button>
            <button @click="doPublish" class="px-3 py-1.5 text-sm bg-green-600 text-white rounded">Publish</button>
            <button @click="doExport" class="px-3 py-1.5 text-sm border rounded">Export</button>
            <label class="px-3 py-1.5 text-sm border rounded cursor-pointer">Import
              <input type="file" accept=".json" class="hidden" @change="doImport" />
            </label>
            <button @click="confirmDelete" class="px-3 py-1.5 text-sm border border-red-300 text-red-600 rounded">Delete</button>
          </div>

          <textarea v-model="graphJson" rows="14" spellcheck="false"
            class="w-full font-mono text-xs border rounded p-2 bg-gray-50 dark:bg-gray-900 dark:text-gray-200"></textarea>

          <!-- Dry-run -->
          <div class="mt-3 flex items-center gap-2">
            <input v-model="dryRunInput" placeholder="Dry-run input..." class="flex-1 px-3 py-1.5 border rounded text-sm bg-white dark:bg-gray-700 dark:text-white" />
            <button @click="doDryRun" class="px-3 py-1.5 text-sm border rounded">Dry-run</button>
          </div>
          <div v-if="dryRunResult" class="mt-2 text-xs bg-gray-50 dark:bg-gray-900 rounded p-2 font-mono">
            <div :class="dryRunResult.completed ? 'text-green-600' : 'text-amber-600'">
              {{ dryRunResult.completed ? 'Completed' : 'Incomplete' }} — end: {{ dryRunResult.endNodeId }}
              <span v-if="dryRunResult.error" class="text-red-500">({{ dryRunResult.error }})</span>
            </div>
            <div>Path: {{ (dryRunResult.path || []).join(' → ') }}</div>
            <div v-for="(m, i) in dryRunResult.messages" :key="i">💬 {{ m }}</div>
          </div>

          <!-- Validation result -->
          <div v-if="validationResult" class="mt-2 text-xs">
            <span :class="validationResult.valid ? 'text-green-600' : 'text-red-600'">
              {{ validationResult.valid ? 'Valid' : 'Invalid' }}
            </span>
            <ul v-if="validationResult.errors?.length" class="list-disc pl-5 text-red-500">
              <li v-for="(e, i) in validationResult.errors" :key="i">{{ e }}</li>
            </ul>
          </div>

          <!-- Versions -->
          <div class="mt-4">
            <h3 class="text-sm font-semibold text-gray-700 dark:text-gray-300 mb-1">Versions</h3>
            <div v-if="versions.length === 0" class="text-xs text-gray-400">Chưa publish version nào.</div>
            <div v-for="v in versions" :key="v.id" class="flex items-center justify-between text-xs py-1 border-b dark:border-gray-700">
              <span class="text-gray-600 dark:text-gray-400">v{{ v.version }} — {{ v.action }} by {{ v.publishedBy }} ({{ formatDate(v.createdAt) }})</span>
              <button @click="doRollback(v.version)" class="text-amber-600 hover:underline">Rollback</button>
            </div>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Icon } from '@iconify/vue'
import { pennyApi } from '@/api/pennyApi'
import { usePennyBotStore } from '@/stores/pennyBotStore'

const pennyBotStore = usePennyBotStore()
const availableBots = computed(() => pennyBotStore.pennyBots || [])
const selectedBotId = ref('')
const flows = ref([])
const selectedFlow = ref(null)
const flowName = ref('')
const graphJson = ref('')
const saving = ref(false)
const validationResult = ref(null)
const dryRunInput = ref('')
const dryRunResult = ref(null)
const versions = ref([])

const DEFAULT_GRAPH = JSON.stringify({
  nodes: [
    { id: 'start', type: 'START', label: 'Start', config: {} },
    { id: 'msg1', type: 'MESSAGE', label: 'Welcome', config: { text: 'Xin chào! Mình có thể giúp gì?' } },
    { id: 'end', type: 'END', label: 'End', config: {} }
  ],
  edges: [
    { id: 'e1', source: 'start', target: 'msg1' },
    { id: 'e2', source: 'msg1', target: 'end' }
  ]
}, null, 2)

async function onBotChange() {
  selectedFlow.value = null
  await loadFlows()
}

async function loadFlows() {
  if (!selectedBotId.value) return
  try {
    const res = await pennyApi.listFlows(selectedBotId.value)
    flows.value = res.data?.data ?? res.data ?? []
  } catch (e) {
    console.error('loadFlows', e)
    flows.value = []
  }
}

async function selectFlow(f) {
  selectedFlow.value = f
  flowName.value = f.name
  try {
    const res = await pennyApi.getFlow(selectedBotId.value, f.id)
    const detail = res.data?.data ?? res.data
    graphJson.value = detail.draftGraph || DEFAULT_GRAPH
    await loadVersions()
  } catch (e) {
    graphJson.value = DEFAULT_GRAPH
  }
}

async function createFlow() {
  if (!selectedBotId.value) return
  const name = prompt('Flow name:', 'New flow')
  if (!name) return
  try {
    const res = await pennyApi.createFlow(selectedBotId.value, { name, graphJson: DEFAULT_GRAPH })
    await loadFlows()
    const created = res.data?.data ?? res.data
    const f = flows.value.find(x => x.id === created.id) || created
    selectFlow(f)
  } catch (e) {
    alert('Create failed: ' + (e.response?.data?.message || e.message))
  }
}

async function saveDraft() {
  if (!selectedFlow.value) return
  saving.value = true
  try {
    await pennyApi.updateFlow(selectedBotId.value, selectedFlow.value.id, { name: flowName.value, graphJson: graphJson.value })
    await loadFlows()
  } catch (e) {
    alert('Save failed: ' + (e.response?.data?.message || e.message))
  } finally {
    saving.value = false
  }
}

async function doValidate() {
  validationResult.value = null
  try {
    const res = await pennyApi.validateFlow(selectedBotId.value, selectedFlow.value.id)
    validationResult.value = res.data?.data ?? res.data
  } catch (e) {
    validationResult.value = { valid: false, errors: [e.response?.data?.message || e.message] }
  }
}

async function doPublish() {
  try {
    await pennyApi.publishFlow(selectedBotId.value, selectedFlow.value.id)
    await loadFlows()
    await loadVersions()
    alert('Published')
  } catch (e) {
    alert('Publish failed: ' + (e.response?.data?.message || e.message))
  }
}

async function doDryRun() {
  try {
    const res = await pennyApi.dryRunFlow(selectedBotId.value, selectedFlow.value.id, dryRunInput.value)
    dryRunResult.value = res.data?.data ?? res.data
  } catch (e) {
    dryRunResult.value = { completed: false, path: [], messages: [], endNodeId: null, error: e.response?.data?.message || e.message }
  }
}

async function doExport() {
  try {
    const res = await pennyApi.exportFlow(selectedBotId.value, selectedFlow.value.id)
    const payload = res.data?.data ?? res.data
    const blob = new Blob([payload.graphJson], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `flow-${selectedFlow.value.name}.json`
    a.click()
    URL.revokeObjectURL(url)
  } catch (e) {
    alert('Export failed')
  }
}

async function doImport(e) {
  const file = e.target.files?.[0]
  if (!file) return
  const text = await file.text()
  try {
    await pennyApi.importFlow(selectedBotId.value, selectedFlow.value.id, text)
    graphJson.value = text
    alert('Imported')
  } catch (err) {
    alert('Import failed: ' + (err.response?.data?.message || err.message))
  }
  e.target.value = ''
}

async function doRollback(version) {
  if (!confirm(`Rollback to version ${version}?`)) return
  try {
    await pennyApi.rollbackFlow(selectedBotId.value, selectedFlow.value.id, version)
    await loadFlows()
    await loadVersions()
    alert('Rolled back')
  } catch (e) {
    alert('Rollback failed: ' + (e.response?.data?.message || e.message))
  }
}

async function loadVersions() {
  if (!selectedFlow.value) return
  try {
    const res = await pennyApi.listFlowVersions(selectedBotId.value, selectedFlow.value.id)
    versions.value = res.data?.data ?? res.data ?? []
  } catch (e) {
    versions.value = []
  }
}

async function confirmDelete() {
  if (!confirm('Delete this flow?')) return
  try {
    await pennyApi.deleteFlow(selectedBotId.value, selectedFlow.value.id)
    selectedFlow.value = null
    await loadFlows()
  } catch (e) {
    alert('Delete failed')
  }
}

function formatDate(d) {
  return d ? new Date(d).toLocaleString() : ''
}

onMounted(async () => {
  if (availableBots.value.length === 0) {
    try { await pennyBotStore.fetchPennyBots() } catch (e) { console.error(e) }
  }
})
</script>
