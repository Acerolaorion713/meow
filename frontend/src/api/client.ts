import axios from 'axios'
import { API_BASE_URL } from '@/api/env'

declare module 'axios' {
    export interface AxiosRequestConfig {
        skipAuth?: boolean
        optionalAuth?: boolean
    }
}

export const apiClient = axios.create({
    baseURL: API_BASE_URL,
    timeout: 15000,
})

function normalizeToken(token: unknown): string | null {
    if (typeof token !== 'string') return null

    const value = token.trim()
    if (!value) return null
    if (value === 'null') return null
    if (value === 'undefined') return null

    return value
}

function getAccessToken(): string | null {
    const raw = localStorage.getItem('meow-auth')
    if (!raw) return null

    try {
        const parsed = JSON.parse(raw) as { accessToken?: unknown; state?: { accessToken?: unknown } }
        return normalizeToken(parsed.accessToken ?? parsed.state?.accessToken)
    } catch {
        localStorage.removeItem('meow-auth')
        return null
    }
}

apiClient.interceptors.request.use((config) => {
    const url = config.url ?? ''
    if (url.startsWith('/file/') || url.startsWith('/internal/file/')) {
        delete config.headers.Authorization
        return config
    }

    if (config.skipAuth) {
        delete config.headers.Authorization
        return config
    }

    const token = getAccessToken()
    if (token) {
        config.headers.Authorization = `Bearer ${token}`
    } else {
        delete config.headers.Authorization
    }

    return config
})

apiClient.interceptors.response.use(
    (response) => response,
    (error) => {
        const sentOptionalAuth = Boolean(error.config?.optionalAuth && error.config?.headers?.Authorization)
        if (error?.response?.status === 401 && !error.config?.skipAuth && (!error.config?.optionalAuth || sentOptionalAuth)) {
            localStorage.removeItem('meow-auth')
            window.dispatchEvent(new CustomEvent('meow:auth-expired'))
        }
        return Promise.reject(error instanceof Error ? error : new Error('API request failed'))
    },
)
