import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const feedbackApi = {
  // Get all feedback with filters
  getFeedback(params = {}) {
    return requestData(axios.get('/customer/feedback', { params }))
  },

  // Get feedback by ID
  getFeedbackById(id) {
    return requestData(axios.get(`/customer/feedback/${id}`))
  },

  // Create feedback
  createFeedback(data) {
    return requestData(axios.post('/customer/feedback', data))
  },

  // Update feedback
  updateFeedback(id, data) {
    return requestData(axios.put(`/customer/feedback/${id}`, data))
  },

  // Delete feedback
  deleteFeedback(id) {
    return requestData(axios.delete(`/customer/feedback/${id}`))
  },

  // Get feedback by customer profile ID
  getFeedbackByCustomerProfileId(customerProfileId) {
    return requestData(axios.get('/customer/feedback', { params: { customerProfileId } }))
  },

  // Get feedback by conversation ID
  getFeedbackByConversationId(conversationId) {
    return requestData(axios.get('/customer/feedback', { params: { conversationId } }))
  },

  // Get feedback by status
  getFeedbackByStatus(status) {
    return requestData(axios.get('/customer/feedback', { params: { status } }))
  },

  // Get feedback by type
  getFeedbackByType(type) {
    return requestData(axios.get('/customer/feedback', { params: { type } }))
  },

  // Get recent feedback
  getRecentFeedback(limit = 10) {
    return requestData(axios.get('/customer/feedback/recent', { params: { limit } }))
  },

  // Get feedback by date range
  getFeedbackByDateRange(startDate, endDate) {
    return requestData(axios.get('/customer/feedback', {
      params: { startDate, endDate }
    }))
  }
}

export default feedbackApi
