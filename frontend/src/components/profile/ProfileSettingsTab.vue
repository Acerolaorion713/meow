<script setup lang="ts">
import { ref, watch } from 'vue'
import DeactivateAccountDialog from '@/components/profile/DeactivateAccountDialog.vue'
import PasswordDialog from '@/components/profile/PasswordDialog.vue'
import type { ProfileHeaderViewModel } from '@/types/profile'

const props = defineProps<{
    profile: ProfileHeaderViewModel
    loading: boolean
    error: string | null
    success: string | null
}>()

const emit = defineEmits<{
    saveNickname: [nickname: string]
    uploadAvatar: [file: File]
    clearAvatar: []
    changePassword: [currentPassword: string, newPassword: string]
    deactivate: [password: string, confirmText: string]
}>()

const nickname = ref(props.profile.displayName)
const avatarInput = ref<HTMLInputElement | null>(null)
const passwordDialogOpen = ref(false)
const deactivateDialogOpen = ref(false)

watch(
    () => props.profile.displayName,
    (value) => {
        nickname.value = value
    },
)

function triggerAvatarUpload(): void {
    avatarInput.value?.click()
}

function handleAvatarUpload(event: Event): void {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    if (file) emit('uploadAvatar', file)
    input.value = ''
}

function handlePasswordSubmit(currentPassword: string, newPassword: string): void {
    emit('changePassword', currentPassword, newPassword)
}

function handleDeactivateSubmit(password: string, confirmText: string): void {
    emit('deactivate', password, confirmText)
}
</script>

<template>
    <div class="settings-stack">
        <v-alert v-if="error" type="error" variant="tonal">{{ error }}</v-alert>
        <v-alert v-if="success" type="success" variant="tonal">{{ success }}</v-alert>

        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-account-outline" color="primary" />个人资料</h3>
            <div class="settings-avatar-row">
                <v-avatar size="80"><v-img :src="profile.avatarUrl || undefined" /></v-avatar>
                <div>
                    <input ref="avatarInput" type="file" accept="image/*" hidden @change="handleAvatarUpload" />
                    <div class="d-flex flex-wrap ga-2">
                        <v-btn variant="tonal" color="on-surface" :loading="loading" @click="triggerAvatarUpload">
                            上传新头像
                        </v-btn>
                        <v-btn
                            variant="text"
                            color="error"
                            :disabled="loading || !profile.avatarUrl"
                            @click="emit('clearAvatar')"
                        >
                            清空头像
                        </v-btn>
                    </div>
                    <p>上传成功后将刷新个人资料。支持 JPG、PNG 格式。</p>
                </div>
            </div>
            <div class="settings-grid">
                <v-text-field v-model="nickname" label="昵称" />
                <v-text-field label="用户名" :model-value="profile.username" readonly class="readonly-field" />
                <v-text-field label="邮箱" :model-value="profile.email" readonly class="readonly-field" />
                <v-text-field label="角色" :model-value="profile.roleText" readonly class="readonly-field" />
                <v-text-field label="等级" :model-value="profile.levelText" readonly class="readonly-field" />
                <v-text-field label="状态" :model-value="profile.statusText" readonly class="readonly-field" />
            </div>
            <v-btn color="primary" :loading="loading" @click="emit('saveNickname', nickname)">保存资料</v-btn>
        </v-card>

        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-shield-lock-outline" color="primary" />账号安全</h3>
            <div class="password-action-row">
                <div>
                    <h4>登录密码</h4>
                    <p>定期修改密码有助于保护账号安全。</p>
                </div>
                <v-btn color="on-surface" variant="flat" prepend-icon="mdi-lock-reset" @click="passwordDialogOpen = true">
                    修改密码
                </v-btn>
            </div>
        </v-card>

        <v-card class="danger-card pa-5 pa-sm-7" variant="flat">
            <h3>注销账号</h3>
            <p>注销后账号将不可继续登录，但已发布内容和历史互动可能会保留。</p>
            <v-btn color="error" variant="tonal" prepend-icon="mdi-alert-outline" @click="deactivateDialogOpen = true">
                申请注销账号
            </v-btn>
        </v-card>

        <PasswordDialog
            v-model="passwordDialogOpen"
            :loading="loading"
            :error="error"
            :success="success"
            @submit="handlePasswordSubmit"
        />

        <DeactivateAccountDialog
            v-model="deactivateDialogOpen"
            :loading="loading"
            :error="error"
            @submit="handleDeactivateSubmit"
        />
    </div>
</template>
