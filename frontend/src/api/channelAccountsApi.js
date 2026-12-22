import axiosInstance from '@/plugins/axios'
import { createUnwrappingApiClient } from './responseUtils'

const axios = createUnwrappingApiClient(axiosInstance)

const handleApiError = (error) => {
  throw error
}

export const channelAccountsApi = {
  // Social channel accounts (ZALO, INSTAGRAM)
  listSocialAccounts() {
    return axios.get('/social/accounts').catch(handleApiError)
  },

  createSocialAccount(data) {
    return axios.post('/social/accounts', data).catch(handleApiError)
  },

  revokeSocialAccount(id) {
    return axios.post(`/social/accounts/${id}/revoke`).catch(handleApiError)
  },

  // Web widget connections
  listWebWidgets() {
    return axios.get('/webchat/admin/connections').catch(handleApiError)
  },

  createWebWidget(data) {
    return axios.post('/webchat/admin/connections', data).catch(handleApiError)
  },

  updateWebWidget(id, data) {
    return axios.put(`/webchat/admin/connections/${id}`, data).catch(handleApiError)
  },

  toggleWebWidget(id) {
    return axios.patch(`/webchat/admin/connections/${id}/toggle`).catch(handleApiError)
  },

  deleteWebWidget(id) {
    return axios.delete(`/webchat/admin/connections/${id}`).catch(handleApiError)
  }
}
