// ✅ Đúng — dùng instance đã setup baseURL và interceptor
import axios from '@/plugins/axios';
import { useAuthStore } from '@/stores/authStore';
import { getUserIdFromJWT, debugJWT } from '@/utils/jwtHelper';
import { unwrapApiResponse } from './responseUtils'
export const usersApi = {
    login(params) {
        return axios.post('/auth/login', params).then(unwrapApiResponse);
    },
    register(params) {
        return axios.post('/auth/register', params).then(unwrapApiResponse);
    },
    refreshToken(params) {
        return axios.post('/auth/refresh-token', params).then(unwrapApiResponse);
    },
    logout() {
        return axios.post('/auth/logout').then(unwrapApiResponse);
    },
    getProfile() {
        // Get current user ID from auth store
        const authStore = useAuthStore();
        let userId = authStore.userId;
        // Fallback: get from JWT token
        if (!userId) {
            const token = authStore.token || '';
            debugJWT(token); // Debug JWT content
            userId = getUserIdFromJWT(token);
        }
        return axios.get(`/v1/user-info/me`).then(unwrapApiResponse);
    },
    updateProfile(params) {
        return axios.put(`/v1/user-info/me`, params).then(unwrapApiResponse);
    },
    // 1. Update Basic Info Only - Tách biệt không gộp chung
    updateBasicInfo(params) {
        return axios.put(`/v1/user-info/me/basic-info`, params).then(unwrapApiResponse);
    },
    // 2. Update Professional Info Only - Tách biệt không gộp chung
    updateProfessionalInfo(params) {
        return axios.put(`/v1/user-info/me/professional-info`, params).then(unwrapApiResponse);
    },
    updateAvatar(formData) {
        return axios.put(`/v1/user-info/me/avatar`, formData, {
            headers: {
                'Content-Type': 'multipart/form-data',
            },
        }).then(unwrapApiResponse);
    },
    changePassword(params) {
        return axios.post('/auth/change-password', params).then(unwrapApiResponse);
    },
    updateTenantLogo(formData) {
        return axios.put('/v1/tenant/logo', formData, {
            headers: {
                'Content-Type': 'multipart/form-data',
            },
        }).then(unwrapApiResponse);
    },
};
