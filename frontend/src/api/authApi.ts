import { shouldUseRealApi } from '@/api/env'
import {
    getCurrentUserMockApi,
    loginMockApi,
    logoutMockApi,
    refreshMockApi,
    registerMockApi,
} from '@/api/mock/mockAuthApi'
import {
    getCurrentUserRealApi,
    loginRealApi,
    logoutRealApi,
    refreshRealApi,
    registerRealApi,
} from '@/api/real/authRealApi'
import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export const authApi = {
    login(payload: LoginPayload): Promise<LoginResponse> {
        return shouldUseRealApi('auth') ? loginRealApi(payload) : loginMockApi(payload)
    },
    register(payload: RegisterPayload): Promise<void> {
        return shouldUseRealApi('auth') ? registerRealApi(payload) : registerMockApi(payload)
    },
    logout(refreshToken: string): Promise<void> {
        return shouldUseRealApi('auth') ? logoutRealApi(refreshToken) : logoutMockApi()
    },
    refresh(refreshToken: string): Promise<AuthTokenDTO> {
        return shouldUseRealApi('auth') ? refreshRealApi(refreshToken) : refreshMockApi(refreshToken)
    },
    getMe(): Promise<CurrentUserDTO> {
        return shouldUseRealApi('currentUser') ? getCurrentUserRealApi() : getCurrentUserMockApi()
    },
}
