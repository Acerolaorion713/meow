import { request } from '@/utils/api'
import type { LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export function loginApi(payload: LoginPayload): Promise<LoginResponse> {
    return request<LoginResponse>('/api/auth/login', {
        method: 'POST',
        data: payload,
    })
}

export function registerApi(payload: RegisterPayload): Promise<null> {
    return request<null>('/api/auth/register', {
        method: 'POST',
        data: payload,
    })
}

export function logoutApi(refreshToken: string): Promise<null> {
    return request<null>('/api/auth/logout', {
        method: 'POST',
        data: { refreshToken },
    })
}
