import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const customerTagApi = {
  // List all tags of current tenant
  getTags() {
    return requestData(axios.get('/customer-tags'))
  },

  createTag(data) {
    return requestData(axios.post('/customer-tags', data))
  },

  updateTag(id, data) {
    return requestData(axios.put(`/customer-tags/${id}`, data))
  },

  deleteTag(id) {
    return requestData(axios.delete(`/customer-tags/${id}`))
  },

  // Assign tags to a customer profile: { customerProfileId, tagIds: [] }
  assignTags(data) {
    return requestData(axios.post('/customer-tags/assign', data))
  },

  unassignTags(data) {
    return requestData(axios.post('/customer-tags/unassign', data))
  },

  // Filter customers by tag
  getProfilesByTag(tagId) {
    return requestData(axios.get(`/customer-tags/${tagId}/profiles`))
  },
}

export default customerTagApi
