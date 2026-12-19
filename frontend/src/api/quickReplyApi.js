import axios from '@/plugins/axios'
import { unwrapApiResponse } from './responseUtils'

const requestData = (request) =>
  request.then(response => unwrapApiResponse(response).data)

const quickReplyApi = {
  /**
   * List tất cả templates của bot.
   */
  list(botId) {
    return requestData(axios.get(`/penny/bots/${botId}/templates`))
  },

  /**
   * Tạo template mới. data: { name, description, intent, templateText,
   *   templateType, language, priority, variables, quickReplies,
   *   shortcut, category, scope }
   */
  create(botId, data) {
    return requestData(axios.post(`/penny/bots/${botId}/templates`, data))
  },

  /**
   * Cập nhật template (field null/undefined = giữ nguyên).
   */
  update(botId, templateId, data) {
    return requestData(axios.put(`/penny/bots/${botId}/templates/${templateId}`, data))
  },

  /**
   * Xóa (soft delete) template.
   */
  remove(botId, templateId) {
    return requestData(axios.delete(`/penny/bots/${botId}/templates/${templateId}`))
  },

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
