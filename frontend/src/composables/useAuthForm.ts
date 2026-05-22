import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { validateLogin, validateRegister, type AuthFormState } from '@/utils/authValidation'

export function useAuthForm() {
    const route = useRoute()
    const router = useRouter()
    const authStore = useAuthStore()
    const isLogin = ref(true)

    const form = reactive<AuthFormState>({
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

    const displayError = computed(() => formError.value ?? authStore.errorMessage)
    const isSubmitting = computed(() => authStore.isLoading)
    const helperText = computed(() =>
        isLogin.value ? 'Sign in to access your tutorials' : 'Join our learning community today',
    )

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
                const loginError = validateLogin(form)
                if (loginError) {
                    formError.value = loginError
                    return
                }
                await authStore.login({
                    account: form.account.trim(),
                    password: form.password,
                })
                const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
                await router.push(redirect)
                return
            }

            const registerError = validateRegister(form)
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

    return {
        isLogin,
        form,
        formError,
        showPassword,
        showConfirmPassword,
        displayError,
        isSubmitting,
        helperText,
        toggleMode,
        handleSubmit,
    }
}
