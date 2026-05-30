<script setup lang="ts">
import { computed, reactive, watch } from 'vue'
import '@/styles/auth.scss'

const props = defineProps<{
    modelValue: boolean
    loading: boolean
    error: string | null
}>()

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    submit: [password: string, confirmText: string]
}>()

const form = reactive({
    password: '',
    confirmText: '',
})

const isOpen = computed({
    get: () => props.modelValue,
    set: (value: boolean) => {
        emit('update:modelValue', value)
    },
})

const canSubmit = computed(() => form.password.trim().length > 0 && form.confirmText === '注销账号')

function reset(): void {
    form.password = ''
    form.confirmText = ''
}

watch(isOpen, (open) => {
    if (!open) reset()
})
</script>

<template>
    <v-dialog v-model="isOpen" width="min(460px, 92vw)">
        <v-card class="auth-card danger-dialog pa-6">
            <div class="text-h5 meow-heading mb-2">二次确认注销账号</div>
            <v-alert type="error" variant="tonal" class="mb-5">
                注销后账号将不可继续登录，但已发布内容和历史互动可能会保留。
            </v-alert>
            <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>

            <v-text-field
                v-model="form.password"
                label="当前密码"
                type="password"
                prepend-inner-icon="mdi-lock-outline"
                class="mb-3"
            />
            <v-text-field
                v-model="form.confirmText"
                label="输入“注销账号”以确认"
                placeholder="注销账号"
                prepend-inner-icon="mdi-keyboard-outline"
            />

            <div class="dialog-actions">
                <v-btn variant="tonal" color="on-surface" @click="isOpen = false">取消</v-btn>
                <v-btn
                    color="error"
                    :disabled="!canSubmit"
                    :loading="loading"
                    @click="emit('submit', form.password, form.confirmText)"
                >
                    确认注销
                </v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
