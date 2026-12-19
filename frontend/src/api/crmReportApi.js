import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const crmReportApi = {
  overview(from, to) {
    return requestData(axios.get('/crm-reports/overview', { params: { from, to } }))
  },
  leadConversion(from, to) {
    return requestData(axios.get('/crm-reports/lead-conversion', { params: { from, to } }))
  },
  responseTimes(from, to) {
    return requestData(axios.get('/crm-reports/response-times', { params: { from, to } }))
  },
  agentWorkload(from, to) {
    return requestData(axios.get('/crm-reports/agent-workload', { params: { from, to } }))
  },
  /** Download CSV — trả về blob url qua axios responseType blob */
  exportCsv(from, to) {
    return axios.get('/crm-reports/export.csv', {
      params: { from, to },
      responseType: 'blob'
    })
  }
}

export default crmReportApi
