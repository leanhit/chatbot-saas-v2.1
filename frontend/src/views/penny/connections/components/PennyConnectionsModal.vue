<template>
  <div class="penny-connections-modal-backdrop" @click="closeOnBackdrop">
    <div class="penny-connections-modal" @click.stop>
      <div class="modal-header">
        <div class="header-content">
          <div class="connections-info">
            <Icon icon="mdi:connection" class="h-6 w-6 mr-3" />
            <div>
              <h2 class="modal-title">{{ $t('penny.connections.connectionsManagement') }}</h2>
              <p class="bot-name">{{ bot?.botName }}</p>
            </div>
          </div>
          <div class="header-actions">
            <button
              v-if="canManageConnections"
              @click="createNewConnection"
              class="create-connection-btn"
            >
              <Icon icon="mdi:plus" class="h-4 w-4 mr-2" />
              {{ $t('penny.connections.createConnection') }}
            </button>
            <button @click="$emit('close')" class="close-button">
              <Icon icon="mdi:close" class="h-5 w-5" />
            </button>
          </div>
        </div>
      </div>

      <div class="modal-body">
        <!-- Connections List -->
        <div v-if="loadingConnections" class="loading-connections">
          <div class="animate-pulse">
            <div v-for="i in 3" :key="i" class="connection-skeleton">
              <div class="skeleton-header">
                <div class="skeleton-line long"></div>
                <div class="skeleton-line short"></div>
              </div>
              <div class="skeleton-content">
                <div class="skeleton-line"></div>
                <div class="skeleton-line medium"></div>
              </div>
            </div>
          </div>
        </div>

        <div v-else-if="connections.length === 0" class="no-connections">
          <Icon icon="mdi:connection" class="h-16 w-16 text-gray-400 mb-4" />
          <h3 class="no-connections-title">{{ $t('penny.connections.noConnectionsYet') }}</h3>
          <p class="no-connections-text">{{ $t('penny.connections.createYourFirstConnection') }}</p>
          <button v-if="canManageConnections" @click="createNewConnection" class="create-first-connection-btn">
            <Icon icon="mdi:plus" class="h-5 w-5 mr-2" />
            {{ $t('penny.connections.createYourFirstConnection') }}
          </button>
        </div>

        <div v-else class="connections-list">
          <!-- Statistics Cards -->
          <div class="stats-cards">
            <div class="stat-card">
              <div class="stat-icon">
                <Icon icon="mdi:connection" />
              </div>
              <div class="stat-content">
                <div class="stat-number">{{ connections.length }}</div>
                <div class="stat-label">{{ $t('penny.connections.totalConnections') }}</div>
              </div>
            </div>
            <div class="stat-card">
              <div class="stat-icon active">
                <Icon icon="mdi:check-circle" />
              </div>
              <div class="stat-content">
                <div class="stat-number">{{ activeConnections.length }}</div>
                <div class="stat-label">{{ $t('penny.connections.activeConnections') }}</div>
              </div>
            </div>
            <div class="stat-card">
              <div class="stat-icon healthy">
                <Icon icon="mdi:heart-pulse" />
              </div>
              <div class="stat-content">
                <div class="stat-number">{{ healthyConnections.length }}</div>
                <div class="stat-label">{{ $t('penny.connections.healthyConnections') }}</div>
              </div>
            </div>
          </div>

          <!-- Connections Table -->
          <div class="connections-table">
            <div class="table-header">
              <h3 class="table-title">{{ $t('penny.connections.connectionsList') }}</h3>
              <div class="table-actions">
                <select v-model="filterType" class="filter-select">
                  <option value="">{{ $t('penny.connections.allTypes') }}</option>
                  <option :value="ConnectionType.FACEBOOK">{{ $t('penny.connections.facebookMessenger') }}</option>
                  <option :value="ConnectionType.ZALO">{{ $t('penny.connections.zalo') }}</option>
                  <option :value="ConnectionType.WEBSITE">{{ $t('penny.connections.websiteChat') }}</option>
                  <option :value="ConnectionType.WEBHOOK">{{ $t('penny.connections.webhook') }}</option>
                  <option :value="ConnectionType.API">{{ $t('penny.connections.restApi') }}</option>
                  <option :value="ConnectionType.DATABASE">{{ $t('penny.connections.database') }}</option>
                </select>
                <button @click="refreshConnections" class="refresh-btn">
                  <Icon icon="mdi:refresh" class="h-4 w-4" />
                </button>
              </div>
            </div>

            <div class="table-container">
              <table class="connections-table-content">
                <thead>
                  <tr>
                    <th>{{ $t('penny.connections.name') }}</th>
                    <th>{{ $t('penny.connections.type') }}</th>
                    <th>{{ $t('penny.connections.status') }}</th>
                    <th>{{ $t('penny.connections.health') }}</th>
                    <th>{{ $t('penny.connections.priority') }}</th>
                    <th>{{ $t('penny.connections.lastUsed') }}</th>
                    <th>{{ $t('penny.connections.actions') }}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="connection in filteredConnections"
                    :key="connection.id"
                    :class="{ 'connection-inactive': !connection.isEnabled }"
                  >
                    <td class="connection-name-cell">
                      <div class="connection-name">
                        {{ connection.connectionName || connection.name || connection.botName }}
                      </div>
                      <div class="connection-description" v-if="connection.description">
                        {{ connection.description }}
                      </div>
                    </td>
                    <td>
                      <span class="connection-type-badge" :class="connection.connectionType.toLowerCase()">
                        <Icon :icon="getConnectionIcon(connection.connectionType)" class="h-4 w-4 mr-1" />
                        {{ getConnectionTypeDisplayName(connection.connectionType) }}
                      </span>
                    </td>
                    <td>
                      <div class="status-toggle">
                        <label class="switch">
                          <input
                            type="checkbox"
                            :checked="connection.isEnabled"
                            :disabled="!canManageConnections"
                            @change="toggleConnectionStatus(connection, $event.target.checked)"
                            class="switch-input"
                          />
                          <span class="switch-slider"></span>
                        </label>
                        <span class="status-text" :class="{ active: connection.isEnabled }">
                          {{ connection.isEnabled ? $t('penny.connections.enabled') : $t('penny.connections.disabled') }}
                        </span>
                      </div>
                    </td>
                    <td>
                      <div class="health-indicator">
                        <div
                          class="health-dot"
                          :class="getHealthClass(connection)"
                        ></div>
                        <span class="health-text">{{ getHealthText(connection) }}</span>
                        <span v-if="connection.responseTime" class="response-time">
                          ({{ connection.responseTime }}ms)
                        </span>
                      </div>
                    </td>
                    <td>
                      <div class="priority-indicator">
                        <span class="priority-text">{{ connection.priority ?? '—' }}</span>
                      </div>
                    </td>
                    <td>
                      <div class="last-used-info">
                        <span class="last-used">
                          {{ formatDateTime(connection.lastUsedAt) }}
                        </span>
                        <span v-if="connection.usageCount" class="usage-count">
                          ({{ connection.usageCount }} uses)
                        </span>
                      </div>
                    </td>
                    <td class="actions-cell">
                      <div class="action-buttons">
                        <button
                          @click="viewDetails(connection)"
                          class="action-btn details"
                          :title="$t('penny.connections.viewDetails')"
                        >
                          <Icon icon="mdi:information" class="h-4 w-4" />
                        </button>
                        <button
                          v-if="canViewFacebookTokenHealth"
                          @click="testConnection(connection)"
                          :disabled="testingConnection"
                          class="action-btn test"
                          :title="$t('penny.connections.testConnection')"
                        >
                          <Icon icon="mdi:test-tube" class="h-4 w-4" />
                        </button>
                        <button
                          v-if="canViewFacebookTokenHealth"
                          @click="checkHealth(connection)"
                          :disabled="checkingHealth"
                          class="action-btn health"
                          :title="$t('penny.connections.checkHealth')"
                        >
                          <Icon icon="mdi:heart-pulse" class="h-4 w-4" />
                        </button>
                        <button
                          v-if="canManageConnections"
                          @click="editConnection(connection)"
                          class="action-btn edit"
                          :title="$t('penny.connections.edit')"
                        >
                          <Icon icon="mdi:pencil" class="h-4 w-4" />
                        </button>
                        <button
                          v-if="canDeleteConnections"
                          @click="deleteConnectionConfirm(connection)"
                          class="action-btn delete"
                          :title="$t('penny.connections.deleteConnection')"
                        >
                          <Icon icon="mdi:delete" class="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>

  <!-- Connection Modal -->
  <PennyConnectionModal
    v-if="showConnectionModal"
    :bot="bot"
    :connection="editingConnection"
    @close="showConnectionModal = false"
    @saved="onConnectionSaved"
  />

  <!-- Delete Connection Confirm Modal -->
  <div v-if="showDeleteConfirm" class="fixed inset-0 bg-black bg-opacity-60 flex items-center justify-center z-[2000]">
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
        {{ $t('penny.connections.deleteConfirm', { name: connToDelete?.connectionName || connToDelete?.name || connToDelete?.botName }) || `Are you sure you want to delete "${connToDelete?.connectionName || connToDelete?.name || connToDelete?.botName}"?` }}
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
</template>

