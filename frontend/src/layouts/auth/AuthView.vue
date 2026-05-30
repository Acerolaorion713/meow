<script setup lang="ts">
import AuthForm from '@/components/auth/AuthForm.vue'
import { useAuthForm } from '@/composables/shared/useAuthForm'
import '@/styles/auth.scss'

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
</script>

<template>
    <v-main class="auth-shell">
        <v-container class="d-flex flex-column align-center" fluid>
            <div class="text-center mb-6">
                <v-avatar size="52" color="white" class="mb-3">
                    <v-icon color="primary" icon="mdi-video" size="28" />
                </v-avatar>
                <div class="text-h4 meow-heading mb-1">Meow</div>
            </div>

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
        </v-container>
    </v-main>
</template>
