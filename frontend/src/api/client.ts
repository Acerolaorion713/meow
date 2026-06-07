import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { API_BASE_URL } from '@/api/env'
import type { ApiResponse } from '@/types/api'

declare module 'axios' {
    export interface AxiosRequestConfig {
        skipAuth?: boolean
        optionalAuth?: boolean
        retriedAfterRefresh?: boolean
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

function getStoredAuth(): { accessToken: string; refreshToken: string; user: unknown } | null {
    const raw = localStorage.getItem('meow-auth')
    if (!raw) return null

    try {
        const parsed = JSON.parse(raw) as { accessToken?: unknown; refreshToken?: unknown; user?: unknown; state?: { accessToken?: unknown; refreshToken?: unknown; user?: unknown } }
        const accessToken = normalizeToken(parsed.accessToken ?? parsed.state?.accessToken)
        const refreshToken = normalizeToken(parsed.refreshToken ?? parsed.state?.refreshToken)
        const user = parsed.user ?? parsed.state?.user
        if (!accessToken || !refreshToken || !user) return null
        return { accessToken, refreshToken, user }
    } catch {
        localStorage.removeItem('meow-auth')
        return null
    }
}

function persistTokens(accessToken: string, refreshToken: string): void {
    const current = getStoredAuth()
    if (!current) return
    localStorage.setItem('meow-auth', JSON.stringify({ ...current, accessToken, refreshToken }))
}

function isAuthEndpoint(config?: AxiosRequestConfig): boolean {
    const url = config?.url ?? ''
    return ['/api/auth/login', '/api/auth/register', '/api/auth/refresh', '/api/auth/logout'].some((path) => url.includes(path))
}

let refreshPromise: Promise<string | null> | null = null

async function refreshAccessToken(): Promise<string | null> {
    if (refreshPromise) return refreshPromise

    refreshPromise = (async () => {
        const auth = getStoredAuth()
        if (!auth?.refreshToken) return null

        const response = await axios.request<ApiResponse<{ accessToken: string; refreshToken?: string }>>({
            baseURL: API_BASE_URL,
            url: '/api/auth/refresh',
            method: 'POST',
            data: { refreshToken: auth.refreshToken },
            timeout: 15000,
        })

        const tokens = response.data.data
        if (response.data.code !== 0 || !tokens?.accessToken) return null
        persistTokens(tokens.accessToken, tokens.refreshToken ?? auth.refreshToken)
        return tokens.accessToken
    })().finally(() => {
        refreshPromise = null
    })

    return refreshPromise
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
    async (error: AxiosError) => {
        const config = error.config
        if (!config) {
            return Promise.reject(error instanceof Error ? error : new Error('API request failed'))
        }
        const sentOptionalAuth = Boolean(config.optionalAuth && config.headers.Authorization)
        const shouldRefresh =
            error.response?.status === 401 &&
            !config.skipAuth &&
            !config.retriedAfterRefresh &&
            !isAuthEndpoint(config) &&
            (!config.optionalAuth || sentOptionalAuth)

        if (shouldRefresh) {
            const token = await refreshAccessToken().catch(() => null)
            if (token) {
                config.retriedAfterRefresh = true
                config.headers.Authorization = `Bearer ${token}`
                return apiClient.request(config)
            }
        }

        if (error.response?.status === 401 && !config.skipAuth && (!config.optionalAuth || sentOptionalAuth)) {
            localStorage.removeItem('meow-auth')
            window.dispatchEvent(new CustomEvent('meow:auth-expired'))
        }
        return Promise.reject(error instanceof Error ? error : new Error('API request failed'))
    },
)