<script>
import { ref, computed, onMounted, watch } from 'vue'
import { Icon } from '@iconify/vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/utils/dateUtils'
import { usePennyConnectionStore } from '@/stores/pennyConnectionStore'
import { useToast } from '@/composables/useToast'
import { useAuthStore } from '@/stores/authStore'
import PennyConnectionModal from './PennyConnectionModal.vue'
import {
  ConnectionType,
  ConnectionStatus,
  HealthStatus
} from '@/types/penny'
import { useGatewayTenantStore } from '@/stores/tenant/gateway/myTenantStore'

export default {
  name: 'PennyConnectionsModal',
  components: {
    Icon,
    PennyConnectionModal
  },
  props: {
    bot: {
      type: Object,
      required: true
    }
  },
  emits: ['close', 'createConnection'],
  setup(props, { emit }) {
    const { t } = useI18n()
    const toast = useToast()
    const pennyConnectionStore = usePennyConnectionStore()
    const authStore = useAuthStore()
    const tenantStore = useGatewayTenantStore()

    // State
    const showConnectionModal = ref(false)
    const editingConnection = ref(null)
    const filterType = ref('')
    const testingConnection = ref(false)
    const checkingHealth = ref(false)
    const showDeleteConfirm = ref(false)
    const connToDelete = ref(null)

    // Computed
    const connections = computed(() => pennyConnectionStore.connections)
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
    const loadingConnections = computed(() => pennyConnectionStore.loadingConnections)
    const activeConnections = computed(() => pennyConnectionStore.activeConnections)
    const healthyConnections = computed(() => pennyConnectionStore.healthyConnections)

    const filteredConnections = computed(() => {
      if (!filterType.value) return connections.value
      return connections.value.filter(conn => conn.connectionType === filterType.value)
    })

    // Methods
    const fetchConnections = async () => {
      try {
        await pennyConnectionStore.fetchConnections(props.bot.id)
      } catch (error) {
        console.error('Failed to fetch connections:', error)
      }
    }

    const refreshConnections = () => {
      fetchConnections()
    }

    const createNewConnection = () => {
      if (!canManageConnections.value) return
      emit('createConnection', props.bot)
    }

    const editConnection = (connection) => {
      if (!canManageConnections.value) return
      editingConnection.value = connection
      showConnectionModal.value = true
    }

    const deleteConnectionConfirm = (connection) => {
      if (!canDeleteConnections.value) return
      connToDelete.value = connection
      showDeleteConfirm.value = true
    }

    const cancelDeleteConn = () => {
      showDeleteConfirm.value = false
      connToDelete.value = null
    }

    const confirmDeleteConn = async () => {
      if (!connToDelete.value) return
      await deleteConnection(connToDelete.value)
      showDeleteConfirm.value = false
      connToDelete.value = null
    }

    const deleteConnection = async (connection) => {
      if (!canDeleteConnections.value) return
      try {
        await pennyConnectionStore.deleteConnection(props.bot.id, connection.id)
        toast.success('Connection deleted successfully')
      } catch (error) {
        console.error('Failed to delete connection:', error)
        toast.error(error, 'Failed to delete connection')
      }
    }

    const toggleConnectionStatus = async (connection, isEnabled) => {
      if (!canManageConnections.value) return
      try {
        await pennyConnectionStore.toggleConnectionStatus(props.bot.id, connection.id, { isEnabled })
        toast.success(isEnabled ? 'Connection enabled' : 'Connection disabled')
      } catch (error) {
        console.error('Failed to toggle connection status:', error)
        toast.error(error, 'Failed to update connection status')
      }
    }

    const testConnection = async (connection) => {
      testingConnection.value = true
      try {
        const result = await pennyConnectionStore.testConnection(props.bot.id, connection.id, connection.pageId)

        if (result.status === 'VALID') {
          toast.success(result.message || 'Facebook token is valid', 'Test Succeeded')
        } else if (result.status === 'EXPIRING_SOON' || result.status === 'UNKNOWN') {
          toast.warning(result.message || 'Facebook token status needs attention', 'Token Status')
        } else {
          toast.error(result.message || 'Facebook token is not valid', 'Test Failed')
        }
      } catch (error) {
        console.error('Failed to test connection:', error)
        toast.error(error, 'Failed to test connection')
      } finally {
        testingConnection.value = false
      }
    }

    const checkHealth = async (connection) => {
      checkingHealth.value = true
      try {
        const result = await pennyConnectionStore.fetchConnectionHealth(props.bot.id, connection.id, connection.pageId)
        if (result.status === 'VALID') {
          toast.success(result.message || 'Facebook token is valid')
        } else {
          toast.warning(result.message || 'Facebook token status needs attention')
        }
      } catch (error) {
        console.error('Failed to check connection health:', error)
        toast.error(error, 'Failed to check connection health')
      } finally {
        checkingHealth.value = false
      }
    }

    const getConnectionTypeDisplayName = (type) => {
      const names = {
        [ConnectionType.FACEBOOK]: 'Facebook Messenger',
        [ConnectionType.WEBHOOK]: 'Webhook',
        [ConnectionType.API]: 'REST API',
        [ConnectionType.DATABASE]: 'Database',
        [ConnectionType.ZALO]: 'Zalo',
        [ConnectionType.WEBSITE]: 'Website Chat'
      }
      return names[type] || type
    }

    const getHealthClass = (connection) => {
      const status = connection.healthStatus || (connection.isHealthy ? HealthStatus.HEALTHY : HealthStatus.UNKNOWN)
      switch (status) {
        case HealthStatus.HEALTHY:
          return 'healthy'
        case HealthStatus.WARNING:
          return 'warning'
        case HealthStatus.ERROR:
          return 'error'
        case HealthStatus.UNKNOWN:
          return 'unknown'
        default:
          return 'unknown'
      }
    }

    const getHealthText = (connection) => {
      const status = connection.healthStatus || (connection.isHealthy ? HealthStatus.HEALTHY : HealthStatus.UNKNOWN)
      switch (status) {
        case HealthStatus.HEALTHY:
          return t('Healthy')
        case HealthStatus.WARNING:
          return t('Warning')
        case HealthStatus.ERROR:
          return t('Error')
        case HealthStatus.UNKNOWN:
          return t('Unknown')
        default:
          return t('Unknown')
      }
    }

    const getConnectionIcon = (type) => {
      const icons = {
        [ConnectionType.FACEBOOK]: 'mdi:facebook',
        [ConnectionType.ZALO]: 'mdi:message-text',
        [ConnectionType.WEBSITE]: 'mdi:web',
        [ConnectionType.WEBHOOK]: 'mdi:webhook',
        [ConnectionType.API]: 'mdi:api',
        [ConnectionType.DATABASE]: 'mdi:database'
      };
      return icons[type] || 'mdi:connection';
    }

    const viewDetails = (connection) => {
      // Show connection details modal or expand details
      
      // TODO: Implement details view
    }

    const closeOnBackdrop = (event) => {
      if (event.target === event.currentTarget) {
        emit('close')
      }
    }

    const onConnectionSaved = () => {
      showConnectionModal.value = false
      editingConnection.value = null
      fetchConnections() // Refresh connections list
    }

    // Lifecycle
    onMounted(() => {
      fetchConnections()
    })

    return {
      // State
      showConnectionModal,
      editingConnection,
      filterType,
      testingConnection,
      checkingHealth,
      showDeleteConfirm,
      connToDelete,

      // Computed
      connections,
      loadingConnections,
      activeConnections,
      healthyConnections,
      canManageConnections,
      canDeleteConnections,
      canViewFacebookTokenHealth,
      filteredConnections,

      // Methods
      fetchConnections,
      refreshConnections,
      createNewConnection,
      editConnection,
      deleteConnectionConfirm,
      cancelDeleteConn,
      confirmDeleteConn,
      deleteConnection,
      toggleConnectionStatus,
      testConnection,
      checkHealth,
      getConnectionTypeDisplayName,
      getConnectionIcon,
      getHealthClass,
      getHealthText,
      viewDetails,
      formatDateTime,
      closeOnBackdrop,
      onConnectionSaved
    }
  }
}
</script>

