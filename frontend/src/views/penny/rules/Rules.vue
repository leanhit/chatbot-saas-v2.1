<template>
  <div class="penny-rules">
    <!-- Header -->
    <div class="flex justify-between items-center mb-6">
      <div>
        <h1 class="text-2xl font-bold text-gray-900 dark:text-white">
          {{ $t('penny.rules.title') }}
        </h1>
        <p class="text-gray-600 dark:text-gray-400 mt-1">
          {{ $t('penny.rules.subtitle') }}
        </p>
      </div>
      <div class="flex items-center space-x-4">
        <!-- Bot Selection -->
        <div v-if="availableBots.length > 0" class="flex items-center space-x-2">
          <select
            id="rules-bot-selector"
            v-model="selectedBot"
            @change="selectBot(selectedBot)"
            class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-800 text-gray-900 dark:text-white"
          >
            <option value="" disabled>{{ $t('penny.rules.selectBotPlaceholder') }}</option>
            <option
              v-for="bot in availableBots"
              :key="bot.id"
              :value="bot"
            >
              {{ bot.botName }} - {{ getBotTypeDisplayName(bot.botType) }}
            </option>
          </select>
        </div>
        <button
          id="btn-tour-guide-rules"
          @click="startTour"
          class="inline-flex items-center px-4 py-2 border border-gray-300 dark:border-gray-600 text-gray-700 dark:text-gray-200 bg-white dark:bg-gray-800 rounded-md hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors shadow-sm"
        >
          <Icon icon="mdi:help-circle-outline" class="mr-2 text-primary" />
          {{ $t('penny.guide') || 'Hướng dẫn' }}
        </button>
        <button
          id="btn-create-rule"
          @click="showCreateModal = true"
          :disabled="!selectedBot"
          class="inline-flex items-center px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
        >
          <Icon icon="mdi:plus" class="mr-2" />
          {{ $t('penny.rules.createRule') }}
        </button>
      </div>
    </div>

    <!-- Bot Selection Message -->
    <div v-if="!selectedBot && availableBots.length > 0" class="bg-yellow-50 dark:bg-yellow-900/20 border border-yellow-200 dark:border-yellow-800 rounded-lg p-6 mb-6">
      <div class="flex items-center">
        <Icon icon="mdi:information" class="h-5 w-5 text-yellow-600 dark:text-yellow-400 mr-3" />
        <div>
          <h3 class="text-lg font-medium text-yellow-800 dark:text-yellow-200">
            {{ $t('penny.rules.selectBotMessage') }}
          </h3>
          <p class="text-yellow-700 dark:text-yellow-300 mt-1">
            {{ $t('penny.rules.selectBotToManageRules') }}
          </p>
        </div>
      </div>
    </div>

    <!-- No Bots Available -->
    <div v-else-if="availableBots.length === 0" class="text-center py-12">
      <Icon icon="mdi:robot-outline" class="h-16 w-16 text-gray-400 mx-auto mb-4" />
      <h3 class="text-lg font-medium text-gray-900 dark:text-white mb-2">
            {{ $t('penny.rules.noBotsAvailable') }}
      </h3>
      <p class="text-gray-600 dark:text-gray-400 mb-4">
        {{ $t('penny.rules.createBotFirst') }}
      </p>
      <button
        @click="$router.push('/penny-bots')"
        class="inline-flex items-center px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 transition-colors"
      >
        <Icon icon="mdi:robot" class="mr-2" />
        {{ $t('penny.rules.goToBotManagement') }}
      </button>
    </div>

    <!-- Tabs Navigation -->
    <div v-else-if="selectedBot" class="tabs-container">
      <div class="tabs-header">
        <button
          v-for="tab in tabs"
          :key="tab.id"
          @click="activeTab = tab.id"
          :class="['tab-button', { active: activeTab === tab.id }]"
        >
          <Icon :icon="tab.icon" class="tab-icon" />
          <span>{{ tab.label }}</span>
        </button>
      </div>

      <div class="tabs-content">
        <!-- Rules Management Tab -->
        <div v-show="activeTab === 'rules'" class="tab-panel">

    <!-- Stats Cards -->
    <div class="grid grid-cols-1 md:grid-cols-3 gap-4 mb-6">
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
        <div class="flex items-center">
          <div class="p-3 bg-green-100 dark:bg-green-900 rounded-full">
            <Icon icon="mdi:lightning-bolt" class="h-6 w-6 text-green-600 dark:text-green-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-600 dark:text-gray-400">
              {{ $t('penny.rules.activeRulesDisplay') }}
            </p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">
              {{ activeRules.length }}
            </p>
          </div>
        </div>
      </div>

      <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
        <div class="flex items-center">
          <div class="p-3 bg-blue-100 dark:bg-blue-900 rounded-full">
            <Icon icon="mdi:brain" class="h-6 w-6 text-blue-600 dark:text-blue-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-600 dark:text-gray-400">
              {{ $t('penny.rules.aiRules') }}
            </p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">
              {{ aiRules.length }}
            </p>
          </div>
        </div>
      </div>

      <div class="bg-white dark:bg-gray-800 rounded-lg shadow p-6">
        <div class="flex items-center">
          <div class="p-3 bg-purple-100 dark:bg-purple-900 rounded-full">
            <Icon icon="mdi:cog" class="h-6 w-6 text-purple-600 dark:text-purple-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-600 dark:text-gray-400">
              {{ $t('penny.rules.totalRules') }}
            </p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">
              {{ rules.length }}
            </p>
          </div>
        </div>
      </div>
    </div>

    <!-- Search and Filter -->
    <div class="search-filter-bar mb-6">
      <div class="search-input-wrapper">
        <Icon icon="mdi:magnify" class="search-icon" />
        <input
          v-model="searchQuery"
          type="text"
          class="search-input"
          :placeholder="$t('penny.rules.searchFilter.searchPlaceholder')"
        />
        <button
          v-if="searchQuery"
          @click="searchQuery = ''"
          class="clear-search"
        >
          <Icon icon="mdi:close" class="h-4 w-4" />
        </button>
      </div>
      <div class="filter-dropdowns">
        <select
          v-model="filterType"
          class="filter-select"
        >
          <option value="">{{ $t('penny.rules.searchFilter.allTypes') }}</option>
          <option value="RESPONSE">Response</option>
          <option value="REDIRECT">Redirect</option>
          <option value="WEBHOOK">Webhook</option>
          <option value="SCRIPT">Script</option>
          <option value="AI">AI</option>
          <option value="KEYWORD">Keyword</option>
          <option value="INTENT">Intent</option>
        </select>
        <select
          v-model="filterStatus"
          class="filter-select"
        >
          <option value="">{{ $t('penny.rules.searchFilter.allStatus') }}</option>
          <option value="active">{{ $t('penny.rules.searchFilter.active') }}</option>
          <option value="inactive">{{ $t('penny.rules.searchFilter.inactive') }}</option>
        </select>
      </div>
    </div>

    <!-- Loading State -->
    <div v-if="loadingRules" class="loading-state">
      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
        <div v-for="i in 6" :key="i" class="skeleton-card">
          <div class="animate-pulse">
            <div class="flex items-center space-x-4 mb-4">
              <div class="w-12 h-12 bg-gray-300 dark:bg-gray-600 rounded-full"></div>
              <div class="flex-1 space-y-2">
                <div class="h-4 bg-gray-300 dark:bg-gray-600 rounded w-3/4"></div>
                <div class="h-3 bg-gray-300 dark:bg-gray-600 rounded w-1/2"></div>
              </div>
            </div>
            <div class="space-y-2">
              <div class="h-3 bg-gray-300 dark:bg-gray-600 rounded"></div>
              <div class="h-3 bg-gray-300 dark:bg-gray-600 rounded w-5/6"></div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Empty State -->
    <div v-else-if="rules.length === 0" class="empty-state">
      <div class="text-center py-12">
        <Icon icon="mdi:lightning-bolt-outline" class="h-16 w-16 text-gray-400 mx-auto mb-4" />
        <h3 class="text-lg font-medium text-gray-900 dark:text-white mb-2">
          {{ $t('penny.rules.noRulesYet') }}
        </h3>
        <p class="text-gray-600 dark:text-gray-400 mb-4">
          {{ $t('penny.rules.createYourFirstRule') }}
        </p>
        <button
          @click="showCreateModal = true"
          class="inline-flex items-center px-4 py-2 bg-primary text-white rounded-md hover:bg-primary/80 transition-colors"
        >
          <Icon icon="mdi:plus" class="mr-2" />
          {{ $t('penny.rules.createYourFirstRule') }}
        </button>
      </div>
    </div>

    <!-- Rules Grid -->
    <div v-else class="rules-grid">
      <div
        v-for="rule in paginatedRules"
        :key="rule.ruleId"
        class="bg-white dark:bg-gray-800 rounded-lg shadow-md border border-gray-200 dark:border-gray-700 hover:shadow-lg transition-shadow duration-200 p-6"
      >
        <div class="card-header">
          <div class="rule-avatar" :class="{ 'is-inactive': !rule.isActive }">
            <div class="avatar-content">
              <Icon :icon="getRuleTypeIcon(rule.ruleType)" class="h-8 w-8" />
            </div>
          </div>
          <div class="header-main">
            <h3 class="rule-name" :title="rule.name">
              {{ rule.name }}
            </h3>
            <div class="flex items-center space-x-2">
              <span
                :class="[
                  'text-xs py-1 px-2 rounded-md',
                  rule.isActive
                    ? 'bg-green-600 text-white' 
                    : 'bg-red-600 text-white'
                ]"
              >
                {{ rule.isActive ? $t('penny.rules.active') : $t('penny.rules.inactive') }}
              </span>
              <span class="text-xs py-1 px-2 rounded-md bg-blue-100 dark:bg-blue-900 text-blue-800 dark:text-blue-200">
                {{ getRuleTypeDisplayName(rule.ruleType) }}
              </span>
            </div>
          </div>
        </div>

        <div class="card-content">
          <div class="info-item">
            <span class="label">{{ $t('penny.rules.type') }}:</span>
            <span class="value">{{ getRuleTypeDisplayName(rule.ruleType) }}</span>
          </div>
          <div class="info-item">
            <span class="label">{{ $t('penny.rules.bot') }}:</span>
            <span class="value">{{ rule.botName }}</span>
          </div>
          <div v-if="rule.description" class="info-item">
            <span class="label">{{ $t('penny.rules.description') }}:</span>
            <span class="value text-truncate">{{ rule.description }}</span>
          </div>
          <div class="info-item">
            <span class="label">{{ $t('penny.rules.priority') }}:</span>
            <span class="value">{{ rule.priority }}</span>
          </div>
          <div class="info-item">
            <span class="label">{{ $t('penny.rules.created') }}:</span>
            <span class="value">{{ formatDateTime(rule.createdAt) }}</span>
          </div>
        </div>

        <div class="card-footer">
          <div class="action-buttons">
            <div class="flex space-x-2">
              <button
                @click="toggleRuleStatus(rule)"
                :disabled="updatingRule"
                :class="[
                  'text-sm font-medium transition-colors',
                  rule.isActive
                    ? 'text-red-600 dark:text-red-400 hover:text-red-700 dark:hover:text-red-300'
                    : 'text-green-600 dark:text-green-400 hover:text-green-700 dark:hover:text-green-300'
                ]"
              >
                {{ rule.isActive ? $t('penny.rules.disable') : $t('penny.rules.enable') }}
              </button>
              <button
                @click="editRule(rule)"
                class="text-blue-600 dark:text-blue-400 hover:text-blue-700 dark:hover:text-blue-300 text-sm font-medium"
              >
                {{ $t('penny.rules.editRule') }}
              </button>
              <button
                @click="testRule(rule)"
                :title="$t('penny.rules.testExistingRule')"
                class="text-purple-600 dark:text-purple-400 hover:text-purple-700 dark:hover:text-purple-300 text-sm font-medium"
              >
                {{ $t('penny.rules.testRule') }}
              </button>
              <button
                @click="duplicateRule(rule)"
                class="text-orange-600 dark:text-orange-400 hover:text-orange-700 dark:hover:text-orange-300 text-sm font-medium"
              >
                {{ $t('penny.rules.duplicate') }}
              </button>
              <button
                @click="deleteRule(rule)"
                :disabled="deletingRule"
                class="text-red-600 dark:text-red-400 hover:text-red-700 dark:hover:text-red-300 text-sm font-medium"
              >
                {{ $t('penny.rules.deleteRule') }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Pagination Controls -->
    <div v-if="totalPages > 1" class="flex justify-center items-center space-x-4 mt-6">
      <button
        @click="currentPage--"
        :disabled="currentPage === 1"
        class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md hover:bg-gray-50 dark:hover:bg-gray-700 disabled:opacity-50 disabled:cursor-not-allowed text-gray-700 dark:text-gray-200"
      >
        {{ $t('common.previous') || 'Previous' }}
      </button>
      <span class="text-gray-700 dark:text-gray-200">
        {{ $t('common.page') || 'Page' }} {{ currentPage }} {{ $t('common.of') || 'of' }} {{ totalPages }}
      </span>
      <button
        @click="currentPage++"
        :disabled="currentPage === totalPages"
        class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md hover:bg-gray-50 dark:hover:bg-gray-700 disabled:opacity-50 disabled:cursor-not-allowed text-gray-700 dark:text-gray-200"
      >
        {{ $t('common.next') || 'Next' }}
      </button>
    </div>
    </div>

        <!-- Import/Export Tab -->
        <div v-show="activeTab === 'import-export'" class="tab-panel">
          <ImportExportPanel :bot="selectedBot" />
        </div>

        <!-- Changelog Tab -->
        <div v-show="activeTab === 'changelog'" class="tab-panel">
          <ChangelogPanel :bot="selectedBot" />
        </div>

        <!-- Diff Tool Tab -->
        <div v-show="activeTab === 'diff'" class="tab-panel">
          <DiffToolPanel :bot="selectedBot" />
        </div>

        <!-- Quick Replies Tab -->
        <div v-show="activeTab === 'quick-replies'" class="tab-panel">
          <QuickRepliesPanel :bot="selectedBot" />
        </div>
      </div>
    </div>

    <!-- Rule Modal -->
    <PennyRuleModal
      v-if="showCreateModal || editingRule"
      :rule="editingRule"
      :bot="selectedBot"
      @close="closeModal"
      @saved="onRuleSaved"
    />

    <!-- Delete Confirmation Modal -->
    <div v-if="showDeleteConfirm" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg shadow-xl p-6 max-w-md w-full mx-4">
        <h3 class="text-lg font-semibold text-gray-900 dark:text-white mb-2">
          {{ $t('penny.rules.deleteConfirmTitle') || 'Confirm Delete' }}
        </h3>
        <p class="text-gray-600 dark:text-gray-400 mb-6">
          {{ $t('penny.rules.deleteConfirmMessage', { name: ruleToDelete?.name }) || `Are you sure you want to delete "${ruleToDelete?.name}"?` }}
        </p>
        <div class="flex justify-end space-x-3">
          <button
            @click="cancelDelete"
            class="px-4 py-2 border border-gray-300 dark:border-gray-600 text-gray-700 dark:text-gray-200 rounded-md hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors"
          >
            {{ $t('common.cancel') || 'Cancel' }}
          </button>
          <button
            @click="confirmDelete"
            class="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 transition-colors"
          >
            {{ $t('common.delete') || 'Delete' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { computed, ref, onMounted, watch } from 'vue'
import { Icon } from '@iconify/vue'
import { useI18n } from 'vue-i18n'
import { driver } from 'driver.js'
import 'driver.js/dist/driver.css'
import { formatDate, formatDateTime } from '@/utils/dateUtils'
import { usePennyRuleStore } from '@/stores/pennyRuleStore'
import { usePennyBotStore } from '@/stores/pennyBotStore'
import { useToast } from '@/composables/useToast'
import PennyRuleModal from './components/PennyRuleModal.vue'
import ImportExportPanel from './components/ImportExportPanel.vue'
import ChangelogPanel from './components/ChangelogPanel.vue'
import DiffToolPanel from './components/DiffToolPanel.vue'
import QuickRepliesPanel from './components/QuickRepliesPanel.vue'

export default {
  name: 'PennyRules',
  components: {
    Icon,
    PennyRuleModal,
    ImportExportPanel,
    ChangelogPanel,
    DiffToolPanel,
    QuickRepliesPanel
  },
  setup() {
    const { t } = useI18n()
    const toast = useToast()
    const pennyRuleStore = usePennyRuleStore()
    const pennyBotStore = usePennyBotStore()

    // Tabs configuration
    const activeTab = ref('rules')
    const tabs = computed(() => [
      { id: 'rules', label: t('penny.rulesManagement'), icon: 'mdi:script-text' },
      { id: 'import-export', label: t('penny.rules.tabs.importExport'), icon: 'mdi:import-export' },
      { id: 'changelog', label: t('penny.rules.tabs.changelog'), icon: 'mdi:history' },
      { id: 'diff', label: t('penny.rules.tabs.diff'), icon: 'mdi:compare' },
      { id: 'quick-replies', label: 'Quick Replies', icon: 'mdi:lightning-bolt' }
    ])

    // Computed
    const rules = computed(() => pennyRuleStore.rules)
    const activeRules = computed(() => 
      rules.value.filter(rule => rule.isActive)
    )
    const aiRules = computed(() => 
      // Backend RuleType enum doesn't have 'AI' type, return empty array
      // This computed property is not functional with current backend implementation
      []
    )
    const loadingRules = computed(() => pennyRuleStore.loadingRules)
    const updatingRule = computed(() => pennyRuleStore.updatingRule)
    const deletingRule = computed(() => pennyRuleStore.deletingRule)
    const availableBots = computed(() => pennyBotStore.pennyBots)
    const currentBot = computed(() => pennyBotStore.currentBot)
    const currentBotId = computed(() => pennyBotStore.currentBotId)

    // Modal states
    const showCreateModal = ref(false)
    const editingRule = ref(null)
    const selectedBot = ref(null)
    const showDeleteConfirm = ref(false)
    const ruleToDelete = ref(null)

    // Search and filter states
    const searchQuery = ref('')
    const filterType = ref('')
    const filterStatus = ref('')

    // Pagination states
    const currentPage = ref(1)
    const itemsPerPage = ref(12)

    // Filtered rules
    const filteredRules = computed(() => {
      return rules.value.filter(rule => {
        // Search by name
        const matchesSearch = !searchQuery.value || 
          rule.name.toLowerCase().includes(searchQuery.value.toLowerCase())
        
        // Filter by type
        const matchesType = !filterType.value || rule.ruleType === filterType.value
        
        // Filter by status
        const matchesStatus = !filterStatus.value || 
          (filterStatus.value === 'active' ? rule.isActive : !rule.isActive)
        
        return matchesSearch && matchesType && matchesStatus
      })
    })

    // Pagination
    const totalPages = computed(() => Math.ceil(filteredRules.value.length / itemsPerPage.value))
    const paginatedRules = computed(() => {
      const start = (currentPage.value - 1) * itemsPerPage.value
      const end = start + itemsPerPage.value
      return filteredRules.value.slice(start, end)
    })

    // Methods
    const fetchRules = async () => {
      if (!selectedBot.value) {
        console.warn('No bot selected for fetching rules')
        return
      }
      
      try {
        await pennyRuleStore.fetchRules(selectedBot.value.id)
      } catch (error) {
        console.error('Failed to fetch rules:', error)
      }
    }

    const selectBot = async (bot) => {
      selectedBot.value = bot
      currentPage.value = 1 // Reset to page 1 when bot changes
      await fetchRules()
    }

    const toggleRuleStatus = async (rule) => {
      if (!selectedBot.value) {
        console.error('❌ No bot selected for toggle rule status')
        toast.warning('Please select a bot first')
        return
      }
      
      if (!rule.ruleId) {
        console.error('❌ Rule ID is undefined')
        toast.error('Invalid rule: missing rule ID')
        return
      }
      
      try {
        const updateData = { isActive: !rule.isActive }
        await pennyRuleStore.updateRule(selectedBot.value.id, rule.ruleId, updateData)
        toast.success(rule.isActive ? 'Rule disabled' : 'Rule enabled')
      } catch (error) {
        console.error('Failed to toggle rule status:', error)
        toast.error(error, 'Failed to toggle rule status')
      }
    }

    const editRule = (rule) => {
      editingRule.value = { ...rule }
      showCreateModal.value = true
    }

    const deleteRule = async (rule) => {
      if (!selectedBot.value) {
        console.error('❌ No bot selected for delete rule')
        toast.warning('Please select a bot first')
        return
      }
      
      const targetRuleId = rule.ruleId || rule.id
      if (!targetRuleId) {
        console.error('❌ Rule ID is undefined')
        toast.error('Invalid rule: missing rule ID')
        return
      }
      
      // Show confirmation modal instead of native confirm()
      ruleToDelete.value = { ...rule, targetRuleId }
      showDeleteConfirm.value = true
    }

    const cancelDelete = () => {
      showDeleteConfirm.value = false
      ruleToDelete.value = null
    }

    const confirmDelete = async () => {
      if (!ruleToDelete.value) return
      
      try {
        await pennyRuleStore.deleteRule(selectedBot.value.id, ruleToDelete.value.targetRuleId)
        toast.success(`Rule "${ruleToDelete.value.name}" deleted successfully`)
        await fetchRules()
      } catch (error) {
        console.error('Failed to delete rule:', error)
        toast.error(error, 'Failed to delete rule')
      } finally {
        showDeleteConfirm.value = false
        ruleToDelete.value = null
      }
    }

    const testRule = async (rule) => {
      if (!selectedBot.value) {
        console.error('❌ No bot selected for test rule')
        toast.warning('Please select a bot first')
        return
      }
      
      if (!rule.ruleId) {
        console.error('❌ Rule ID is undefined')
        toast.error('Invalid rule: missing rule ID')
        return
      }
      
      try {
        const testData = {
          intent: rule.triggerType === 'INTENT' ? rule.triggerValue : 'test_intent',
          message: rule.triggerType === 'KEYWORD' || rule.triggerType === 'REGEX' 
            ? rule.triggerValue 
            : 'test message',
          context: {
            userId: 'test_user',
            platform: 'test'
          }
        }
        
        const result = await pennyRuleStore.testRule(selectedBot.value.id, rule.ruleId, testData)
        if (result.matches) {
          toast.success(`Rule "${result.ruleName}" matched test data!`, 'Test Matched')
        } else {
          toast.warning('Rule did not match test data.', 'No Match')
        }
      } catch (error) {
        console.error('Rule test failed:', error)
        toast.error(error, 'Rule test failed')
      }
    }

    const duplicateRule = async (rule) => {
      if (!selectedBot.value) {
        console.error('❌ No bot selected for duplicate rule')
        toast.warning('Please select a bot first')
        return
      }
      
      try {
        const duplicatedRule = {
          ...rule,
          name: `${rule.name} (Copy)`,
          isActive: false,
          action: rule.action || '',
          condition: rule.condition || ''
        }
        delete duplicatedRule.ruleId
        delete duplicatedRule.createdAt
        delete duplicatedRule.updatedAt
        
        await pennyRuleStore.createRule(selectedBot.value.id, duplicatedRule)
        toast.success('Rule duplicated successfully')
        fetchRules()
      } catch (error) {
        console.error('Failed to duplicate rule:', error)
        toast.error(error, 'Failed to duplicate rule')
      }
    }

    const closeModal = () => {
      showCreateModal.value = false
      editingRule.value = null
    }

    // Watch for search/filter changes to reset pagination
    const resetPagination = () => {
      currentPage.value = 1
    }

    watch([searchQuery, filterType, filterStatus], resetPagination)

    const onRuleSaved = () => {
      closeModal()
      fetchRules()
    }

    const getRuleTypeIcon = (type) => {
      const icons = {
        'RESPONSE': 'mdi:message-text',
        'REDIRECT': 'mdi:directions',
        'WEBHOOK': 'mdi:webhook',
        'SCRIPT': 'mdi:script',
        'AI': 'mdi:brain',
        'KEYWORD': 'mdi:key',
        'INTENT': 'mdi:target-account',
        'TIME_BASED': 'mdi:clock',
        'CONDITION': 'mdi:logic',
        'CUSTOM': 'mdi:cog'
      }
      return icons[type] || 'mdi:cog'
    }

    const getRuleTypeDisplayName = (type) => {
      const names = {
        'RESPONSE': 'Response',
        'REDIRECT': 'Redirect',
        'WEBHOOK': 'Webhook',
        'SCRIPT': 'Script',
        'AI': 'AI Rule',
        'KEYWORD': 'Keyword',
        'INTENT': 'Intent',
        'TIME_BASED': 'Time Based',
        'CONDITION': 'Condition',
        'CUSTOM': 'Custom'
      }
      return names[type] || type
    }

    const getBotTypeDisplayName = (botType) => {
      const names = {
        'GENERAL': 'General Purpose',
        'SUPPORT': 'Customer Support',
        'BUSINESS': 'Business & Sales',
        'BOTPRESS': 'Botpress Integration'
      }
      return names[botType] || botType
    }

    const startTour = () => {
      const tourDriver = driver({
        showProgress: true,
        animate: true,
        allowClose: true,
        overlayColor: 'rgba(0, 0, 0, 0.75)',
        nextBtnText: 'Tiếp theo',
        prevBtnText: 'Quay lại',
        doneBtnText: 'Xong',
        steps: [
          {
            element: '#btn-tour-guide-rules',
            popover: {
              title: 'Quản lý Quy tắc Điều hướng 📜',
              description: 'Cho phép bạn định nghĩa các từ khóa trigger và phản hồi tự động trước khi tin nhắn tới AI.',
              side: 'bottom',
              align: 'end'
            }
          },
          {
            element: '#rules-bot-selector',
            popover: {
              title: 'Chọn Penny Bot 🤖',
              description: 'Lựa chọn Bot mà bạn muốn xem hoặc áp dụng tập quy tắc.',
              side: 'bottom',
              align: 'start'
            }
          },
          {
            element: '#btn-create-rule',
            popover: {
              title: 'Tạo Quy tắc Mới ➕',
              description: 'Tạo quy tắc mới với các chế độ khớp từ khóa (Exact Match, Contains, Regex) hoặc AI Intent Routing.',
              side: 'bottom',
              align: 'end'
            }
          }
        ]
      })
      tourDriver.drive()
    }

    // Lifecycle
    onMounted(async () => {
      if (!availableBots.value || availableBots.value.length === 0) {
        try {
          await pennyBotStore.fetchPennyBots()
        } catch (err) {
          console.error('Failed to fetch Penny bots:', err)
        }
      }

      const targetBot = currentBot.value || (availableBots.value && availableBots.value.length > 0 ? availableBots.value[0] : null)
      if (targetBot) {
        selectedBot.value = targetBot
        pennyBotStore.setCurrentBotId(targetBot.id || targetBot.botId)
        fetchRules()
      }
    })

    return {
      // Data
      rules,
      activeRules,
      aiRules,
      loadingRules,
      updatingRule,
      deletingRule,
      showCreateModal,
      editingRule,
      selectedBot,
      availableBots,
      currentBot,
      currentBotId,
      activeTab,
      tabs,
      searchQuery,
      filterType,
      filterStatus,
      filteredRules,
      currentPage,
      itemsPerPage,
      totalPages,
      paginatedRules,
      showDeleteConfirm,
      ruleToDelete,

      // Methods
      fetchRules,
      selectBot,
      toggleRuleStatus,
      editRule,
      deleteRule,
      cancelDelete,
      confirmDelete,
      testRule,
      duplicateRule,
      closeModal,
      onRuleSaved,
      getRuleTypeIcon,
      getRuleTypeDisplayName,
      formatDate,
      formatDateTime,
      getBotTypeDisplayName,
      startTour
    }
  }
}
</script>

<style scoped>
.penny-rules {
  width: 100%;
  padding: 20px;
}

.rules-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 20px;
  margin-top: 10px;
}

.search-filter-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}

.search-input-wrapper {
  position: relative;
  flex: 1;
  min-width: 200px;
}

.search-icon {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: #9ca3af;
  pointer-events: none;
}

.search-input {
  width: 100%;
  padding: 10px 12px 10px 40px;
  border: 1px solid #d1d5db;
  border-radius: 8px;
  font-size: 14px;
  background: white;
  color: #1f2937;
  transition: all 0.2s;
}

.dark .search-input {
  background: #374151;
  border-color: #4b5563;
  color: white;
}

.search-input:focus {
  outline: none;
  border-color: #3b82f6;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}

.clear-search {
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  background: none;
  border: none;
  padding: 4px;
  border-radius: 4px;
  cursor: pointer;
  color: #9ca3af;
  transition: all 0.2s;
}

.clear-search:hover {
  background: #f3f4f6;
  color: #6b7280;
}

.dark .clear-search:hover {
  background: #4b5563;
  color: #d1d5db;
}

.filter-dropdowns {
  display: flex;
  gap: 8px;
}

.filter-select {
  padding: 10px 12px;
  border: 1px solid #d1d5db;
  border-radius: 8px;
  font-size: 14px;
  background: white;
  color: #1f2937;
  transition: all 0.2s;
}

.dark .filter-select {
  background: #374151;
  border-color: #4b5563;
  color: white;
}

.filter-select:focus {
  outline: none;
  border-color: #3b82f6;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}

.card-header {
  display: flex;
  align-items: center;
  gap: 15px;
  margin-bottom: 20px;
}

.rule-avatar {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  overflow: hidden;
  flex-shrink: 0;
  background: #3b82f6;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
}

.rule-avatar.is-inactive {
  filter: grayscale(1);
  opacity: 0.6;
}

.avatar-content {
  display: flex;
  align-items: center;
  justify-content: center;
}

.header-main {
  flex: 1;
  overflow: hidden;
}

.rule-name {
  margin: 0 0 4px 0;
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.dark .rule-name {
  color: white;
}

.card-content {
  background-color: #f9fafb;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 20px;
}

.dark .card-content {
  background-color: #374151;
}

.info-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 6px;
  font-size: 13px;
}

.info-item:last-child {
  margin-bottom: 0;
}

.label {
  color: #6b7280;
  font-weight: 500;
}

.dark .label {
  color: #9ca3af;
}

.value {
  color: #374151;
  font-weight: 500;
}

.dark .value {
  color: #d1d5db;
}

.text-truncate {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.card-footer {
  border-top: 1px solid #f3f4f6;
  padding-top: 15px;
}

.dark .card-footer {
  border-top-color: #374151;
}

.action-buttons {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.skeleton-card {
  background: white;
  border-radius: 12px;
  border: 1px solid #e5e7eb;
  padding: 20px;
}

.dark .skeleton-card {
  background: #1f2937;
  border-color: #374151;
}

.empty-state {
  text-align: center;
  padding: 40px 0;
}

.loading-state {
  margin-top: 20px;
}

/* Tabs Styles */
.tabs-container {
  width: 100%;
}

.tabs-header {
  display: flex;
  gap: 4px;
  border-bottom: 2px solid #e5e7eb;
  margin-bottom: 24px;
}

.dark .tabs-header {
  border-bottom-color: #374151;
}

.tab-button {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 20px;
  background: transparent;
  border: none;
  border-bottom: 2px solid transparent;
  font-size: 14px;
  font-weight: 500;
  color: #6b7280;
  cursor: pointer;
  transition: all 0.2s;
  margin-bottom: -2px;
}

.dark .tab-button {
  color: #9ca3af;
}

.tab-button:hover {
  color: #3b82f6;
  background: #f9fafb;
}

.dark .tab-button:hover {
  color: #60a5fa;
  background: #374151;
}

.tab-button.active {
  color: #3b82f6;
  border-bottom-color: #3b82f6;
}

.dark .tab-button.active {
  color: #60a5fa;
  border-bottom-color: #60a5fa;
}

.tab-icon {
  font-size: 18px;
}

.tabs-content {
  min-height: 400px;
}

.tab-panel {
  animation: fadeIn 0.3s ease-in-out;
}

@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
