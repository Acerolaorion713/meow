import type { LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'
import { authApi } from '@/api/authApi'

export function loginApi(payload: LoginPayload): Promise<LoginResponse> {
    return authApi.login(payload)
}

export async function registerApi(payload: RegisterPayload): Promise<null> {
    await authApi.register(payload)
    return null
}

export async function logoutApi(refreshToken: string): Promise<null> {
    await authApi.logout(refreshToken)
    return null
}

export const refreshApi = (refreshToken: string) => authApi.refresh(refreshToken)
export const getMeApi = () => authApi.getMe()