<style scoped>
.penny-connections-modal-backdrop {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  z-index: 1000;
  padding: 40px 20px 20px;
}

.penny-connections-modal {
  background: white;
  border-radius: 16px;
  box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.1), 0 10px 10px -5px rgba(0, 0, 0, 0.04);
  max-width: 1200px;
  width: 100%;
  max-height: 90vh;
  overflow-y: auto;
  margin-top: 20px;
}

.dark .penny-connections-modal {
  background: #1f2937;
}

.modal-header {
  padding: 24px;
  border-bottom: 1px solid #e5e7eb;
}

.dark .modal-header {
  border-bottom-color: #374151;
}

.header-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.connections-info {
  display: flex;
  align-items: center;
  flex: 1;
}

.modal-title {
  margin: 0 0 4px 0;
  font-size: 20px;
  font-weight: 600;
  color: #1f2937;
}

.dark .modal-title {
  color: white;
}

.bot-name {
  margin: 0;
  font-size: 14px;
  color: #6b7280;
}

.dark .bot-name {
  color: #9ca3af;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.create-connection-btn {
  padding: 8px 16px;
  background: #3b82f6;
  color: white;
  border: none;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
}

.create-connection-btn:hover {
  background: #2563eb;
}

.close-button {
  background: none;
  border: none;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
  color: #6b7280;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.close-button:hover {
  background-color: #f3f4f6;
  color: #1f2937;
}

