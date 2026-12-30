import axios from 'axios';
import { useAuthStore } from '@/stores/authStore';
import router from '@/router';
import { ACTIVE_TENANT_ID } from '@/utils/constant';
import { extractErrorCode, getErrorFromResponse, isAuthError } from '@/utils/errorHandler';

const TENANT_CONTEXT_ERROR_CODES = new Set([
    'TENANT_NOT_FOUND',
    'TENANT_ID_NOT_FOUND',
    'CANNOT_ACCESS_TENANT',
]);

const invalidateTenantContext = () => {
    localStorage.removeItem(ACTIVE_TENANT_ID);
    localStorage.removeItem('tenant_data');
    window.dispatchEvent(new CustomEvent('tenant-context-invalidated'));
};

const instance = axios.create({
    baseURL: process.env.VUE_APP_API_URL || '/api',
    headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
    },
});

// Danh sách các API KHÔNG cần đính kèm Tenant ID (Global APIs)
// exact: chỉ khớp đúng path; prefix: khớp path + sub-paths (vd /images, /v1/packages)
const EXCLUDED_EXACT_PATHS = [
    '/auth/login',
    '/auth/register',
    '/auth/refresh-token',
    '/auth/logout',
    '/auth/forgot-password', // Loại trừ quên mật khẩu
    '/auth/reset-password',  // Loại trừ đặt lại mật khẩu
    '/users/change-password',// Loại trừ đổi mật khẩu khi đã login
    '/tenants',              // Create/list tenants - không cần tenant context (exact only: /tenants/key/* CẦN tenant key)
    '/tenants/me',           // Get user tenants - không cần tenant context
    '/tenants/search',
    '/tenants/my-list',
    '/tenants/members/pending-tenants', // User's own pending requests
    '/pending-tenants', // User's own pending requests (new endpoint)
    '/tenants/members/my-invitations', // User's own invitations
    '/tenants/members/join-requests', // Join requests - user doesn't have active tenant yet
    '/users/join-requests', // Cancel join requests
    '/customers/statuses', // Only statuses endpoint doesn't need tenant context
    '/v1/packages/active', // Package list - global, không cần tenant context
    '/simple-payment/bank-info' // Bank info - global, không cần tenant context
];

const EXCLUDED_PREFIX_PATHS = [
    '/images',   // Image API không cần tenant ID
    '/v1/packages' // Package endpoints - global, không cần tenant context
];

const isExcludedPath = (url) => {
    const path = (url || '').split('?')[0];
    return EXCLUDED_EXACT_PATHS.includes(path)
        || EXCLUDED_PREFIX_PATHS.some(p => path === p || path.startsWith(p + '/'));
};

let isRefreshing = false;
let failedQueue = [];

const processQueue = (error, token = null) => {
    failedQueue.forEach(prom => {
        if (error) {
            prom.reject(error);
        } else {
            prom.resolve(token);
        }
    });
    
    failedQueue = [];
};

instance.interceptors.request.use(
    (config) => {
        // 1. Xử lý JWT - Use authStore token instead of localStorage to avoid race conditions
        const authStore = useAuthStore();
        const token = authStore.token;
        // Only add Authorization header if token exists and is valid (not null, not 'null' string, not empty)
        // Also check if token is a valid string (not the literal string "null")
        if (token && token !== 'null' && token !== '' && token !== null && typeof token === 'string' && token.length > 0) {
            config.headers.Authorization = `Bearer ${token}`;
        }
        
        // 2. Add Accept-Language header
        const language = localStorage.getItem('language') || 'vi';
        config.headers['Accept-Language'] = language;
        
        // 3. XỬ LÝ TENANT KEY KHÔNG HARDCODE
        const activeTenantKey = localStorage.getItem(ACTIVE_TENANT_ID);
        const isExcluded = isExcludedPath(config.url);
        
        if (activeTenantKey && !isExcluded) {
            config.headers['X-Tenant-Key'] = activeTenantKey;
        }
        return config;
    },
    (error) => Promise.reject(error)
);

instance.interceptors.response.use(
    (response) => {
        return response;
    },
    async (error) => {
        const originalRequest = error.config;
        const errorCode = extractErrorCode(error);

        if (TENANT_CONTEXT_ERROR_CODES.has(errorCode)
            && originalRequest?.headers?.['X-Tenant-Key']) {
            invalidateTenantContext();
            if (router.currentRoute?.value?.name !== 'tenant-gateway') {
                await router.push({ name: 'tenant-gateway' });
            }
        }
        
        // Log chi tiết lỗi CORS
        if (error.message.includes('CORS') || error.message.includes('Network Error')) {
            // CORS error detected
        }
        
        // Handle 401 - Unauthorized
        if (error.response?.status === 401 && originalRequest) {
            const authStore = useAuthStore();
            
            // Don't retry if it's a refresh token request or auth endpoints
            const isAuthRequest = originalRequest.url?.includes('/auth/') || 
                                  originalRequest.url?.includes('/refresh-token') ||
                                  originalRequest.url?.includes('/logout');
            
            if (!isAuthRequest && !originalRequest._retry) {
                if (isRefreshing) {
                    return new Promise(function(resolve, reject) {
                        failedQueue.push({ resolve, reject });
                    }).then(token => {
                        originalRequest.headers.Authorization = 'Bearer ' + token;
                        return instance.request(originalRequest);
                    }).catch(err => {
                        return Promise.reject(err);
                    });
                }

                originalRequest._retry = true;
                isRefreshing = true;

                try {
                    const newToken = await authStore.refreshAccessToken();
                    if (newToken) {
                        processQueue(null, newToken);
                        originalRequest.headers.Authorization = 'Bearer ' + newToken;
                        return instance.request(originalRequest);
                    } else {
                        throw new Error('Refresh failed');
                    }
                } catch (refreshError) {
                    processQueue(refreshError, null);
                    authStore.logout();
                    router.push({ name: 'login' });
                    return Promise.reject(refreshError);
                } finally {
                    isRefreshing = false;
                }
            } else {
                // Auth endpoints: 401 thường là sai mật khẩu/credentials — KHÔNG logout,
                // chỉ reject để form hiển thị lỗi. Chỉ force logout khi refresh/logout fail.
                const isSessionEndpoint = originalRequest.url?.includes('/auth/refresh-token')
                    || originalRequest.url?.includes('/auth/logout');
                if (isSessionEndpoint) {
                    authStore.logout();
                    router.push({ name: 'login' });
                }
                return Promise.reject(error);
            }
        }
        
        // Attach localized error message to error object for components to use
        const localizedMessage = getErrorFromResponse(error);
        error.localizedMessage = localizedMessage;
        error.errorCode = errorCode;
        error.message = localizedMessage;
        
        if (error.response && error.response.data && typeof error.response.data === 'object') {
            error.response.data.message = localizedMessage;
        }
        
        return Promise.reject(error);
    }
);

export default instance;
