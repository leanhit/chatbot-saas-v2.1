<template>
  <div class="penny-connections">
    <!-- Header -->
    <div class="bg-white dark:bg-gray-800 shadow rounded-lg mb-6">
      <div class="px-4 pt-5 pb-4 sm:p-6 sm:pb-4">
        <div class="flex items-center justify-between">
          <div>
            <h1 class="text-2xl font-bold text-gray-900 dark:text-white">
              {{ $t('penny.connections.title') }}
            </h1>
            <p class="text-gray-600 dark:text-gray-400 mt-1">
              {{ $t('penny.connections.subtitle') }}
              <span v-if="currentBot" class="ml-2 text-blue-600 dark:text-blue-400">
                - {{ currentBot.botName }}
              </span>
            </p>
          </div>
          <div class="flex items-center space-x-4">
            <!-- Bot Selection -->
            <div v-if="availableBots && availableBots.length > 0" class="flex items-center space-x-2">
              <label class="text-sm font-medium text-gray-700 dark:text-gray-300">
                {{ $t('penny.connections.selectBot') }}
              </label>
              <select
                id="conn-bot-selector"
                v-model="selectedBot"
                @change="selectBot(selectedBot)"
                class="px-4 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-800 text-gray-900 dark:text-white"
              >
                <option value="" disabled>{{ $t('penny.connections.selectBotPlaceholder') }}</option>
                <option
                  v-for="bot in availableBots"
                  :key="bot.id"
                  :value="bot"
                >
                  {{ bot.botName }} - {{ getBotTypeDisplayName(bot.botType) }}
                </option>
              </select>
              <Icon icon="mdi:link-variant" class="h-6 w-6 text-green-600 dark:text-green-400" />
            </div>
            
            <button
              id="btn-tour-guide-conn"
              @click="startTour"
              class="inline-flex items-center px-4 py-2 border border-gray-300 dark:border-gray-600 text-gray-700 dark:text-gray-200 bg-white dark:bg-gray-800 rounded-md hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors shadow-sm text-sm font-medium"
            >
              <Icon icon="mdi:help-circle-outline" class="mr-2 text-green-600 dark:text-green-400" />
              {{ $t('penny.guide') || 'Hướng dẫn' }}
            </button>

            <!-- Connection limit badge -->
            <span
              v-if="channelLimitInfo && !channelLimitInfo.isUnlimited"
              class="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-medium"
              :class="connectionLimitReached
                ? 'bg-red-100 text-red-800 dark:bg-red-900 dark:text-red-200'
                : 'bg-blue-100 text-blue-800 dark:bg-blue-900 dark:text-blue-200'"
              :title="$t('penny.connections.channelLimitHint')"
            >
              <Icon icon="mdi:link-variant" class="mr-1" />
              {{ $t('penny.connections.channelUsage', {
                used: channelLimitInfo.currentCount,
                total: channelLimitInfo.totalLimit
              }) }}
            </span>

            <!-- AutoConnect Button -->
            <button
              id="btn-auto-connect-fb"
              v-if="selectedBot && canManageConnections"
              @click="showAutoConnectModal = true"
              :disabled="connectionLimitReached"
              :title="connectionLimitReached ? $t('penny.connections.connectionLimitReached') : ''"
              class="inline-flex items-center px-4 py-2 bg-green-600 text-white text-sm font-medium rounded-md hover:bg-green-700 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
            >
              <Icon icon="mdi:facebook" class="mr-2" />
              {{ $t('penny.connections.autoConnect') }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Stats Cards -->
    <div id="conn-stats-cards" v-if="selectedBot" class="grid grid-cols-1 md:grid-cols-3 gap-6 mb-8">
      <div class="bg-gray-50 dark:bg-gray-700 rounded-lg p-4">
        <div class="flex items-center">
          <div class="flex-shrink-0">
            <Icon icon="mdi:link-variant" class="h-8 w-8 text-blue-600 dark:text-blue-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-500 dark:text-gray-400">
              {{ $t('penny.connections.totalConnections') }}
            </p>
            <p class="text-2xl font-semibold text-gray-900 dark:text-white">
              {{ connections?.length || 0 }}
            </p>
          </div>
        </div>
      </div>

      <div class="bg-gray-50 dark:bg-gray-700 rounded-lg p-4">
        <div class="flex items-center">
          <div class="flex-shrink-0">
            <Icon icon="mdi:check-circle" class="h-8 w-8 text-green-600 dark:text-green-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-500 dark:text-gray-400">
              {{ $t('penny.connections.activeConnections') }}
            </p>
            <p class="text-2xl font-semibold text-gray-900 dark:text-white">
              {{ activeConnections?.length || 0 }}
            </p>
          </div>
        </div>
      </div>

      <div class="bg-gray-50 dark:bg-gray-700 rounded-lg p-4">
        <div class="flex items-center">
          <div class="flex-shrink-0">
            <Icon icon="mdi:heart-pulse" class="h-8 w-8 text-red-600 dark:text-red-400" />
          </div>
          <div class="ml-4">
            <p class="text-sm font-medium text-gray-500 dark:text-gray-400">
              {{ $t('penny.connections.healthyConnections') }}
            </p>
            <p class="text-2xl font-semibold text-gray-900 dark:text-white">
              {{ healthyConnections?.length || 0 }}
            </p>
          </div>
        </div>
      </div>
    </div>

    <section
      v-if="canViewFacebookTokenHealth"
      class="bg-white dark:bg-gray-800 shadow rounded-lg mb-8"
    >
      <div class="px-4 py-5 sm:px-6 flex items-start justify-between gap-4">
        <div>
          <h2 class="text-lg font-medium text-gray-900 dark:text-white">
            {{ $t('penny.connections.tokenHealth.title') }}
          </h2>
          <p class="mt-1 text-sm text-gray-500 dark:text-gray-400">
            {{ $t('penny.connections.tokenHealth.description') }}
          </p>
        </div>
        <button
          type="button"
          class="inline-flex items-center gap-2 px-3 py-2 text-sm border border-gray-300 dark:border-gray-600 rounded-md text-gray-700 dark:text-gray-200 hover:bg-gray-50 dark:hover:bg-gray-700 disabled:opacity-50"
          :disabled="loadingTokenHealth"
          @click="fetchFacebookTokenHealth(tokenHealthPage)"
        >
          <Icon icon="mdi:refresh" :class="{ 'animate-spin': loadingTokenHealth }" />
          {{ $t('penny.connections.tokenHealth.retry') }}
        </button>
      </div>

      <div v-if="loadingTokenHealth" class="px-6 py-6 text-center text-gray-500 dark:text-gray-400">
        <Icon icon="mdi:loading" class="inline animate-spin mr-2" />
        {{ $t('penny.connections.tokenHealth.loading') }}
      </div>
      <div
        v-else-if="tokenHealthError"
        role="alert"
        class="mx-6 mb-6 rounded-md bg-red-50 dark:bg-red-900/30 p-4 text-sm text-red-700 dark:text-red-200"
      >
        <p>{{ tokenHealthError }}</p>
        <button
          type="button"
          class="mt-2 font-medium underline"
          @click="fetchFacebookTokenHealth(tokenHealthPage)"
        >
          {{ $t('penny.connections.tokenHealth.retry') }}
        </button>
      </div>
      <div
        v-else-if="tokenHealthPages.length === 0"
        class="px-6 pb-6 text-sm text-gray-500 dark:text-gray-400"
      >
        {{ $t('penny.connections.tokenHealth.noPages') }}
      </div>
      <div v-else class="overflow-x-auto border-t border-gray-200 dark:border-gray-700">
        <table class="min-w-full divide-y divide-gray-200 dark:divide-gray-700">
          <thead class="bg-gray-50 dark:bg-gray-700/50">
            <tr>
              <th class="px-6 py-3 text-left text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.tokenHealth.pageId') }}
              </th>
              <th class="px-6 py-3 text-left text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.tokenHealth.status') }}
              </th>
              <th class="px-6 py-3 text-left text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.tokenHealth.expiresAt') }}
              </th>
              <th class="px-6 py-3 text-left text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.tokenHealth.updatedAt') }}
              </th>
              <th class="px-6 py-3 text-left text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.tokenHealth.connection') }}
              </th>
              <th v-if="canForceRefreshFacebookToken" class="px-6 py-3 text-right text-xs font-medium uppercase tracking-wide text-gray-500 dark:text-gray-300">
                {{ $t('penny.connections.actions') }}
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray-200 dark:divide-gray-700">
            <tr v-for="page in tokenHealthPages" :key="page.pageId">
              <td class="px-6 py-4 whitespace-nowrap text-sm font-medium text-gray-900 dark:text-white">
                {{ page.pageId }}
              </td>
              <td class="px-6 py-4 whitespace-nowrap">
                <span
                  class="inline-flex rounded-full px-2 py-1 text-xs font-semibold"
                  :class="tokenHealthStatusClass(page.status)"
                >
                  {{ tokenHealthStatusLabel(page.status) }}
                </span>
              </td>
              <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-600 dark:text-gray-300">
                {{ formatDateTime(page.expiresAt, { fallback: $t('penny.connections.tokenHealth.notAvailable') }) }}
              </td>
              <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-600 dark:text-gray-300">
                {{ formatDateTime(page.tokenUpdatedAt, { fallback: $t('penny.connections.tokenHealth.notAvailable') }) }}
              </td>
              <td class="px-6 py-4 whitespace-nowrap text-sm text-gray-600 dark:text-gray-300">
                {{ page.enabled ? $t('penny.connections.tokenHealth.enabled') : $t('penny.connections.tokenHealth.disabled') }}
              </td>
              <td v-if="canForceRefreshFacebookToken" class="px-6 py-4 whitespace-nowrap text-right">
                <button
                  type="button"
                  class="text-sm font-medium text-blue-600 dark:text-blue-400 hover:underline disabled:opacity-50"
                  :disabled="Boolean(refreshingFacebookPageId)"
                  @click="forceRefreshFacebookPageToken(page.pageId)"
                >
                  <Icon
                    v-if="refreshingFacebookPageId === page.pageId"
                    icon="mdi:loading"
                    class="inline animate-spin mr-1"
                  />
                  {{ refreshingFacebookPageId === page.pageId
                    ? $t('penny.connections.tokenHealth.refreshing')
                    : $t('penny.connections.tokenHealth.refresh') }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
        <div class="flex items-center justify-between px-6 py-3">
          <button
            type="button"
            class="text-sm text-gray-600 dark:text-gray-300 disabled:opacity-40"
            :disabled="tokenHealthPage <= 0 || loadingTokenHealth"
            @click="fetchFacebookTokenHealth(tokenHealthPage - 1)"
          >
            {{ $t('penny.connections.tokenHealth.previous') }}
          </button>
          <span class="text-sm text-gray-500 dark:text-gray-400">
            {{ $t('penny.connections.tokenHealth.pageSummary', {
              current: tokenHealthPage + 1,
              total: Math.max(tokenHealthTotalPages, 1)
            }) }}
          </span>
          <button
            type="button"
            class="text-sm text-gray-600 dark:text-gray-300 disabled:opacity-40"
            :disabled="tokenHealthPage + 1 >= tokenHealthTotalPages || loadingTokenHealth"
            @click="fetchFacebookTokenHealth(tokenHealthPage + 1)"
          >
            {{ $t('penny.connections.tokenHealth.next') }}
          </button>
        </div>
      </div>
    </section>

    <!-- No Bot Selected -->
    <div v-if="!selectedBot" class="bg-white dark:bg-gray-800 shadow rounded-lg">
      <div class="px-4 py-8 text-center">
        <Icon icon="mdi:robot-off" class="h-16 w-16 text-gray-400 mx-auto mb-4" />
        <h3 class="text-lg font-medium text-gray-900 dark:text-white mb-2">
          {{ $t('penny.connections.selectBotToView') }}
        </h3>
        <p class="text-gray-500 dark:text-gray-400">
          {{ $t('penny.connections.selectBotDescription') }}
        </p>
      </div>
    </div>

    <!-- Connections List -->
    <div v-else class="bg-white dark:bg-gray-800 shadow rounded-lg">
      <div class="px-4 py-5 sm:px-6">
        <h3 class="text-lg leading-6 font-medium text-gray-900 dark:text-white">
          {{ $t('penny.connections.connectionsList') }}
        </h3>
      </div>
      <div class="border-t border-gray-200 dark:border-gray-700">
        <div v-if="loadingConnections" class="px-4 py-8 text-center">
          <div class="inline-flex items-center">
            <Icon icon="mdi:loading" class="animate-spin h-5 w-5 mr-3" />
            {{ $t('penny.connections.loading') }}
          </div>
        </div>
        
        <div v-else-if="filteredConnections && filteredConnections.length === 0" class="px-4 py-8 text-center">
          <Icon icon="mdi:link-off" class="h-12 w-12 text-gray-400 mx-auto mb-4" />
          <h3 class="text-lg font-medium text-gray-900 dark:text-white mb-2">
            {{ $t('penny.connections.noConnectionsYet') }}
          </h3>
          <p class="text-gray-500 dark:text-gray-400">
            {{ $t('penny.connections.useAutoConnect') }}
          </p>
        </div>

        <div v-else class="divide-y divide-gray-200 dark:divide-gray-700">
          <div
            v-for="connection in filteredConnections"
            :key="connection.id"
            class="px-4 py-4 sm:px-6 hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors"
          >
            <div class="flex items-center justify-between">
              <div class="flex items-center">
                <div class="flex-shrink-0 h-10 w-10">
                  <div class="h-10 w-10 rounded-full bg-blue-100 dark:bg-blue-900 flex items-center justify-center">
                    <Icon :icon="getConnectionIcon(connection.platform)" class="h-6 w-6 text-blue-600 dark:text-blue-400" />
                  </div>
                </div>
                <div class="ml-4">
                  <div class="flex items-center">
                    <h4 class="text-lg font-medium text-gray-900 dark:text-white">
                      {{ connection.name }}
                    </h4>
                    <span
                      :class="[
                        'ml-2 inline-flex px-2 py-1 text-xs font-semibold rounded-full',
                        connection.isActive ? 'bg-green-100 text-green-800 dark:bg-green-800 dark:text-green-100' : 'bg-red-100 text-red-800 dark:bg-red-800 dark:text-red-100'
                      ]"
                    >
                      {{ connection.isActive ? $t('penny.connections.active') : $t('penny.connections.inactive') }}
                    </span>
                    <span class="ml-2 inline-flex items-center px-2 py-1 text-xs font-medium rounded-full bg-gray-100 text-gray-700 dark:bg-gray-700 dark:text-gray-200">
                      <Icon :icon="getConnectionIcon(getConnectionPlatform(connection))" class="h-3 w-3 mr-1" />
                      {{ getPlatformLabel(getConnectionPlatform(connection)) }}
                    </span>
                  </div>
                  <p class="text-sm text-gray-500 dark:text-gray-400">
                    {{ connection.description || $t('penny.connections.noDescriptionAvailable') }}
                  </p>
                  <div class="flex items-center mt-1 space-x-4 text-sm text-gray-500 dark:text-gray-400">
                    <span>
                      <Icon icon="mdi:calendar" class="h-4 w-4 mr-1" />
                      {{ formatDate(connection.createdAt) }}
                    </span>
                    <span v-if="connection.lastUsedAt">
                      <Icon icon="mdi:clock" class="h-4 w-4 mr-1" />
                      {{ formatDateTime(connection.lastUsedAt) }}
                    </span>
                  </div>
                </div>
              </div>
              
              <div class="flex items-center space-x-2">
                <button
                  v-if="canManageConnections"
                  @click="editConnection(connection)"
                  class="text-blue-600 dark:text-blue-400 hover:text-blue-700 dark:hover:text-blue-300 text-sm font-medium"
                >
                  {{ $t('penny.connections.edit') }}
                </button>
                <button
                  v-if="canManageConnections"
                  @click="toggleConnectionStatus(connection)"
                  :class="[
                    'text-sm font-medium',
                    connection.isActive 
                      ? 'text-red-600 dark:text-red-400 hover:text-red-700 dark:hover:text-red-300' 
                      : 'text-green-600 dark:text-green-400 hover:text-green-700 dark:hover:text-green-300'
                  ]"
                >
                  {{ connection.isActive ? $t('penny.connections.disable') : $t('penny.connections.enable') }}
                </button>
                <button
                  v-if="canDeleteConnections"
                  @click="deleteConnection(connection)"
                  class="text-red-600 dark:text-red-400 hover:text-red-700 dark:hover:text-red-300 text-sm font-medium flex items-center gap-1"
                  title="Admin only - Requires admin privileges"
                >
                  <Icon icon="mdi:shield-account" class="h-3 w-3" />
                  {{ $t('penny.connections.delete') }}
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Other Channels (Zalo, Instagram, Web Widget) -->
    <div v-if="selectedBot" class="mt-8">
      <PennyOtherChannels
        :bot="selectedBot"
        :can-manage="canManageConnections"
        @changed="fetchChannelLimitInfo"
      />
    </div>

    <!-- Connection Modal -->
    <PennyConnectionModal
      v-if="showCreateModal || editingConnection"
      :connection="editingConnection"
      :bot="selectedBot"
      @close="closeModal"
      @saved="onConnectionSaved"
    />

    <!-- AutoConnect Modal -->
    <PennyAutoConnectModal
      v-if="showAutoConnectModal"
      :bot="selectedBot"
      @close="closeAutoConnectModal"
      @connected="onAutoConnectCompleted"
    />

    <!-- Delete Connection Confirm Modal -->
    <div v-if="showDeleteConnConfirm" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-xl shadow-2xl p-6 max-w-md w-full mx-4">
        <div class="flex items-center mb-4">
          <div class="p-2 bg-red-100 dark:bg-red-900 rounded-full mr-3">
            <Icon icon="mdi:alert" class="h-6 w-6 text-red-600 dark:text-red-400" />
          </div>
          <h3 class="text-lg font-semibold text-gray-900 dark:text-white">
            {{ $t('penny.connections.deleteConnection') || 'Delete Connection' }}
          </h3>
        </div>
        <p class="text-gray-600 dark:text-gray-400 mb-6">
          {{ $t('penny.connections.deleteConfirm', { name: connToDelete?.name || connToDelete?.connectionName }) || `Delete "${connToDelete?.name || connToDelete?.connectionName}"? Old messages are kept read-only and the connection slot will be freed.` }}
        </p>
        <div class="flex justify-end space-x-3">
          <button @click="cancelDeleteConn" class="px-4 py-2 text-sm font-medium text-gray-700 dark:text-gray-200 bg-white dark:bg-gray-700 border border-gray-300 dark:border-gray-600 rounded-lg hover:bg-gray-50 transition-colors">
            {{ $t('common.cancel') || 'Cancel' }}
          </button>
          <button @click="confirmDeleteConn" class="px-4 py-2 text-sm font-medium text-white bg-red-600 rounded-lg hover:bg-red-700 transition-colors">
            {{ $t('common.delete') || 'Delete' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { computed, ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Icon } from '@iconify/vue'
import { useI18n } from 'vue-i18n'
import { driver } from 'driver.js'
import 'driver.js/dist/driver.css'
import { formatDate, formatDateTime } from '@/utils/dateUtils'
import { pennyConnectionApi } from '@/api/pennyConnectionApi'
import { tenantApi } from '@/api/tenantApi'
import { usePennyConnectionStore } from '@/stores/pennyConnectionStore'
import { usePennyBotStore } from '@/stores/pennyBotStore'
import { useAuthStore } from '@/stores/authStore'
import { useGatewayTenantStore } from '@/stores/tenant/gateway/myTenantStore'
import { useToast } from '@/composables/useToast'
import PennyConnectionModal from './components/PennyConnectionModal.vue'
import PennyAutoConnectModal from './components/PennyAutoConnectModal.vue'
import PennyOtherChannels from './components/PennyOtherChannels.vue'

export default {
  name: 'PennyConnections',
  components: {
    Icon,
    PennyConnectionModal,
    PennyAutoConnectModal,
    PennyOtherChannels
  },
  setup() {
    const { t } = useI18n()
    const toast = useToast()
    const route = useRoute()
    const router = useRouter()
    const pennyConnectionStore = usePennyConnectionStore()
    const pennyBotStore = usePennyBotStore()
    const authStore = useAuthStore()
    const tenantStore = useGatewayTenantStore()

    // Computed
    const canManageConnections = computed(() =>
      ['OWNER', 'EDITOR'].includes(tenantStore.currentTenant?.role)
    )
    const canDeleteConnections = computed(() =>
      tenantStore.currentTenant?.role === 'OWNER'
    )
    const canViewFacebookTokenHealth = computed(() =>
      tenantStore.currentTenant?.role === 'OWNER'
      || authStore.currentUser?.systemRole === 'ADMIN'
    )
    const canForceRefreshFacebookToken = computed(() =>
      authStore.currentUser?.systemRole === 'ADMIN'
    )
    const connections = computed(() => pennyConnectionStore.connections)
    const activeConnections = computed(() => 
      connections.value.filter(conn => conn.isActive)
    )
    const healthyConnections = computed(() => 
      connections.value.filter(conn => conn.isActive && conn.isHealthy)
    )
    const loadingConnections = computed(() => pennyConnectionStore.loadingConnections)
    const updatingConnection = computed(() => pennyConnectionStore.updatingConnection)
    const deletingConnection = computed(() => pennyConnectionStore.deletingConnection)
    const availableBots = computed(() => pennyBotStore.pennyBots)
    const currentBot = computed(() => pennyBotStore.currentBot)
    const currentBotId = computed(() => pennyBotStore.currentBotId)

    // Since we only have Facebook connections, no need for filtering
    const filteredConnections = computed(() => connections.value)

    // Modal states
    const showCreateModal = ref(false)
    const showAutoConnectModal = ref(false)
    const editingConnection = ref(null)
    const selectedBot = ref(null)
    const showDeleteConnConfirm = ref(false)
    const connToDelete = ref(null)
    const tokenHealthPages = ref([])
    const tokenHealthPage = ref(0)
    const tokenHealthTotalPages = ref(0)
    const loadingTokenHealth = ref(false)
    const tokenHealthError = ref('')
    const refreshingFacebookPageId = ref(null)
    const channelLimitInfo = ref(null)
    let tokenHealthRequestId = 0

    const connectionLimitReached = computed(() => {
      if (!channelLimitInfo.value || channelLimitInfo.value.isUnlimited) return false
      return (channelLimitInfo.value.remainingSlots ?? 0) <= 0
    })

    const fetchChannelLimitInfo = async () => {
      try {
        channelLimitInfo.value = await tenantApi.getChannelLimitInfo()
      } catch (error) {
        console.warn('Failed to load channel limit info:', error)
        channelLimitInfo.value = null
      }
    }

    // Methods
    const fetchFacebookTokenHealth = async (page = tokenHealthPage.value) => {
      if (!canViewFacebookTokenHealth.value) return
      const requestId = ++tokenHealthRequestId
      loadingTokenHealth.value = true
      tokenHealthError.value = ''

      try {
        const response = await pennyConnectionApi.getFacebookTokenHealth(page, 20)
        if (requestId !== tokenHealthRequestId) return
        const pageData = response.data
        if (!pageData || !Array.isArray(pageData.content)) {
          throw new Error(t('penny.connections.tokenHealth.loadFailed'))
        }
        tokenHealthPages.value = pageData.content
        tokenHealthPage.value = pageData.page
        tokenHealthTotalPages.value = pageData.totalPages
      } catch (error) {
        if (requestId !== tokenHealthRequestId) return
        tokenHealthError.value = error.localizedMessage
          || error.response?.data?.message
          || error.message
          || t('penny.connections.tokenHealth.loadFailed')
      } finally {
        if (requestId === tokenHealthRequestId) {
          loadingTokenHealth.value = false
        }
      }
    }

    const forceRefreshFacebookPageToken = async (pageId) => {
      if (!canForceRefreshFacebookToken.value || refreshingFacebookPageId.value) return
      refreshingFacebookPageId.value = pageId
      try {
        const response = await pennyConnectionApi.forceRefreshFacebookToken(pageId)
        if (response.data?.success !== true) {
          throw new Error(response.data?.message || t('penny.connections.tokenHealth.refreshFailed'))
        }
        toast.success(t('penny.connections.tokenHealth.refreshSuccess'))
        await fetchFacebookTokenHealth(tokenHealthPage.value)
      } catch (error) {
        toast.error(error, t('penny.connections.tokenHealth.refreshFailed'))
      } finally {
        refreshingFacebookPageId.value = null
      }
    }

    const tokenHealthStatusLabel = (status) => {
      const labels = {
        VALID: 'valid',
        EXPIRING_SOON: 'expiringSoon',
        EXPIRED: 'expired',
        UNKNOWN: 'unknown',
        NOT_FOUND: 'notFound'
      }
      return t(`penny.connections.tokenHealth.${labels[status] || 'unknown'}`)
    }

    const tokenHealthStatusClass = (status) => {
      const classes = {
        VALID: 'bg-green-100 text-green-800 dark:bg-green-800 dark:text-green-100',
        EXPIRING_SOON: 'bg-yellow-100 text-yellow-800 dark:bg-yellow-800 dark:text-yellow-100',
        EXPIRED: 'bg-red-100 text-red-800 dark:bg-red-800 dark:text-red-100',
        UNKNOWN: 'bg-gray-100 text-gray-800 dark:bg-gray-700 dark:text-gray-200',
        NOT_FOUND: 'bg-gray-100 text-gray-800 dark:bg-gray-700 dark:text-gray-200'
      }
      return classes[status] || classes.UNKNOWN
    }

    watch(
      () => [tenantStore.currentTenant?.tenantKey, canViewFacebookTokenHealth.value],
      ([tenantKey, canView]) => {
        tokenHealthRequestId += 1
        tokenHealthPages.value = []
        tokenHealthPage.value = 0
        tokenHealthTotalPages.value = 0
        tokenHealthError.value = ''
        loadingTokenHealth.value = false
        if (tenantKey && canView) {
          fetchFacebookTokenHealth(0)
        }
      },
      { immediate: true }
    )

    const fetchConnections = async () => {
      if (!selectedBot.value) {
        console.warn('No bot selected for fetching connections')
        return
      }
      
      try {
        await pennyConnectionStore.fetchConnections(selectedBot.value.id)
        fetchChannelLimitInfo()
      } catch (error) {
        console.error('Failed to fetch connections:', error)
      }
    }

    const selectBot = (bot) => {
      selectedBot.value = bot
      if (bot) {
        pennyBotStore.setCurrentBotId(bot.id || bot.botId)
        fetchConnections()
      }
    }

    const toggleConnectionStatus = async (connection) => {
      if (!canManageConnections.value) return
      try {
        const isActive = !connection.isActive
        await pennyConnectionStore.toggleConnectionStatus(currentBotId.value, connection.id, { isActive })
        toast.success(isActive ? 'Connection enabled' : 'Connection disabled')
        // Refresh connections to get updated status
        await fetchConnections()
      } catch (error) {
        console.error('Failed to toggle connection status:', error)
        toast.error(error, 'Failed to toggle connection status')
      }
    }

    const editConnection = (connection) => {
      if (!canManageConnections.value) return
      editingConnection.value = { ...connection }
    }

    const deleteConnection = (connection) => {
      if (!canDeleteConnections.value) return
      connToDelete.value = connection
      showDeleteConnConfirm.value = true
    }

    const cancelDeleteConn = () => {
      showDeleteConnConfirm.value = false
      connToDelete.value = null
    }

    const confirmDeleteConn = async () => {
      if (!connToDelete.value) return
      const connection = connToDelete.value
      try {
        await pennyConnectionStore.deleteConnection(currentBotId.value, connection.id)
        toast.success(`Connection "${connection.name || connection.connectionName}" deleted successfully`)
        await fetchConnections()
      } catch (error) {
        console.error('Failed to delete connection:', error)
        if (error.response?.status === 403) {
          toast.error('Admin privileges required to delete connections.')
          return
        }
        toast.error(error, 'Failed to delete connection')
      } finally {
        showDeleteConnConfirm.value = false
        connToDelete.value = null
      }
    }

    const testConnection = async (connection) => {
      try {
        await pennyConnectionStore.testConnection(currentBotId.value, connection.id, {})
        toast.success('Connection test successful!')
      } catch (error) {
        console.error('Connection test failed:', error)
        toast.error(error, 'Connection test failed')
      }
    }

    const closeModal = () => {
      showCreateModal.value = false
      editingConnection.value = null
    }

    const onConnectionSaved = () => {
      closeModal()
      fetchConnections()
    }

    const closeAutoConnectModal = () => {
      showAutoConnectModal.value = false
      // Clear OAuth callback params so modal doesn't reopen on remount
      if (route.query.fbOAuthSession || route.query.fbOAuthError) {
        router.replace({ query: {} })
      }
    }

    const onAutoConnectCompleted = (results) => {
      closeAutoConnectModal()
      fetchConnections()
    }

    const getConnectionIcon = (platform) => {
      const icons = {
        'facebook': 'mdi:facebook',
        'zalo': 'mdi:message-text',
        'website': 'mdi:web',
        'web': 'mdi:web',
        'api': 'mdi:api'
      }
      return icons[platform] || 'mdi:link'
    }

    const getConnectionPlatform = (connection) => {
      const raw = (connection?.platform || connection?.connectionType || '').toString().toLowerCase()
      if (raw.includes('facebook') || raw === 'fb') return 'facebook'
      if (raw.includes('zalo')) return 'zalo'
      if (raw.includes('web') || raw.includes('website') || raw.includes('widget')) return 'web'
      if (raw.includes('api')) return 'api'
      return raw || 'unknown'
    }

    const getPlatformLabel = (platform) => {
      const labels = {
        'facebook': 'Facebook',
        'zalo': 'Zalo',
        'web': 'Web',
        'api': 'API',
        'unknown': 'Other'
      }
      return labels[platform] || platform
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
            element: '#btn-tour-guide-conn',
            popover: {
              title: 'Kết nối Kênh & Social 🌐',
              description: 'Nơi thiết lập tích hợp giữa Penny Bot với Fanpage Facebook, Webhook và các kênh chat.',
              side: 'bottom',
              align: 'end'
            }
          },
          {
            element: '#conn-bot-selector',
            popover: {
              title: 'Chọn Penny Bot 🤖',
              description: 'Lựa chọn Bot để quản lý danh sách kênh liên kết tương ứng.',
              side: 'bottom',
              align: 'start'
            }
          },
          {
            element: '#btn-auto-connect-fb',
            popover: {
              title: 'Tự động Tích hợp Facebook 🚀',
              description: 'Một click để quét và kết nối nhanh các Fanpage thuộc quyền sở hữu của bạn.',
              side: 'bottom',
              align: 'end'
            }
          },
          {
            element: '#conn-stats-cards',
            popover: {
              title: 'Thống kê Trạng thái Kết nối 📊',
              description: 'Theo dõi tổng số kênh, số kênh đang chạy (Active) và chỉ số sức khỏe của kết nối.',
              side: 'bottom',
              align: 'center'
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
        fetchConnections()
      }

      // Resume Facebook OAuth flow: backend redirected back with session id
      if (route.query.fbOAuthSession || route.query.fbOAuthError) {
        showAutoConnectModal.value = true
      }
    })

    return {
      // Store data
      connections,
      activeConnections,
      healthyConnections,
      canManageConnections,
      canDeleteConnections,
      canViewFacebookTokenHealth,
      canForceRefreshFacebookToken,
      loadingConnections,
      updatingConnection,
      deletingConnection,
      availableBots,
      currentBot,
      currentBotId,
      filteredConnections,
      showCreateModal,
      showAutoConnectModal,
      editingConnection,
      selectedBot,
      showDeleteConnConfirm,
      connToDelete,
      tokenHealthPages,
      tokenHealthPage,
      tokenHealthTotalPages,
      loadingTokenHealth,
      tokenHealthError,
      refreshingFacebookPageId,
      channelLimitInfo,
      connectionLimitReached,
      fetchChannelLimitInfo,
      getConnectionPlatform,
      getPlatformLabel,

      // Methods
      fetchConnections,
      fetchFacebookTokenHealth,
      forceRefreshFacebookPageToken,
      tokenHealthStatusLabel,
      tokenHealthStatusClass,
      selectBot,
      toggleConnectionStatus,
      editConnection,
      deleteConnection,
      cancelDeleteConn,
      confirmDeleteConn,
      testConnection,
      closeModal,
      onConnectionSaved,
      closeAutoConnectModal,
      onAutoConnectCompleted,
      getConnectionIcon,
      formatDate,
      formatDateTime,
      getBotTypeDisplayName,
      startTour
    }
  }
}
</script>

<style scoped>
  /* ... */
.penny-connections {
  width: 100%;
  padding: 20px;
}

.connections-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 20px;
  margin-top: 10px;
}

.card-header {
  display: flex;
  align-items: center;
  gap: 15px;
  margin-bottom: 20px;
}

.connection-avatar {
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

.connection-avatar.is-inactive {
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

.connection-name {
  margin: 0 0 4px 0;
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.dark .connection-name {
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
</style>