.dark .close-button {
  color: #9ca3af;
}

.dark .close-button:hover {
  background-color: #374151;
  color: white;
}

.modal-body {
  padding: 24px;
}

.loading-connections {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.connection-skeleton {
  padding: 16px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}

.skeleton-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 12px;
}

.skeleton-line {
  height: 16px;
  background: #e5e7eb;
  border-radius: 4px;
  animation: pulse 2s cubic-bezier(0.4, 0, 0.6, 1) infinite;
}

.skeleton-line.long {
  width: 60%;
}

.skeleton-line.short {
  width: 30%;
}

.skeleton-line.medium {
  width: 80%;
}

.skeleton-content {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

@keyframes pulse {
  0%, 100% {
    opacity: 1;
  }
  50% {
    opacity: 0.5;
  }
}

@keyframes spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

.animate-spin {
  animation: spin 1s linear infinite;
}

.no-connections {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 20px;
  text-align: center;
}

.no-connections-title {
  margin: 16px 0 8px 0;
  font-size: 18px;
  font-weight: 600;
  color: #374151;
}

.dark .no-connections-title {
  color: #d1d5db;
}

.no-connections-text {
  margin: 0 0 24px 0;
  color: #6b7280;
}

.dark .no-connections-text {
  color: #9ca3af;
}

.create-first-connection-btn {
  padding: 12px 24px;
  background: #3b82f6;
  color: white;
  border: none;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
}

.create-first-connection-btn:hover {
  background: #2563eb;
}

.connections-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.stats-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 16px;
  margin-bottom: 24px;
}

