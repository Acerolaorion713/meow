<script setup lang="ts">
import type { AuthFormState } from '@/utils/authValidation'

const props = defineProps<{
    isLogin: boolean
    form: AuthFormState
    displayError: string | null
    helperText: string
    isSubmitting: boolean
    showPassword: boolean
    showConfirmPassword: boolean
}>()

const emit = defineEmits<{
    submit: []
    toggleMode: []
    'update:form': [value: AuthFormState]
    'update:showPassword': [value: boolean]
    'update:showConfirmPassword': [value: boolean]
}>()

function updateFormField(field: keyof AuthFormState, value: string): void {
    emit('update:form', {
        ...props.form,
        [field]: value,
    })
}
</script>

<template>
    <v-card class="auth-card pa-6">
        <div class="text-h5 meow-heading mb-1">
            {{ isLogin ? 'Welcome back' : 'Create an account' }}
        </div>
        <div class="text-body-2 meow-muted mb-6">{{ helperText }}</div>

        <v-alert v-if="displayError" type="error" variant="tonal" class="mb-4">
            {{ displayError }}
        </v-alert>

        <v-form @submit.prevent="emit('submit')">
            <v-text-field
                v-if="isLogin"
                :model-value="form.account"
                label="Username or email"
                prepend-inner-icon="mdi-account"
                variant="outlined"
                class="mb-3"
                required
                @update:model-value="updateFormField('account', String($event))"
            />

            <v-text-field
                v-if="!isLogin"
                :model-value="form.username"
                label="Username"
                prepend-inner-icon="mdi-account"
                variant="outlined"
                class="mb-3"
                required
                @update:model-value="updateFormField('username', String($event))"
            />

            <v-text-field
                v-if="!isLogin"
                :model-value="form.nickname"
                label="Nickname"
                prepend-inner-icon="mdi-account-badge"
                variant="outlined"
                class="mb-3"
                required
                @update:model-value="updateFormField('nickname', String($event))"
            />

            <v-text-field
                v-if="!isLogin"
                :model-value="form.email"
                label="Email"
                type="email"
                prepend-inner-icon="mdi-email-outline"
                variant="outlined"
                class="mb-3"
                required
                @update:model-value="updateFormField('email', String($event))"
            />

            <v-text-field
                :model-value="form.password"
                label="Password"
                :type="showPassword ? 'text' : 'password'"
                prepend-inner-icon="mdi-lock-outline"
                :append-inner-icon="showPassword ? 'mdi-eye-off' : 'mdi-eye'"
                variant="outlined"
                required
                @update:model-value="updateFormField('password', String($event))"
                @click:append-inner="emit('update:showPassword', !showPassword)"
            />

            <v-text-field
                v-if="!isLogin"
                :model-value="form.confirmPassword"
                label="Confirm password"
                :type="showConfirmPassword ? 'text' : 'password'"
                prepend-inner-icon="mdi-lock-check-outline"
                :append-inner-icon="showConfirmPassword ? 'mdi-eye-off' : 'mdi-eye'"
                variant="outlined"
                class="mt-3"
                required
                @update:model-value="updateFormField('confirmPassword', String($event))"
                @click:append-inner="emit('update:showConfirmPassword', !showConfirmPassword)"
            />

            <v-btn color="primary" block class="mt-3" :loading="isSubmitting" type="submit">
                {{ isLogin ? 'Sign in' : 'Create account' }}
            </v-btn>
        </v-form>

        <div class="text-center mt-6">
            <span class="text-body-2 meow-muted">
                {{ isLogin ? "Don't have an account?" : 'Already have an account?' }}
            </span>
            <v-btn variant="text" class="ml-1" @click="emit('toggleMode')">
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
</template>
