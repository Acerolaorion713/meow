import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { loginApi, logoutApi, registerApi } from '@/api/auth'
import type { AuthState, LoginPayload, LoginResponse, RegisterPayload, UserProfile } from '@/types/auth'

const STORAGE_KEY = 'meow-auth'

function isAuthState(value: unknown): value is AuthState {
    if (!value || typeof value !== 'object') {
        return false
    }

    const candidate = value as Partial<AuthState>
    return Boolean(candidate.accessToken && candidate.refreshToken && candidate.user)
}

function loadAuthState(): AuthState | null {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
        return null
    }

    try {
        const parsed = JSON.parse(raw) as unknown
        return isAuthState(parsed) ? parsed : null
    } catch {
        localStorage.removeItem(STORAGE_KEY)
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

    function persistAuthState(next: LoginResponse): void {
        localStorage.setItem(
            STORAGE_KEY,
            JSON.stringify({
                accessToken: next.accessToken,
                refreshToken: next.refreshToken,
                user: next.user,
            }),
        )
    }

    function clearAuthState(): void {
        accessToken.value = null
        refreshToken.value = null
        user.value = null
        localStorage.removeItem(STORAGE_KEY)
    }

    if (typeof window !== 'undefined') {
        window.addEventListener('meow:auth-expired', clearAuthState)
    }

    async function login(payload: LoginPayload): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const response = await loginApi(payload)
            accessToken.value = response.accessToken
            refreshToken.value = response.refreshToken
            user.value = response.user
            persistAuthState(response)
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
            await registerApi(payload)
        } catch (error) {
            errorMessage.value = error instanceof Error ? error.message : 'Register failed'
            throw error
        } finally {
            isLoading.value = false
        }
    }

    async function logout(): Promise<void> {
        if (!refreshToken.value) {
            clearAuthState()
            return
        }

        try {
            await logoutApi(refreshToken.value)
        } finally {
            clearAuthState()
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
        clearAuthState,
        clearError,
    }
})
