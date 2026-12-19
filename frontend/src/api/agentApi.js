import api from './api'
import { unwrapApiResponse } from './responseUtils'

export default {
  /**
   * Get all agents for current tenant (paginated)
   */
  getAgents(page = 0, size = 20, sortBy = 'createdAt', sortDir = 'desc') {
    return api.get('/agents', { params: { page, size, sortBy, sortDir } }).then(unwrapApiResponse)
  },

  /**
   * Get active agents for current tenant
   */
  getActiveAgents() {
    return api.get('/agents/active').then(unwrapApiResponse)
  },

  /**
   * Get available agents (online and can accept more conversations)
   */
  getAvailableAgents() {
    return api.get('/agents/available').then(unwrapApiResponse)
  },

  /**
   * Get agent statistics for current tenant
   */
  getAgentStats() {
    return api.get('/agents/stats').then(unwrapApiResponse)
  },

  /**
   * Get agent by ID
   */
  getAgent(id) {
    return api.get(`/agents/${id}`).then(unwrapApiResponse)
  },

  /**
   * Get conversation statistics for a specific agent (OWNER only)
   */
  getAgentConversationStats(id, period = '7d') {
    return api.get(`/agents/${id}/conversation-stats`, { params: { period } }).then(unwrapApiResponse)
  },

  /**
   * Get agent leaderboard (OWNER only)
   */
  getAgentLeaderboard(period = '7d') {
    return api.get('/agents/leaderboard', { params: { period } }).then(unwrapApiResponse)
  },

  /**
   * Update existing agent
   */
  updateAgent(id, agent) {
    return api.put(`/agents/${id}`, agent).then(unwrapApiResponse)
  },

  /**
   * Delete agent
   */
  deleteAgent(id) {
    return api.delete(`/agents/${id}`)
  },

  /**
   * Update agent status
   */
  updateAgentStatus(id, status) {
    return api.patch(`/agents/${id}/status`, { status })
  },

  /**
   * Set agent online
   */
  setAgentOnline(id) {
    return api.post(`/agents/${id}/online`)
  },

  /**
   * Set agent offline
   */
  setAgentOffline(id) {
    return api.post(`/agents/${id}/offline`)
  }
}
