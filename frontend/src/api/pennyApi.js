import axiosInstance from '@/plugins/axios';
import router from '@/router';
import { createUnwrappingApiClient } from './responseUtils'
import {
  PennyBotDto,
  PennyBotResponse,
  MiddlewareRequest,
  MiddlewareResponse
} from '@/types/penny';

const handleApiError = (error) => {
    throw error;
};

const axios = createUnwrappingApiClient(axiosInstance)

// Helper kiem tra botId hop le
const isValidBotId = (botId) => {
    if (!botId) return false;
    const idStr = typeof botId === 'object' ? (botId.id || botId.botId || '') : String(botId);
    if (!idStr || idStr === 'undefined' || idStr === 'null' || idStr.trim() === '') return false;
    // Validate standard UUID format (8-4-4-4-12 hex chars)
    const uuidRegex = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;
    return uuidRegex.test(idStr.trim());
};

export const pennyApi = {
    // ========================================
    // Social channel account foundation (Epic 3.5)
    // ========================================
    listSocialAccounts() {
        return axios.get('/social/accounts').catch(handleApiError);
    },
    createSocialAccount(data) {
        return axios.post('/social/accounts', data).catch(handleApiError);
    },
    rotateSocialAccount(id, data) {
        return axios.post(`/social/accounts/${id}/rotate`, data).catch(handleApiError);
    },
    revokeSocialAccount(id) {
        return axios.post(`/social/accounts/${id}/revoke`).catch(handleApiError);
    },
    /**
     * Lấy danh sách tất cả các Penny bots của người dùng hiện tại
     */
    getMyPennyBots() {
        return axios.get('/penny/bots')
            .then(response => {
                // Convert API responses to DTOs
                response.data = response.data.map(bot => new PennyBotDto(bot));
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Lấy thông tin chi tiết của một Penny bot theo ID
     */
    getPennyBotById(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.getPennyBotById called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}`)
            .then(response => {
                // Convert API response to DTO
                response.data = new PennyBotDto(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Tạo một Penny bot mới
     */
    createPennyBot(botData) {
        return axios.post('/penny/bots', botData)
            .then(response => {
                // Convert API response to DTO
                response.data = new PennyBotDto(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Cập nhật thông tin Penny bot
     */
    updatePennyBot(botId, botData) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.put(`/penny/bots/${botId}`, botData)
            .then(response => {
                // Convert API response to DTO
                response.data = new PennyBotDto(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Xóa một Penny bot
     */
    deletePennyBot(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.delete(`/penny/bots/${botId}`)
            .catch(handleApiError);
    },

    /**
     * Toggle trạng thái Penny bot (active/inactive)
     */
    togglePennyBotStatus(botId, enabled) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.put(`/penny/bots/${botId}/toggle`, null, {
            params: { enabled }
        })
            .then(response => {
                // Convert API response to DTO
                response.data = new PennyBotDto(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Lấy health status của Penny bot
     */
    getPennyBotHealth(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/health`)
            .catch(handleApiError);
    },

    /**
     * Lấy analytics của Penny bot
     */
    getPennyBotAnalytics(botId, timeRange = '7days') {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/analytics`, {
            params: { timeRange }
        })
            .catch(handleApiError);
    },

    /**
     * Chat với Penny bot (cần authentication)
     */
    chatWithPennyBot(botId, message, isTestMode = false) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        // Backend expects simple Map<String, String> with message and testMode
        const request = {
            message: message,
            testMode: isTestMode ? 'true' : 'false'
        };
        
        return axios.post(`/penny/bots/${botId}/chat`, request)
            .then(response => {
                // Return response directly as is
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Chat với Penny bot (public, không cần authentication)
     */
    chatWithPennyBotPublic(botId, message, apiKey) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        // Create middleware request
        const middlewareRequest = new MiddlewareRequest({
            userId: 'public-user',
            platform: 'web',
            message: message,
            botId: botId
        });
        
        return axios.post(`/penny/bots/${botId}/chat/public`, middlewareRequest.toApiRequest(), {
            headers: {
                'X-Public-API-Key': apiKey
            }
        })
            .then(response => {
                // Convert API response to DTO
                response.data = new MiddlewareResponse(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    /**
     * Auto-create Penny bot cho Facebook connection
     */
    autoCreatePennyBot(pageId) {
        return axios.post('/penny/bots/auto', { pageId })
            .then(response => {
                // Convert API response to DTO
                response.data = new PennyBotResponse(response.data);
                return response;
            })
            .catch(handleApiError);
    },

    // ========================================
    // Knowledge Base API
    // ========================================

    /**
     * Get all knowledge articles for a bot (paginated)
     */
    getKnowledgeArticles(botId, page = 0, size = 20, sortBy = 'updatedAt', sortDir = 'desc') {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.getKnowledgeArticles called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/kb/articles`, {
            params: { page, size, sortBy, sortDir }
        }).catch(handleApiError);
    },

    /**
     * Get a specific knowledge article
     */
    getKnowledgeArticle(botId, articleId) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/kb/articles/${articleId}`)
            .catch(handleApiError);
    },

    /**
     * Create a new knowledge article
     */
    createKnowledgeArticle(botId, articleData) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/kb/articles`, articleData)
            .catch(handleApiError);
    },

    /**
     * Update a knowledge article
     */
    updateKnowledgeArticle(botId, articleId, articleData) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.put(`/penny/bots/${botId}/kb/articles/${articleId}`, articleData)
            .catch(handleApiError);
    },

    /**
     * Delete a knowledge article
     */
    deleteKnowledgeArticle(botId, articleId) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.delete(`/penny/bots/${botId}/kb/articles/${articleId}`)
            .catch(handleApiError);
    },

    /**
     * Import multiple knowledge articles in bulk
     */
    importKnowledgeArticles(botId, articles) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/kb/import`, articles)
            .catch(handleApiError);
    },

    /**
     * Re-generate embedding for an article
     */
    reembedKnowledgeArticle(botId, articleId) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/kb/articles/${articleId}/reembed`)
            .catch(handleApiError);
    },

    /**
     * Test knowledge base search
     */
    testKnowledgeBaseSearch(botId, query) {
        if (!isValidBotId(botId)) {
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/kb/search`, {
            params: { q: query }
        }).catch(handleApiError);
    },

    /**
     * Get knowledge base statistics
     */
    getKnowledgeBaseStats(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.getKnowledgeBaseStats called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/kb/stats`)
            .catch(handleApiError);
    },

    // ========================================
    // Metrics API
    // ========================================

    /**
     * Get system metrics
     */
    getSystemMetrics() {
        return axios.get('/penny/admin/metrics')
            .catch(handleApiError);
    },

    /**
     * Get metrics for a specific bot
     */
    getBotMetrics(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/admin/metrics/bot/${botId}`)
            .catch(handleApiError);
    },

    /**
     * Get provider health metrics
     */
    getProviderMetrics() {
        return axios.get('/penny/admin/metrics/providers')
            .catch(handleApiError);
    },

    /**
     * Get knowledge base metrics
     */
    getKnowledgeBaseMetrics() {
        return axios.get('/penny/admin/metrics/knowledge-base')
            .catch(handleApiError);
    },

    // ========================================
    // Escalation Tickets API
    // ========================================

    /**
     * Get all escalation tickets for a bot (paginated)
     */
    getEscalationTickets(botId, page = 0, size = 20, sortBy = 'createdAt', sortDir = 'desc') {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/escalation/tickets`, {
            params: { page, size, sortBy, sortDir }
        }).catch(handleApiError);
    },

    /**
     * Get tickets by status for a bot
     */
    getEscalationTicketsByStatus(botId, status) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/escalation/tickets/status/${status}`)
            .catch(handleApiError);
    },

    /**
     * Get a specific escalation ticket
     */
    getEscalationTicket(botId, ticketId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/escalation/tickets/${ticketId}`)
            .catch(handleApiError);
    },

    /**
     * Create a new escalation ticket
     */
    createEscalationTicket(botId, ticketData) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/escalation/tickets`, ticketData)
            .catch(handleApiError);
    },

    /**
     * Update an escalation ticket
     */
    updateEscalationTicket(botId, ticketId, ticketData) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.put(`/penny/bots/${botId}/escalation/tickets/${ticketId}`, ticketData)
            .catch(handleApiError);
    },

    /**
     * Delete an escalation ticket
     */
    deleteEscalationTicket(botId, ticketId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.delete(`/penny/bots/${botId}/escalation/tickets/${ticketId}`)
            .catch(handleApiError);
    },

    /**
     * Assign ticket to an agent
     */
    assignEscalationTicket(botId, ticketId, agentId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/escalation/tickets/${ticketId}/assign`, { agentId })
            .catch(handleApiError);
    },

    /**
     * Resolve a ticket
     */
    resolveEscalationTicket(botId, ticketId, notes) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/escalation/tickets/${ticketId}/resolve`, { notes })
            .catch(handleApiError);
    },

    /**
     * Cancel a ticket
     */
    cancelEscalationTicket(botId, ticketId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/escalation/tickets/${ticketId}/cancel`)
            .catch(handleApiError);
    },

    /**
     * Get pending tickets for a bot
     */
    getPendingEscalationTickets(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/escalation/tickets/pending`)
            .catch(handleApiError);
    },

    /**
     * Get escalation ticket statistics
     */
    getEscalationStats(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/escalation/stats`)
            .catch(handleApiError);
    },

    // ========================================
    // Monitoring & Metrics API (New)
    // ========================================

    /**
     * Get Penny metrics summary
     */
    getPennyMetricsSummary() {
        return axios.get('/penny/admin/metrics/summary')
            .catch(handleApiError);
    },

    /**
     * Get circuit breaker status
     */
    getCircuitBreakerStatus() {
        return axios.get('/penny/admin/circuit-breaker/status')
            .catch(handleApiError);
    },

    /**
     * Get analytics events for a bot (botId optional)
     */
    getAnalyticsEvents(botId, timeRange = '7days', page = 0, size = 50) {
        const params = { timeRange, page, size };
        if (botId && isValidBotId(botId)) {
            params.botId = botId;
        }
        return axios.get(`/penny/admin/analytics/events`, { params }).catch(handleApiError);
    },

    /**
     * Get analytics summary for a bot (botId optional)
     */
    getAnalyticsSummary(botId, timeRange = '7days') {
        const params = { timeRange };
        if (botId && isValidBotId(botId)) {
            params.botId = botId;
        }
        return axios.get(`/penny/admin/analytics/summary`, { params }).catch(handleApiError);
    },

    // ========================================
    // Knowledge Document API (New for Penny AI Engine 2.0)
    // ========================================

    /**
     * Upload a knowledge document
     */
    uploadKnowledgeDocument(file, botId, tenantId, documentName, uploadedBy) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        const formData = new FormData();
        formData.append('file', file);
        formData.append('botId', botId);
        formData.append('tenantId', tenantId);
        formData.append('documentName', documentName);
        if (uploadedBy) {
            formData.append('uploadedBy', uploadedBy);
        }

        return axios.post('/penny/knowledge-base/upload', formData, {
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        }).catch(handleApiError);
    },

    /**
     * Get all documents for a bot
     */
    getKnowledgeDocuments(botId, tenantId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get('/penny/knowledge-base/documents', {
            params: { botId, tenantId }
        }).catch(handleApiError);
    },

    /**
     * Get a specific document by ID
     */
    getKnowledgeDocument(documentId) {
        return axios.get(`/penny/knowledge-base/documents/${documentId}`)
            .catch(handleApiError);
    },

    /**
     * Delete a document
     */
    deleteKnowledgeDocument(documentId) {
        return axios.delete(`/penny/knowledge-base/documents/${documentId}`)
            .catch(handleApiError);
    },

    /**
     * Delete all documents for a bot
     */
    deleteKnowledgeDocumentsByBot(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.delete(`/penny/knowledge-base/documents/bot/${botId}`)
            .catch(handleApiError);
    },

    /**
     * Search document chunks with citation (document name, page, chunk index)
     */
    searchKnowledgeChunks(botId, q) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get('/penny/knowledge-base/search', {
            params: { botId, q }
        }).catch(handleApiError);
    },

    /**
     * Count chunks missing embeddings (preview before rebuild)
     */
    getMissingEmbeddings(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get('/penny/knowledge-base/missing-embeddings', {
            params: { botId }
        }).catch(handleApiError);
    },

    /**
     * Rebuild embedding index (idempotent — chỉ re-embed chunks thiếu embedding)
     */
    rebuildKnowledgeEmbeddings(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post('/penny/knowledge-base/rebuild-embeddings', null, {
            params: { botId }
        }).catch(handleApiError);
    },

    // ========================================
    // Flow Builder API (Epic 3.3)
    // ========================================

    listFlows(botId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/flows`).catch(handleApiError);
    },
    createFlow(botId, data) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows`, data).catch(handleApiError);
    },
    getFlow(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/flows/${flowId}`).catch(handleApiError);
    },
    updateFlow(botId, flowId, data) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.put(`/penny/bots/${botId}/flows/${flowId}`, data).catch(handleApiError);
    },
    deleteFlow(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.delete(`/penny/bots/${botId}/flows/${flowId}`).catch(handleApiError);
    },
    validateFlow(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows/${flowId}/validate`).catch(handleApiError);
    },
    dryRunFlow(botId, flowId, input) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows/${flowId}/dry-run`, { input }).catch(handleApiError);
    },
    publishFlow(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows/${flowId}/publish`).catch(handleApiError);
    },
    rollbackFlow(botId, flowId, version) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows/${flowId}/rollback`, { version }).catch(handleApiError);
    },
    listFlowVersions(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/flows/${flowId}/versions`).catch(handleApiError);
    },
    exportFlow(botId, flowId) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.get(`/penny/bots/${botId}/flows/${flowId}/export`).catch(handleApiError);
    },
    importFlow(botId, flowId, graphJson) {
        if (!isValidBotId(botId)) return Promise.reject(new Error(`Invalid botId: ${botId}`));
        return axios.post(`/penny/bots/${botId}/flows/${flowId}/import`, { graphJson }).catch(handleApiError);
    },

    /**
     * Re-process a document
     */
    reprocessKnowledgeDocument(documentId, file) {
        const formData = new FormData();
        formData.append('file', file);

        return axios.post(`/penny/knowledge-base/documents/${documentId}/reprocess`, formData, {
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        }).catch(handleApiError);
    },

    // ========================================
    // Custom Logic Import/Export API
    // ========================================

    /**
     * Export custom logic configuration (rules + templates)
     */
    exportCustomLogic(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.exportCustomLogic called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/custom-logic/export`)
            .catch(handleApiError);
    },

    /**
     * Validate import data before actual import
     */
    validateImport(botId, importData) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.validateImport called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/custom-logic/import/validate`, importData)
            .catch(handleApiError);
    },

    /**
     * Import custom logic configuration (rules + templates)
     */
    importCustomLogic(botId, importData) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.importCustomLogic called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/custom-logic/import`, importData)
            .catch(handleApiError);
    },

    /**
     * Export rules to CSV file
     */
    exportRulesToCSV(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.exportRulesToCSV called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/rules/export/csv`, {
            responseType: 'blob'
        }).catch(handleApiError);
    },

    /**
     * Export templates to CSV file
     */
    exportTemplatesToCSV(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.exportTemplatesToCSV called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/custom-logic/export/templates/csv`, {
            responseType: 'blob'
        }).catch(handleApiError);
    },

    /**
     * Diff two export versions to see changes
     */
    diffExports(botId, version1, version2) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.diffExports called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/custom-logic/diff`, {
            version1,
            version2
        }).catch(handleApiError);
    },

    /**
     * Get changelog history for a bot
     */
    getChangelog(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.getChangelog called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/custom-logic/changelog`)
            .catch(handleApiError);
    },

    /**
     * Import rules from CSV file
     */
    importRulesFromCSV(botId, file) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.importRulesFromCSV called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        const formData = new FormData();
        formData.append('file', file);
        formData.append('botId', botId);

        return axios.post(`/penny/bots/${botId}/rules/import/csv`, formData, {
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        }).catch(handleApiError);
    },

    /**
     * Import from Botpress JSON format
     */
    importFromBotpress(botId, botpressData) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.importFromBotpress called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/custom-logic/import/botpress`, botpressData)
            .catch(handleApiError);
    },

    // ========================================
    // Full Bot Config Import/Export API
    // ========================================

    /**
     * Export full bot configuration (AI settings + rules + templates)
     * This is for PennyBotConfig page
     */
    exportFullBotConfig(botId) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.exportFullBotConfig called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.get(`/penny/bots/${botId}/config/export`)
            .catch(handleApiError);
    },

    /**
     * Import full bot configuration (AI settings + rules + templates)
     * This is for PennyBotConfig page
     */
    importFullBotConfig(botId, importData) {
        if (!isValidBotId(botId)) {
            console.warn('pennyApi.importFullBotConfig called with invalid botId:', botId);
            return Promise.reject(new Error(`Invalid botId: ${botId}`));
        }
        return axios.post(`/penny/bots/${botId}/config/import`, importData)
            .catch(handleApiError);
    }
};
