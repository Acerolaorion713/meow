<script setup lang="ts">
import { ref } from 'vue'
import ImageCropperDialog from '@/components/common/ImageCropperDialog.vue'
import ProfileStats from '@/components/profile/ProfileStats.vue'
import type { ImageCropperConfirmPayload } from '@/types/imageCropper'
import type { ProfileDetailDialogType, ProfileHeaderViewModel, ProfileTab } from '@/types/profile'

defineProps<{
    profile: ProfileHeaderViewModel
    localCoverUrl: string | null
    coverError?: string | null
}>()

const emit = defineEmits<{
    editProfile: []
    uploadCover: [file: File]
    resetCover: []
    updateTab: [tab: ProfileTab]
    openStatDetail: [type: ProfileDetailDialogType]
}>()

const coverInput = ref<HTMLInputElement | null>(null)
const coverCropOpen = ref(false)
const coverCropFile = ref<File | null>(null)

function triggerCoverUpload(): void {
    coverInput.value?.click()
}

function handleCoverUpload(event: Event): void {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    if (file) {
        coverCropFile.value = file
        coverCropOpen.value = true
    }
    input.value = ''
}

function confirmCoverCrop(payload: ImageCropperConfirmPayload): void {
    URL.revokeObjectURL(payload.previewUrl)
    emit('uploadCover', payload.file)
    coverCropFile.value = null
}

function cancelCoverCrop(): void {
    coverCropFile.value = null
}
</script>

<template>
    <div class="profile-cover">
        <v-img v-if="localCoverUrl" :src="localCoverUrl" cover class="profile-cover-img" />
        <div class="profile-cover-upload">
            <input ref="coverInput" type="file" accept="image/*" hidden @change="handleCoverUpload" />
            <div class="d-flex ga-2">
                <v-btn
                    icon="mdi-camera-outline"
                    color="white"
                    variant="tonal"
                    class="profile-cover-button"
                    @click="triggerCoverUpload"
                />
                <v-btn
                    v-if="localCoverUrl"
                    icon="mdi-restore"
                    color="white"
                    variant="tonal"
                    class="profile-cover-button"
                    @click="emit('resetCover')"
                />
            </div>
            <div class="profile-cover-hint">
                本地封面：仅保存在当前设备，不会同步，也不会展示给其他用户。
            </div>
            <v-alert
                v-if="coverError"
                type="error"
                variant="tonal"
                density="compact"
                class="profile-cover-alert"
            >
                当前封面暂不可用，请稍后再试。
            </v-alert>
        </div>
    </div>

    <ImageCropperDialog
        v-model="coverCropOpen"
        :file="coverCropFile"
        title="调整个人中心背景"
        confirm-text="使用背景"
        purpose="profile-background"
        :aspect-ratio="4 / 1"
        :output-width="1600"
        :output-height="400"
        output-mime-type="image/jpeg"
        :quality="0.9"
        @confirm="confirmCoverCrop"
        @cancel="cancelCoverCrop"
    />

    <div class="profile-content">
        <v-card class="profile-summary-card pa-5 pa-sm-7" variant="flat">
            <div class="profile-summary">
                <div class="profile-avatar-wrap">
                    <v-avatar size="144" class="profile-avatar">
                        <v-img :src="profile.avatarUrl || undefined" />
                    </v-avatar>
                </div>

                <div class="profile-info">
                    <div class="profile-title-row">
                        <div>
                            <div class="profile-name-line">
                                <h1 class="meow-heading profile-name">{{ profile.displayName }}</h1>
                                <v-chip color="primary" size="small" variant="tonal">{{ profile.levelText }}</v-chip>
                                <v-chip color="warning" size="small" variant="tonal" prepend-icon="mdi-shield-account-outline">
                                    {{ profile.roleText }}
                                </v-chip>
                            </div>
                            <div class="profile-username">@{{ profile.username }}</div>
                        </div>
                        <v-btn
                            color="on-surface"
                            variant="flat"
                            prepend-icon="mdi-pencil-outline"
                            class="profile-edit-button"
                            @click="emit('editProfile')"
                        >
                            编辑资料
                        </v-btn>
                    </div>

                    <div class="profile-readonly-line">
                        <span>{{ profile.email }}</span>
                        <span>{{ profile.statusText }}</span>
                    </div>

                    <ProfileStats
                        :profile="profile"
                        @learning="emit('updateTab', 'learning')"
                        @saves="emit('updateTab', 'saves')"
                        @submissions="emit('updateTab', 'submissions')"
                        @detail="emit('openStatDetail', $event)"
                    />
                </div>
            </div>
        </v-card>
    </div>
</template>

<style scoped>
.profile-cover-alert {
    margin-top: 12px;
    max-width: min(360px, 100%);
}
</style>
