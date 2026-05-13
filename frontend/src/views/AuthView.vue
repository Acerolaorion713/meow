<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const isLogin = ref(true)

const form = reactive({
    account: '',
    username: '',
    nickname: '',
    email: '',
    password: '',
    confirmPassword: '',
})

const formError = ref<string | null>(null)
const showPassword = ref(false)
const showConfirmPassword = ref(false)

const displayError = computed(() => formError.value || authStore.errorMessage)

const isSubmitting = computed(() => authStore.isLoading)

const helperText = computed(() =>
    isLogin.value ? 'Sign in to access your tutorials' : 'Join our learning community today',
)

function validateLogin(): string | null {
    if (!form.account.trim()) {
        return 'Please enter your username or email.'
    }
    if (!form.password.trim()) {
        return 'Please enter your password.'
    }
    if (form.account.trim().length > 100) {
        return 'Account must be at most 100 characters.'
    }
    if (form.password.trim().length < 6 || form.password.trim().length > 20) {
        return 'Password must be 6-20 characters.'
    }
    return null
}

function validateRegister(): string | null {
    const username = form.username.trim()
    const nickname = form.nickname.trim()
    const email = form.email.trim()
    const password = form.password.trim()

    if (!username) {
        return 'Username is required.'
    }
    if (username.length < 4 || username.length > 50) {
        return 'Username must be 4-50 characters.'
    }
    if (!nickname) {
        return 'Nickname is required.'
    }
    if (nickname.length < 2 || nickname.length > 50) {
        return 'Nickname must be 2-50 characters.'
    }
    if (username.toLowerCase() === nickname.toLowerCase()) {
        return 'Username and nickname must be different.'
    }
    if (!email) {
        return 'Email is required.'
    }
    if (!email.includes('@')) {
        return 'Please enter a valid email address.'
    }
    if (email.length > 100) {
        return 'Email must be at most 100 characters.'
    }
    if (!password) {
        return 'Password is required.'
    }
    if (password.length < 6 || password.length > 20) {
        return 'Password must be 6-20 characters.'
    }
    if (form.password !== form.confirmPassword) {
        return 'Passwords do not match.'
    }
    return null
}

function toggleMode(): void {
    isLogin.value = !isLogin.value
    formError.value = null
    authStore.clearError()
}

async function handleSubmit(): Promise<void> {
    authStore.clearError()
    formError.value = null
    try {
        if (isLogin.value) {
            const loginError = validateLogin()
            if (loginError) {
                formError.value = loginError
                return
            }
            await authStore.login({
                account: form.account.trim(),
                password: form.password,
            })
            router.push('/')
            return
        }

        const registerError = validateRegister()
        if (registerError) {
            formError.value = registerError
            return
        }
        await authStore.register({
            username: form.username.trim(),
            nickname: form.nickname.trim(),
            email: form.email.trim(),
            password: form.password,
        })
        isLogin.value = true
    } catch {
        return
    }
}
</script>

<template>
    <v-container class="d-flex flex-column align-center" fluid>
        <div class="text-center mb-6">
            <v-avatar size="52" color="white" class="mb-3">
                <v-icon color="primary" icon="mdi-video" size="28" />
            </v-avatar>
            <div class="text-h4 meow-heading mb-1">Meow</div>
        </div>

        <v-card class="auth-card pa-6">
            <div class="text-h5 meow-heading mb-1">
                {{ isLogin ? 'Welcome back' : 'Create an account' }}
            </div>
            <div class="text-body-2 meow-muted mb-6">{{ helperText }}</div>

            <v-alert v-if="displayError" type="error" variant="tonal" class="mb-4">
                {{ displayError }}
            </v-alert>

            <v-form @submit.prevent="handleSubmit">
                <v-text-field
                    v-if="isLogin"
                    v-model="form.account"
                    label="Username or email"
                    prepend-inner-icon="mdi-account"
                    variant="outlined"
                    class="mb-3"
                    required
                />

                <v-text-field
                    v-if="!isLogin"
                    v-model="form.username"
                    label="Username"
                    prepend-inner-icon="mdi-account"
                    variant="outlined"
                    class="mb-3"
                    required
                />

                <v-text-field
                    v-if="!isLogin"
                    v-model="form.nickname"
                    label="Nickname"
                    prepend-inner-icon="mdi-account-badge"
                    variant="outlined"
                    class="mb-3"
                    required
                />

                <v-text-field
                    v-if="!isLogin"
                    v-model="form.email"
                    label="Email"
                    type="email"
                    prepend-inner-icon="mdi-email-outline"
                    variant="outlined"
                    class="mb-3"
                    required
                />

                <v-text-field
                    v-model="form.password"
                    label="Password"
                    :type="showPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-outline"
                    :append-inner-icon="showPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    variant="outlined"
                    required
                    @click:append-inner="showPassword = !showPassword"
                />

                <v-text-field
                    v-if="!isLogin"
                    v-model="form.confirmPassword"
                    label="Confirm password"
                    :type="showConfirmPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-check-outline"
                    :append-inner-icon="showConfirmPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    variant="outlined"
                    class="mt-3"
                    required
                    @click:append-inner="showConfirmPassword = !showConfirmPassword"
                />

                <v-btn color="primary" block class="mt-3" :loading="isSubmitting" type="submit">
                    {{ isLogin ? 'Sign in' : 'Create account' }}
                </v-btn>
            </v-form>

            <div class="text-center mt-6">
                <span class="text-body-2 meow-muted">
                    {{ isLogin ? "Don't have an account?" : 'Already have an account?' }}
                </span>
                <v-btn variant="text" class="ml-1" @click="toggleMode">
                    {{ isLogin ? 'Sign up' : 'Log in' }}
                </v-btn>
            </div>

            <div class="text-center mt-6">
                <v-btn variant="plain" to="/">
                    <v-icon start icon="mdi-arrow-left" />
                    Back to Home
                </v-btn>
            </div>
        </v-card>
    </v-container>
</template>
