import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const followUpApi = {
  // List follow-ups; optional filters: { customerProfileId, status }
  list(params = {}) {
    return requestData(axios.get('/follow-ups', { params }))
  },

  getById(id) {
    return requestData(axios.get(`/follow-ups/${id}`))
  },

  create(data) {
    return requestData(axios.post('/follow-ups', data))
  },

  update(id, data) {
    return requestData(axios.put(`/follow-ups/${id}`, data))
  },

  complete(id) {
    return requestData(axios.post(`/follow-ups/${id}/complete`))
  },

  cancel(id) {
    return requestData(axios.post(`/follow-ups/${id}/cancel`))
  },

  delete(id) {
    return requestData(axios.delete(`/follow-ups/${id}`))
  },
}

export default followUpApi
