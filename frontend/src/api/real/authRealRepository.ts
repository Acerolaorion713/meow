import {
    getCurrentUserRealApi,
    loginRealApi,
    logoutRealApi,
    refreshRealApi,
    registerRealApi,
} from '@/api/real/authRealApi'

export const authRealRepository = {
    login: loginRealApi,
    register: registerRealApi,
    logout: logoutRealApi,
    refresh: refreshRealApi,
    getMe: getCurrentUserRealApi,
}
