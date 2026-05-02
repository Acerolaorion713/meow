import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { request } from '@/utils/api'

export interface UserProfile {
    id: number
    username: string
    nickname: string
    email: string
    avatarUrl?: string | null
    role: string
    status: string
    level: number
    createdAt: string
}

interface LoginResponse {
    accessToken: string
    refreshToken: string
    tokenType: string
    expiresIn: number
    user: UserProfile
}

interface RegisterPayload {
    username: string
    nickname: string
    email: string
    password: string
}

interface LoginPayload {
    account: string
    password: string
}

const STORAGE_KEY = 'meow-auth'

function loadAuthState(): LoginResponse | null {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
        return null
    }

    try {
        return JSON.parse(raw) as LoginResponse
    } catch {
        return null
    }
}

export const useAuthStore = defineStore('auth', () => {
    const saved = loadAuthState()
    const accessToken = ref<string | null>(saved?.accessToken ?? null)
    const refreshToken = ref<string | null>(saved?.refreshToken ?? null)
    const user = ref<UserProfile | null>(saved?.user ?? null)
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const isAuthenticated = computed(() => Boolean(accessToken.value && user.value))

    function persistAuth(next: LoginResponse | null): void {
        if (!next) {
            localStorage.removeItem(STORAGE_KEY)
            return
        }
        localStorage.setItem(STORAGE_KEY, JSON.stringify(next))
    }

    async function login(payload: LoginPayload): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const response = await request<LoginResponse>('/api/auth/login', {
                method: 'POST',
                data: payload,
            })
            accessToken.value = response.accessToken
            refreshToken.value = response.refreshToken
            user.value = response.user
            persistAuth(response)
        } catch (error) {
            errorMessage.value = error instanceof Error ? error.message : 'Login failed'
            throw error
        } finally {
            isLoading.value = false
        }
    }

    async function register(payload: RegisterPayload): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            await request<void>('/api/auth/register', {
                method: 'POST',
                data: payload,
            })
        } catch (error) {
            errorMessage.value = error instanceof Error ? error.message : 'Register failed'
            throw error
        } finally {
            isLoading.value = false
        }
    }

    async function logout(): Promise<void> {
        if (!refreshToken.value) {
            accessToken.value = null
            user.value = null
            persistAuth(null)
            return
        }

        try {
            await request<void>('/api/auth/logout', {
                method: 'POST',
                data: { refreshToken: refreshToken.value },
            })
        } finally {
            accessToken.value = null
            refreshToken.value = null
            user.value = null
            persistAuth(null)
        }
    }

    function clearError(): void {
        errorMessage.value = null
    }

    return {
        accessToken,
        refreshToken,
        user,
        isLoading,
        errorMessage,
        isAuthenticated,
        login,
        register,
        logout,
        clearError,
    }
})
