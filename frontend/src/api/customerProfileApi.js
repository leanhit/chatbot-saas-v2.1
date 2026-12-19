import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const customerProfileApi = {
  // Get all customer profiles with filters
  getCustomerProfiles(params = {}) {
    return requestData(axios.get('/customer/profiles', { params }))
  },

  // Get customer profile by ID
  getCustomerProfileById(id) {
    return requestData(axios.get(`/customer/profiles/${id}`))
  },

  // Create customer profile
  createCustomerProfile(data) {
    return requestData(axios.post('/customer/profiles', data))
  },

  // Update customer profile
  updateCustomerProfile(id, data) {
    return requestData(axios.put(`/customer/profiles/${id}`, data))
  },

  updateCustomerStage(id, data) {
    return requestData(axios.patch(`/customer/profiles/${id}/stage`, data))
  },

  // Delete customer profile
  deleteCustomerProfile(id) {
    return requestData(axios.delete(`/customer/profiles/${id}`))
  },

  // Update customer conversation statistics
  updateCustomerStats(id, data) {
    return axios.post(`/customer/profiles/${id}/stats`, data)
  },

  // Get customer profiles by status
  getCustomerProfilesByStatus(status) {
    return requestData(axios.get('/customer/profiles', { params: { status } }))
  },

  // Get customer profiles by tier
  getCustomerProfilesByTier(tier) {
    return requestData(axios.get('/customer/profiles', { params: { tier } }))
  },
  // Phase 4: customer timeline
  getCustomerTimeline(id) {
    return requestData(axios.get(`/customer/profiles/${id}/timeline`))
  },

  // Phase 4: customer notes
  getCustomerNotes(id) {
    return requestData(axios.get(`/customer/profiles/${id}/notes`))
  },

  createCustomerNote(id, data) {
    return requestData(axios.post(`/customer/profiles/${id}/notes`, data))
  },

  deleteCustomerNote(noteId) {
    return requestData(axios.delete(`/customer/profiles/notes/${noteId}`))
  },

  // Phase 4: tier recalculation
  recalculateTier(id, force = false) {
    return requestData(axios.post(`/customer/profiles/${id}/recalculate-tier`, null, { params: { force } }))
  },

  // GDPR: anonymize customer PII (right to erasure)
  anonymizeCustomerProfile(id) {
    return requestData(axios.post(`/customer/profiles/${id}/anonymize`))
  },

  // GDPR: export all customer data (right of access)
  exportCustomerData(id) {
    return requestData(axios.get(`/customer/profiles/${id}/export`))
  },

  // Epic 2.6: bulk import/export
  importPreview(file) {
    const fd = new FormData()
    fd.append('file', file)
    return requestData(axios.post('/customer/import/preview', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    }))
  },

  importExecute(file) {
    const fd = new FormData()
    fd.append('file', file)
    return requestData(axios.post('/customer/import/execute', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    }))
  },

  exportCsv() {
    return axios.get('/customer/profiles/export.csv', { responseType: 'blob' })
  },
}

export default customerProfileApi
