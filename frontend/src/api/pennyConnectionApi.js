import axiosInstance from '@/plugins/axios'
import { createUnwrappingApiClient } from './responseUtils'

const axios = createUnwrappingApiClient(axiosInstance)

const handleApiError = (error) => {
  throw error
}

const isValidBotId = (botId) => {
  if (!botId) return false;
  if (typeof botId === 'string' && (botId === 'undefined' || botId === 'null' || botId.trim() === '')) return false;
  return true;
};

const getFacebookTokenStatus = (pageId) => {
  if (!pageId) return Promise.reject(new Error('Page ID is required to check Facebook token status'))
  return axios.get(`/facebook/tokens/status/${encodeURIComponent(pageId)}`).catch(handleApiError)
}

const getFacebookTokenHealth = (page = 0, size = 20) => {
  return axios.get('/facebook/tokens/status', { params: { page, size } }).catch(handleApiError)
}

const forceRefreshFacebookToken = (pageId) => {
  if (!pageId) return Promise.reject(new Error('Page ID is required to refresh Facebook token'))
  return axios.post(`/facebook/tokens/refresh/${encodeURIComponent(pageId)}`).catch(handleApiError)
}

export const pennyConnectionApi = {
  // Get all connections for a bot
  getConnections(botId) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    return axios.get(`/connection/facebook/bot/${botId}/list`).catch(handleApiError)
  },

  // Get connections by type
  getConnectionsByType(botId, connectionType) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    if (connectionType === 'facebook') {
      return axios.get(`/connection/facebook/bot/${botId}/list`).catch(handleApiError)
    }
    return axios.get(`/penny/bots/${botId}/connections/by-type/${connectionType}`).catch(handleApiError)
  },

  // Create new connection (Facebook style - matches backend DTO)
  createConnection(botId, connectionData) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    // For Facebook connections, use the existing Facebook connection API
    if (connectionData.connectionType === 'FACEBOOK') {
      const fbData = {
        botId: botId,
        botName: connectionData.connectionName || connectionData.botName,
        pageId: connectionData.pageId,
        fanpageUrl: connectionData.fanpageUrl,
        isEnabled: connectionData.isEnabled !== undefined ? connectionData.isEnabled : true
      }
      return axios.post(`/connection/facebook`, fbData).catch(handleApiError)
    }
    
    // For other connection types, use generic structure
    return axios.post(`/penny/bots/${botId}/connections`, connectionData).catch(handleApiError)
  },

  // Update existing connection
  updateConnection(botId, connectionId, connectionData) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    // For Facebook connections, use the existing Facebook connection API
    if (connectionData.connectionType === 'FACEBOOK') {
      const fbData = {
        botId: botId,
        botName: connectionData.connectionName || connectionData.botName,
        pageId: connectionData.pageId,
        fanpageUrl: connectionData.fanpageUrl,
        isEnabled: connectionData.isEnabled !== undefined ? connectionData.isEnabled : true,
        isActive: connectionData.isActive
      }
      return axios.put(`/connection/facebook/${connectionId}`, fbData).catch(handleApiError)
    }
    
    // For other connection types, use generic structure
    return axios.put(`/penny/bots/${botId}/connections/${connectionId}`, connectionData).catch(handleApiError)
  },

  // Delete connection
  deleteConnection(botId, connectionId) {
    return axios.delete(`/connection/facebook/${connectionId}`).catch(handleApiError)
  },

  // Test connection
  testConnection(botId, connectionId, pageId) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    return getFacebookTokenStatus(pageId)
  },

  // Get connection statistics
  getConnectionStatistics(botId) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    return axios.get(`/penny/bots/${botId}/connections/statistics`).catch(handleApiError)
  },

  // Toggle connection status
  toggleConnectionStatus(botId, connectionId, status) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    return axios.put(`/connection/facebook/${connectionId}`, status).catch(handleApiError)
  },

  // Get connection health status
  getConnectionHealth(botId, connectionId, pageId) {
    if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
    return getFacebookTokenStatus(pageId)
  },

  getFacebookTokenStatus(pageId) {
    return getFacebookTokenStatus(pageId)
  },

  getFacebookTokenHealth(page, size) {
    return getFacebookTokenHealth(page, size)
  },

  forceRefreshFacebookToken(pageId) {
    return forceRefreshFacebookToken(pageId)
  },

  // List Facebook pages for a user access token (server-side proxy — token never in URL)
  listFacebookPages(userAccessToken) {
    return axios.post(`/connection/facebook/auto-connect/pages`, { userAccessToken }).catch(handleApiError)
  },

  // Auto-connect Facebook pages
  autoConnectFacebook: (payload) => {
    return axios.post(`/connection/facebook/auto-connect/auto`, payload).catch(handleApiError)
  },

  // Auto-connect selected Facebook pages (client-side selection)
  autoConnectFacebookClient: (payload) => {
    return axios.post(`/connection/facebook/auto-connect/client`, payload).catch(handleApiError)
  }
}
