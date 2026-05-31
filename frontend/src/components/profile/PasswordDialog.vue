<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import '@/styles/auth.scss'

const props = defineProps<{
    modelValue: boolean
    loading: boolean
    error: string | null
    success: string | null
}>()

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    submit: [currentPassword: string, newPassword: string]
}>()

const showCurrentPassword = ref(false)
const showNewPassword = ref(false)
const showConfirmPassword = ref(false)
const form = reactive({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
})

const isOpen = computed({
    get: () => props.modelValue,
    set: (value: boolean) => {
        emit('update:modelValue', value)
    },
})

function reset(): void {
    form.currentPassword = ''
    form.newPassword = ''
    form.confirmPassword = ''
    showCurrentPassword.value = false
    showNewPassword.value = false
    showConfirmPassword.value = false
}

function submit(): void {
    if (form.newPassword !== form.confirmPassword) return
    emit('submit', form.currentPassword, form.newPassword)
}

watch(isOpen, (open) => {
    if (!open) reset()
})
</script>

<template>
    <v-dialog v-model="isOpen" width="min(420px, 92vw)">
        <v-card class="auth-card pa-6">
            <div class="text-h5 meow-heading mb-1">修改密码</div>
            <div class="text-body-2 meow-muted mb-6">请输入当前密码，并确认两次新密码。</div>

            <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>
            <v-alert v-if="success" type="success" variant="tonal" class="mb-4">{{ success }}</v-alert>
            <v-alert
                v-if="form.confirmPassword && form.newPassword !== form.confirmPassword"
                type="warning"
                variant="tonal"
                class="mb-4"
            >
                两次输入的新密码不一致
            </v-alert>

            <v-form @submit.prevent="submit">
                <v-text-field
                    v-model="form.currentPassword"
                    label="当前密码"
                    :type="showCurrentPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-outline"
                    :append-inner-icon="showCurrentPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    class="mb-3"
                    required
                    @click:append-inner="showCurrentPassword = !showCurrentPassword"
                />
                <v-text-field
                    v-model="form.newPassword"
                    label="新密码"
                    :type="showNewPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-reset"
                    :append-inner-icon="showNewPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    class="mb-3"
                    required
                    @click:append-inner="showNewPassword = !showNewPassword"
                />
                <v-text-field
                    v-model="form.confirmPassword"
                    label="确认新密码"
                    :type="showConfirmPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-check-outline"
                    :append-inner-icon="showConfirmPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    required
                    @click:append-inner="showConfirmPassword = !showConfirmPassword"
                />

                <v-btn color="primary" block class="mt-3" type="submit" :loading="loading">确认修改</v-btn>
                <v-btn block variant="plain" class="mt-3" @click="isOpen = false">取消</v-btn>
            </v-form>
        </v-card>
    </v-dialog>
</template>
