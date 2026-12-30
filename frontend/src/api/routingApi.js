import axiosInstance from '@/plugins/axios'
import { createUnwrappingApiClient } from './responseUtils'

const axios = createUnwrappingApiClient(axiosInstance)

const routingApi = {
  // Routing Rules
  async getRoutingRules(params = {}) {
    const response = await axios.get('/routing/rules', { params })
    return response.data
  },

  async getRoutingRuleById(id) {
    const response = await axios.get(`/routing/rules/${id}`)
    return response.data
  },

  async createRoutingRule(data) {
    const response = await axios.post('/routing/rules', data)
    return response.data
  },

  async updateRoutingRule(id, data) {
    const response = await axios.put(`/routing/rules/${id}`, data)
    return response.data
  },

  async deleteRoutingRule(id) {
    const response = await axios.delete(`/routing/rules/${id}`)
    return response.data
  },

  async getRoutingRulesByType(ruleType) {
    const response = await axios.get(`/routing/rules/type/${ruleType}`)
    return response.data
  },

  async getRoutingRulesByTargetType(targetType) {
    const response = await axios.get(`/routing/rules/target/${targetType}`)
    return response.data
  },

  async getDefaultRoutingRule() {
    const response = await axios.get('/routing/rules/default')
    return response.data
  },

  // Escalation Rules
  async getEscalationRules(params = {}) {
    const response = await axios.get('/routing/escalation-rules', { params })
    return response.data
  },

  async getEscalationRuleById(id) {
    const response = await axios.get(`/routing/escalation-rules/${id}`)
    return response.data
  },

  async createEscalationRule(data) {
    const response = await axios.post('/routing/escalation-rules', data)
    return response.data
  },

  async updateEscalationRule(id, data) {
    const response = await axios.put(`/routing/escalation-rules/${id}`, data)
    return response.data
  },

  async deleteEscalationRule(id) {
    const response = await axios.delete(`/routing/escalation-rules/${id}`)
    return response.data
  },

  async getEscalationRulesByTriggerType(triggerType) {
    const response = await axios.get(`/routing/escalation-rules/trigger/${triggerType}`)
    return response.data
  },

  async getEscalationRulesByAction(action) {
    const response = await axios.get(`/routing/escalation-rules/action/${action}`)
    return response.data
  },

  // Supervisor Sessions
  async getSupervisorSessions(params = {}) {
    const response = await axios.get('/routing/supervisor-sessions', { params })
    return response.data
  },

  async getSupervisorSessionById(id) {
    const response = await axios.get(`/routing/supervisor-sessions/${id}`)
    return response.data
  },

  async startSupervisorSession(data) {
    const response = await axios.post('/routing/supervisor-sessions', data)
    return response.data
  },

  async endSupervisorSession(id, data = {}) {
    const response = await axios.put(`/routing/supervisor-sessions/${id}/end`, data)
    return response.data
  },

  async recordIntervention(id) {
    const response = await axios.put(`/routing/supervisor-sessions/${id}/intervention`)
    return response.data
  },

  async sendWhisper(id, content) {
    const response = await axios.post(`/routing/supervisor-sessions/${id}/whisper`, { content })
    return response.data
  },

  async getSupervisorSessionsBySupervisor(supervisorId) {
    const response = await axios.get(`/routing/supervisor-sessions/supervisor/${supervisorId}`)
    return response.data
  },

  async getSupervisorSessionsByConversation(conversationId) {
    const response = await axios.get(`/routing/supervisor-sessions/conversation/${conversationId}`)
    return response.data
  },

  async getActiveSupervisorSessions() {
    const response = await axios.get('/routing/supervisor-sessions/active')
    return response.data
  },

  async getActiveSessionForSupervisorAndConversation(supervisorId, conversationId) {
    const response = await axios.get(`/routing/supervisor-sessions/active/supervisor/${supervisorId}/conversation/${conversationId}`)
    return response.data
  },

  async getActiveSessionCount(supervisorId) {
    const response = await axios.get(`/routing/supervisor-sessions/active/count/${supervisorId}`)
    return response.data
  },

  async deleteSupervisorSession(id) {
    const response = await axios.delete(`/routing/supervisor-sessions/${id}`)
    return response.data
  },

  // Conversation Transfers
  async getTransfers(params = {}) {
    const response = await axios.get('/routing/transfers', { params })
    return response.data
  },

  async getTransferById(id) {
    const response = await axios.get(`/routing/transfers/${id}`)
    return response.data
  },

  async createTransfer(data) {
    const response = await axios.post('/routing/transfers', data)
    return response.data
  },

  async getTransfersByConversation(conversationId) {
    const response = await axios.get(`/routing/transfers/conversation/${conversationId}`)
    return response.data
  },

  async getTransfersByAgent(agentId) {
    const response = await axios.get(`/routing/transfers/agent/${agentId}`)
    return response.data
  },

  async getPendingTransfers() {
    const response = await axios.get('/routing/transfers/pending')
    return response.data
  },

  async acceptTransfer(id) {
    const response = await axios.post(`/routing/transfers/${id}/accept`)
    return response.data
  },

  async rejectTransfer(id, reason) {
    const response = await axios.post(`/routing/transfers/${id}/reject`, { reason })
    return response.data
  },

  async completeTransfer(id) {
    const response = await axios.post(`/routing/transfers/${id}/complete`)
    return response.data
  },

  async cancelTransfer(id) {
    const response = await axios.delete(`/routing/transfers/${id}`)
    return response.data
  },

  async transferConversation(data) {
    const response = await axios.post('/routing/transfers/transfer', data)
    return response.data
  },

  // Agent Workload & Assignment
  async getAgentWorkloads(params = {}) {
    const response = await axios.get('/routing/agent-workloads', { params })
    return response.data
  },

  async getAgentWorkloadById(agentId) {
    const response = await axios.get(`/routing/agent-workloads/${agentId}`)
    return response.data
  },

  async assignConversation(conversationId, conversationContext = {}) {
    // Backend: POST /api/routing/rules/route/{conversationId}
    const response = await axios.post(`/routing/rules/route/${conversationId}`, conversationContext)
    return response.data
  },

  async getRoutingHistory(conversationId) {
    // Backend: GET /api/routing/rules/history/{conversationId}
    const response = await axios.get(`/routing/rules/history/${conversationId}`)
    return response.data
  }
}

export default routingApi
