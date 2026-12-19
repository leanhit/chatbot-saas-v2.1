import api from './api'
import { unwrapApiResponse } from './responseUtils'

const request = (call) => call.then(unwrapApiResponse)

export default {
  /**
   * Get all routing rules for current tenant
   */
  getRoutingRules() {
    return request(api.get('/routing-rules'))
  },

  /**
   * Get active routing rules for current tenant
   */
  getActiveRoutingRules() {
    return request(api.get('/routing-rules/active'))
  },

  /**
   * Create a new routing rule
   */
  createRoutingRule(rule) {
    return request(api.post('/routing-rules', rule))
  },

  /**
   * Update an existing routing rule
   */
  updateRoutingRule(id, rule) {
    return request(api.put(`/routing-rules/${id}`, rule))
  },

  /**
   * Delete a routing rule
   */
  deleteRoutingRule(id) {
    return request(api.delete(`/routing-rules/${id}`))
  },

  /**
   * Create default routing rules for current tenant
   */
  createDefaultRoutingRules() {
    return request(api.post('/routing-rules/defaults'))
  }
}
