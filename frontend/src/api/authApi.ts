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
        return loginRealApi(payload)
    },
    register(payload: RegisterPayload): Promise<void> {
        return registerRealApi(payload)
    },
    logout(refreshToken: string): Promise<void> {
        return logoutRealApi(refreshToken)
    },
    refresh(refreshToken: string): Promise<AuthTokenDTO> {
        return refreshRealApi(refreshToken)
    },
    getMe(): Promise<CurrentUserDTO> {
        return getCurrentUserRealApi()
    },
}
