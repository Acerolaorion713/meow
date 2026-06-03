<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthForm from '@/components/auth/AuthForm.vue'
import { useAuthForm } from '@/composables/shared/useAuthForm'
import '@/styles/auth.scss'

const route = useRoute()
const router = useRouter()

const visible = computed(() => route.query.auth === '1')
const {
    isLogin,
    form,
    showPassword,
    showConfirmPassword,
    displayError,
    isSubmitting,
    helperText,
    toggleMode,
    handleSubmit,
} = useAuthForm()

function closeModal(): void {
    const nextQuery = { ...route.query }
    delete nextQuery.auth
    delete nextQuery.redirect
    void router.replace({ path: route.path, query: nextQuery, hash: route.hash })
}
</script>

<template>
    <Teleport to="body">
        <div v-if="visible" class="auth-modal-overlay" @click.self="closeModal">
            <div class="auth-modal-panel">
                <v-btn class="auth-modal-close" icon="mdi-close" variant="text" size="small" @click="closeModal" />
                <AuthForm
                    v-model:show-password="showPassword"
                    v-model:show-confirm-password="showConfirmPassword"
                    :is-login="isLogin"
                    :form="form"
                    :display-error="displayError"
                    :helper-text="helperText"
                    :is-submitting="isSubmitting"
                    @update:form="Object.assign(form, $event)"
                    @submit="handleSubmit"
                    @toggle-mode="toggleMode"
                />
            </div>
        </div>
    </Teleport>
</template>
