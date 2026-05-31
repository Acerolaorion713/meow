import { request, requestVoid } from '@/utils/api'
import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export function loginRealApi(payload: LoginPayload): Promise<LoginResponse> {
    return request<LoginResponse>('/api/auth/login', {
        method: 'POST',
        data: payload,
        skipAuth: true,
    })
}

export function registerRealApi(payload: RegisterPayload): Promise<void> {
    return requestVoid('/api/auth/register', {
        method: 'POST',
        data: payload,
        skipAuth: true,
    })
}

export function logoutRealApi(refreshToken: string): Promise<void> {
    return requestVoid('/api/auth/logout', {
        method: 'POST',
        data: { refreshToken },
    })
}

export function refreshRealApi(refreshToken: string): Promise<AuthTokenDTO> {
    return request<AuthTokenDTO>('/api/auth/refresh', {
        method: 'POST',
        data: { refreshToken },
        skipAuth: true,
    })
}

export function getCurrentUserRealApi(): Promise<CurrentUserDTO> {
    return request<CurrentUserDTO>('/api/users/me')
}
