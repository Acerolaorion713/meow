import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { getMeApi, loginApi, logoutApi, registerApi } from '@/api/auth'
import type { AuthState, LoginPayload, LoginResponse, RegisterPayload, UserProfile } from '@/types/auth'
import { getApiErrorMessage } from '@/utils/api'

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

    function updateUserProfileSnapshot(nextUser: UserProfile): void {
        if (!accessToken.value || !refreshToken.value) return
        user.value = nextUser
        persistAuthState({
            accessToken: accessToken.value,
            refreshToken: refreshToken.value,
            tokenType: 'Bearer',
            expiresIn: 0,
            user: nextUser,
        })
    }

    async function refreshCurrentUser(): Promise<void> {
        if (!isAuthenticated.value) return
        updateUserProfileSnapshot(await getMeApi())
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
            errorMessage.value = getApiErrorMessage(error, '账号或密码错误，请检查后重试。')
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
            errorMessage.value = getApiErrorMessage(error, '注册失败，请检查用户名、邮箱和密码是否符合要求。')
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
        updateUserProfileSnapshot,
        refreshCurrentUser,
        clearError,
    }
})
