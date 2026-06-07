import { request, requestVoid } from '@/utils/api'
import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export function loginApi(payload: LoginPayload): Promise<LoginResponse> {
    return request<LoginResponse>('/api/auth/login', {
        method: 'POST',
        data: payload,
        skipAuth: true,
    })
}

export async function registerApi(payload: RegisterPayload): Promise<void> {
    await requestVoid('/api/auth/register', {
        method: 'POST',
        data: payload,
        skipAuth: true,
    })
}

export async function logoutApi(refreshToken: string): Promise<void> {
    await requestVoid('/api/auth/logout', {
        method: 'POST',
        data: { refreshToken },
        skipAuth: true,
    })
}

export function refreshApi(refreshToken: string): Promise<AuthTokenDTO> {
    return request<AuthTokenDTO>('/api/auth/refresh', {
        method: 'POST',
        data: { refreshToken },
        skipAuth: true,
    })
}

export function getMeApi(): Promise<CurrentUserDTO> {
    return request<CurrentUserDTO>('/api/users/me')
}

export const authRepository = {
    login: loginApi,
    register: registerApi,
    logout: logoutApi,
    refresh: refreshApi,
    getMe: getMeApi,
}
