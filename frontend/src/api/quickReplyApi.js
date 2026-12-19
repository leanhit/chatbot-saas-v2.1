import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const quickReplyApi = {
  /**
   * Search quick replies (response templates) cho composer.
   * params: { category, language, scope, q }
   */
  search(botId, params = {}) {
    return requestData(axios.get(`/penny/bots/${botId}/templates/search`, { params }))
  },

  /**
   * Render template với typed variables — không tăng usageCount.
   */
  render(botId, templateId, variables = {}) {
    return requestData(axios.post(`/penny/bots/${botId}/templates/${templateId}/render`, variables))
  },
}

export default quickReplyApi