.stat-card {
  display: flex;
  align-items: center;
  padding: 16px;
  background: #f9fafb;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}

.dark .stat-card {
  background: #374151;
  border-color: #4b5563;
}

.stat-icon {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #3b82f6;
  color: white;
  margin-right: 12px;
}

.stat-icon.active {
  background: #10b981;
}

.stat-icon.healthy {
  background: #ef4444;
}

.stat-content {
  flex: 1;
}

.stat-number {
  font-size: 20px;
  font-weight: 600;
  color: #1f2937;
}

.dark .stat-number {
  color: white;
}

.stat-label {
  font-size: 12px;
  color: #6b7280;
}

.dark .stat-label {
  color: #9ca3af;
}

.connections-table {
  background: white;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  overflow: hidden;
}

.dark .connections-table {
  background: #1f2937;
  border-color: #374151;
}

.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid #e5e7eb;
}

.dark .table-header {
  border-bottom-color: #374151;
}

.table-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
}

.dark .table-title {
  color: white;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.filter-select {
  padding: 6px 12px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 14px;
  background: white;
  color: #1f2937;
}

.dark .filter-select {
  background: #374151;
  border-color: #4b5563;
  color: white;
}

.refresh-btn {
  padding: 8px;
  background: none;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  cursor: pointer;
  color: #6b7280;
  transition: all 0.2s;
}

.refresh-btn:hover {
  background: #f3f4f6;
  color: #1f2937;
}

.dark .refresh-btn {
  border-color: #4b5563;
  color: #9ca3af;
}

.dark .refresh-btn:hover {
  background: #374151;
  color: white;
}

.table-container {
  overflow-x: auto;
}

.connections-table-content {
  width: 100%;
  border-collapse: collapse;
}

.connections-table-content th {
  padding: 12px 16px;
  text-align: left;
  font-weight: 600;
  color: #374151;
  border-bottom: 1px solid #e5e7eb;
  font-size: 14px;
}

.dark .connections-table-content th {
  color: #d1d5db;
  border-bottom-color: #374151;
}

.connections-table-content td {
  padding: 12px 16px;
  border-bottom: 1px solid #e5e7eb;
  font-size: 14px;
  vertical-align: middle;
}

.dark .connections-table-content td {
  border-bottom-color: #374151;
  color: #d1d5db;
}

.connection-inactive {
  opacity: 0.6;
}

.connection-name-cell {
  max-width: 200px;
}

.connection-name {
  font-weight: 500;
  color: #1f2937;
  margin-bottom: 4px;
}

.dark .connection-name {
  color: white;
}

.connection-description {
  font-size: 12px;
  color: #6b7280;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dark .connection-description {
  color: #9ca3af;
}

.connection-type-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 8px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 500;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.connection-type-badge.facebook {
  background-color: #1877f2;
  color: white;
}

.connection-type-badge.zalo {
  background-color: #0084ff;
  color: white;
}

.connection-type-badge.website {
  background-color: #6366f1;
  color: white;
}

.connection-type-badge.webhook {
  background-color: #8b5cf6;
  color: white;
}

.connection-type-badge.api {
  background-color: #06b6d4;
  color: white;
}

.connection-type-badge.database {
  background-color: #10b981;
  color: white;
}

.health-indicator {
  display: flex;
  align-items: center;
  gap: 6px;
}

.health-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  animation: pulse 2s infinite;
}

