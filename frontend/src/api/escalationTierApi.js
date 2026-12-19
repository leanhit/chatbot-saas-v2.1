import api from './api'
import { unwrapApiResponse } from './responseUtils'

const request = (call) => call.then(unwrapApiResponse)

export default {
  /**
   * Get all escalation tiers for current tenant
   */
  getEscalationTiers() {
    return request(api.get('/escalation-tiers'))
  },

  /**
   * Get escalation tier by level
   */
  getEscalationTierByLevel(level) {
    return request(api.get(`/escalation-tiers/level/${level}`))
  },

  /**
   * Create a new escalation tier
   */
  createEscalationTier(tier) {
    return request(api.post('/escalation-tiers', tier))
  },

  /**
   * Update an existing escalation tier
   */
  updateEscalationTier(id, tier) {
    return request(api.put(`/escalation-tiers/${id}`, tier))
  },

  /**
   * Delete an escalation tier
   */
  deleteEscalationTier(id) {
    return request(api.delete(`/escalation-tiers/${id}`))
  },

  /**
   * Create default escalation tiers for current tenant
   */
  createDefaultEscalationTiers() {
    return request(api.post('/escalation-tiers/defaults'))
  }
}
