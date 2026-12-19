import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const analyticsApi = {
  // Customer journey timeline
  getCustomerJourney(customerProfileId) {
    return requestData(axios.get(`/analytics/journey/${customerProfileId}`))
  },

  // Funnel
  getFunnel() {
    return requestData(axios.get('/analytics/funnel'))
  },
  listFunnelStages() {
    return requestData(axios.get('/analytics/funnel/stages'))
  },
  createFunnelStage(data) {
    return requestData(axios.post('/analytics/funnel/stages', data))
  },
  updateFunnelStage(id, data) {
    return requestData(axios.put(`/analytics/funnel/stages/${id}`, data))
  },
  deleteFunnelStage(id) {
    return requestData(axios.delete(`/analytics/funnel/stages/${id}`))
  },

  // Custom reports
  listReports() {
    return requestData(axios.get('/reports'))
  },
  createReport(data) {
    return requestData(axios.post('/reports', data))
  },
  updateReport(id, data) {
    return requestData(axios.put(`/reports/${id}`, data))
  },
  deleteReport(id) {
    return requestData(axios.delete(`/reports/${id}`))
  },
  generateReport(id) {
    return requestData(axios.post(`/reports/${id}/generate`))
  },
  getReportResult(id) {
    return requestData(axios.get(`/reports/${id}/result`))
  },

  // Report schedules
  listSchedules() {
    return requestData(axios.get('/reports/schedules'))
  },
  createSchedule(data) {
    return requestData(axios.post('/reports/schedules', data))
  },
  updateSchedule(id, data) {
    return requestData(axios.put(`/reports/schedules/${id}`, data))
  },
  deleteSchedule(id) {
    return requestData(axios.delete(`/reports/schedules/${id}`))
  },
}

export default analyticsApi
