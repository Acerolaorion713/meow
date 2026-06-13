<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import DeactivateAccountDialog from '@/components/profile/DeactivateAccountDialog.vue'
import ImageCropperDialog from '@/components/common/ImageCropperDialog.vue'
import PasswordDialog from '@/components/profile/PasswordDialog.vue'
import type { ProfileHeaderViewModel } from '@/types/profile'
import type { ImageCropperConfirmPayload } from '@/types/imageCropper'

const props = defineProps<{
    profile: ProfileHeaderViewModel
    loading: boolean
    error: string | null
    success: string | null
    avatarUrlDraft?: string | null
}>()

const emit = defineEmits<{
    saveProfile: [nickname: string]
    uploadAvatar: [file: File]
    clearAvatar: []
    changePassword: [currentPassword: string, newPassword: string]
    deactivate: [password: string, confirmText: string]
}>()

const nickname = ref(props.profile.displayName)
const avatarInput = ref<HTMLInputElement | null>(null)
const avatarCropOpen = ref(false)
const avatarCropFile = ref<File | null>(null)
const passwordDialogOpen = ref(false)
const deactivateDialogOpen = ref(false)
const avatarPreviewUrl = computed(() => props.avatarUrlDraft ?? props.profile.avatarUrl)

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
    if (file) {
        avatarCropFile.value = file
        avatarCropOpen.value = true
    }
    input.value = ''
}

function confirmAvatarCrop(payload: ImageCropperConfirmPayload): void {
    URL.revokeObjectURL(payload.previewUrl)
    emit('uploadAvatar', payload.file)
    avatarCropFile.value = null
}

function cancelAvatarCrop(): void {
    avatarCropFile.value = null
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
        <v-alert v-if="error" type="error" variant="tonal">当前设置暂不可用，请稍后再试。</v-alert>
        <v-alert v-if="success" type="success" variant="tonal">{{ success }}</v-alert>

        <v-card class="settings-card settings-profile-card pa-5 pa-sm-7" variant="flat">
            <div class="settings-section-heading">
                <h3><v-icon icon="mdi-account-outline" color="primary" />个人资料</h3>
                <p>完善个人信息，展示更好的自己</p>
            </div>
            <div class="settings-avatar-row">
                <v-avatar size="96" class="settings-avatar"><v-img :src="avatarPreviewUrl || undefined" /></v-avatar>
                <div>
                    <input ref="avatarInput" type="file" accept="image/*" hidden @change="handleAvatarUpload" />
                    <div class="d-flex flex-wrap ga-2">
                        <v-btn
                            variant="outlined"
                            color="primary"
                            prepend-icon="mdi-upload-outline"
                            class="settings-action-button settings-action-button--primary"
                            :loading="loading"
                            @click="triggerAvatarUpload"
                        >
                            上传新头像
                        </v-btn>
                        <v-btn
                            variant="outlined"
                            color="error"
                            prepend-icon="mdi-trash-can-outline"
                            class="settings-action-button settings-action-button--danger"
                            :disabled="loading || !avatarPreviewUrl"
                            @click="emit('clearAvatar')"
                        >
                            清空头像
                        </v-btn>
                    </div>
                    <p>上传后先在本页预览，点击保存资料后生效。支持 JPG、PNG 格式。</p>
                </div>
            </div>
            <div class="settings-grid">
                <v-text-field v-model="nickname" label="昵称" class="settings-field settings-field--editable" />
                <v-text-field label="用户名" :model-value="profile.username" readonly class="settings-field readonly-field" />
                <v-text-field label="邮箱" :model-value="profile.email" readonly class="settings-field readonly-field" />
                <v-text-field label="角色" :model-value="profile.roleText" readonly class="settings-field readonly-field" />
                <v-text-field label="等级" :model-value="profile.levelText" readonly class="settings-field readonly-field" />
                <v-text-field label="状态" :model-value="profile.statusText" readonly class="settings-field readonly-field" />
            </div>
            <v-btn
                color="primary"
                prepend-icon="mdi-content-save-outline"
                class="settings-save-button"
                :loading="loading"
                @click="emit('saveProfile', nickname)"
            >
                保存资料
            </v-btn>
        </v-card>

        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-shield-lock-outline" color="primary" />账号安全</h3>
            <div class="password-action-row">
                <div>
                    <h4>登录密码</h4>
                    <p>定期修改密码有助于保护账号安全。</p>
                </div>
                <v-btn
                    color="primary"
                    variant="outlined"
                    prepend-icon="mdi-lock-reset"
                    class="settings-action-button settings-action-button--primary"
                    @click="passwordDialogOpen = true"
                >
                    修改密码
                </v-btn>
            </div>
        </v-card>

        <v-card class="danger-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-alert-outline" />注销账号</h3>
            <p>注销后账号将不可继续登录，但已发布内容和历史互动可能会保留。</p>
            <v-btn
                color="error"
                variant="outlined"
                prepend-icon="mdi-trash-can-outline"
                class="settings-action-button settings-action-button--danger"
                @click="deactivateDialogOpen = true"
            >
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

        <ImageCropperDialog
            v-model="avatarCropOpen"
            :file="avatarCropFile"
            title="调整头像"
            confirm-text="使用头像"
            purpose="avatar"
            :aspect-ratio="1"
            :output-width="512"
            :output-height="512"
            circular-preview
            output-mime-type="image/png"
            :quality="0.92"
            @confirm="confirmAvatarCrop"
            @cancel="cancelAvatarCrop"
        />
    </div>
</template>
