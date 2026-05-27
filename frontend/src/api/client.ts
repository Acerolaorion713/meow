import axios from 'axios'
import { API_BASE_URL } from '@/api/env'

export const apiClient = axios.create({
    baseURL: API_BASE_URL,
    timeout: 15000,
})

function getAccessToken(): string | null {
    const raw = localStorage.getItem('meow-auth')
    if (!raw) return null

    try {
        const parsed = JSON.parse(raw) as { accessToken?: string; state?: { accessToken?: string } }
        return parsed.accessToken ?? parsed.state?.accessToken ?? null
    } catch {
        return null
    }
}

apiClient.interceptors.request.use((config) => {
    const url = config.url ?? ''
    if (url.startsWith('/file/') || url.startsWith('/internal/file/')) {
        return config
    }

    const token = getAccessToken()
    if (token) {
        config.headers.Authorization = `Bearer ${token}`
    }

    return config
})

apiClient.interceptors.response.use(
    (response) => response,
    (error) => {
        if (error?.response?.status === 401) {
            window.dispatchEvent(new CustomEvent('meow:auth-expired'))
        }
        return Promise.reject(error instanceof Error ? error : new Error('API request failed'))
    },
)
