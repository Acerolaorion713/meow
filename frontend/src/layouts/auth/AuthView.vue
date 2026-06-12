<script setup lang="ts">
import AuthForm from '@/components/auth/AuthForm.vue'
import { useAuthForm } from '@/composables/common'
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
    handleForgotPassword,
    handleSubmit,
} = useAuthForm()
</script>

<template>
    <v-main class="auth-shell">
        <v-container class="auth-modal-layer" fluid>
            <div class="auth-brand text-center mb-4">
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
                @forgot-password="handleForgotPassword"
            />
        </v-container>
    </v-main>
</template>