.health-dot.healthy {
  background-color: #10b981;
}

.health-dot.warning {
  background-color: #f59e0b;
}

.health-dot.error {
  background-color: #ef4444;
}

.health-dot.unknown {
  background-color: #6b7280;
}

.health-text {
  font-size: 12px;
  font-weight: 500;
  color: #374151;
}

.dark .health-text {
  color: #d1d5db;
}

.response-time {
  font-size: 11px;
  color: #6b7280;
  font-weight: 400;
}

.dark .response-time {
  color: #9ca3af;
}

.priority-indicator {
  display: flex;
  align-items: center;
  gap: 6px;
}

.priority-badge {
  display: inline-block;
  padding: 2px 6px;
  border-radius: 8px;
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
}

.priority-badge.high {
  background-color: #dc2626;
  color: white;
}

.priority-badge.medium {
  background-color: #f59e0b;
  color: white;
}

.priority-badge.low {
  background-color: #6b7280;
  color: white;
}

.priority-text {
  font-size: 11px;
  color: #6b7280;
  font-weight: 400;
}

.dark .priority-text {
  color: #9ca3af;
}

.last-used-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.last-used {
  font-size: 12px;
  color: #374151;
  font-weight: 500;
}

.dark .last-used {
  color: #d1d5db;
}

.usage-count {
  font-size: 11px;
  color: #6b7280;
  font-weight: 400;
}

.dark .usage-count {
  color: #9ca3af;
}

.actions-cell {
  padding: 8px 16px;
}

.action-buttons {
  display: flex;
  gap: 4px;
}

.action-btn {
  padding: 6px;
  background: none;
  border: 1px solid #d1d5db;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
}

.action-btn:hover {
  background: #f3f4f6;
}

.dark .action-btn {
  border-color: #4b5563;
  color: #9ca3af;
}

.dark .action-btn:hover {
  background: #374151;
}

.action-btn.test:hover {
  border-color: #3b82f6;
  color: #3b82f6;
}

.action-btn.health:hover {
  border-color: #10b981;
  color: #10b981;
}

.action-btn.edit:hover {
  border-color: #f59e0b;
  color: #f59e0b;
}

.action-btn.delete:hover {
  border-color: #ef4444;
  color: #ef4444;
}

.action-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
