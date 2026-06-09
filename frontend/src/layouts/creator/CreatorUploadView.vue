<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCommunityPageApi } from '@/api/community'
import { creatorRepository } from '@/api/creator'
import CreatorBasicInfoForm from '@/components/creator/CreatorBasicInfoForm.vue'
import CreatorFlowFooter from '@/components/creator/CreatorFlowFooter.vue'
import CreatorUploadPanel from '@/components/creator/CreatorUploadPanel.vue'
import { useCreatorUpload } from '@/composables/creator'
import { ApiRequestError } from '@/utils/api'
import type { CreatorUploadCardViewModel, CreatorUploadForm } from '@/types/creator'
import '@/styles/creator.scss'

const router = useRouter()
const route = useRoute()
const {
    tutorialId,
    detail,
    loading,
    error: detailError,
    primaryVideoId,
    progress,
    status,
    uploadError,
    transcode,
    transcodeLoading,
    transcodePolling,
    transcodeError,
    loadDetail,
    uploadFile,
    startTranscode,
    cancel,
} = useCreatorUpload()
const initialCommunityId = Number.parseInt(String(route.query.communityId ?? ''), 10)
const initialCommunityName = String(route.query.communityName ?? '')
const communitiesLoading = ref(false)
const communityItems = ref<{ title: string; value: number }[]>([])

const form = reactive<CreatorUploadForm>({
    title: '',
    summary: '',
    communityId: Number.isFinite(initialCommunityId) ? initialCommunityId : 0,
})
const draftSaved = ref(false)
const restoredFormDraft = ref(false)
const restoredVideoDraft = ref(false)
const videoInputRef = ref<HTMLInputElement | null>(null)
const assetInputRef = ref<HTMLInputElement | null>(null)
const pendingAssetPurpose = ref<CreatorUploadCardViewModel['purpose'] | null>(null)
const uploadedVideoFileName = ref<string | null>(null)
const actionError = ref<string | null>(null)
const assetSlotStates = reactive<Partial<Record<CreatorUploadCardViewModel['purpose'], NonNullable<CreatorUploadCardViewModel['state']>>>>({})

const resolvedCommunityItems = computed(() => {
    const fallback = [
        { title: 'Frontend', value: 3 },
        { title: 'AI 应用实验室', value: 4 },
    ]
    if (communityItems.value.length > 0) {
        return communityItems.value
    }
    if (detail.value?.community && !fallback.some((item) => String(item.value) === String(detail.value?.community.id))) {
        return [{ title: detail.value.community.name, value: Number(detail.value.community.id) }, ...fallback]
    }
    if (!Number.isFinite(initialCommunityId) || fallback.some((item) => item.value === initialCommunityId)) {
        return fallback
    }
    return [{ title: initialCommunityName || `社区 ${String(initialCommunityId)}`, value: initialCommunityId }, ...fallback]
})

const uploadCards = computed<CreatorUploadCardViewModel[]>(() => [
    {
        title: 'Markdown 教程',
        purpose: 'SOURCE_MARKDOWN',
        required: false,
        icon: 'mdi-file-document-outline',
        hint: detail.value?.hasSource || assetSlotStates.SOURCE_MARKDOWN === 'READY' ? '已上传，可替换' : '上传 .md',
        state: assetSlotStates.SOURCE_MARKDOWN ?? (detail.value?.hasSource ? 'READY' : 'EMPTY'),
    },
    {
        title: '封面图',
        purpose: 'COVER',
        required: false,
        icon: 'mdi-image-outline',
        hint: detail.value?.coverUrl || assetSlotStates.COVER === 'READY' ? '已上传，可替换' : '上传封面',
        state: assetSlotStates.COVER ?? (detail.value?.coverUrl ? 'READY' : 'EMPTY'),
    },
    {
        title: 'VTT 字幕',
        purpose: 'SUBTITLE',
        required: false,
        icon: 'mdi-subtitles-outline',
        hint: detail.value?.hasSubtitle || assetSlotStates.SUBTITLE === 'READY' ? '已上传，可替换' : '上传 .vtt',
        state: assetSlotStates.SUBTITLE ?? (detail.value?.hasSubtitle ? 'READY' : 'EMPTY'),
    },
])

const hasRequiredInfo = computed(() => Boolean(form.title.trim() && form.summary.trim() && form.communityId))
const draftKey = computed(() => `meow:creator:upload-draft:${tutorialId.value}`)
const effectiveStatus = computed(() => (restoredVideoDraft.value && status.value === 'IDLE' ? 'COMPLETED' : status.value))
const isTranscoding = computed(() => transcodeLoading.value || transcodePolling.value)
const hasReadyVideo = computed(() => {
    const currentDetail = detail.value
    const currentTranscode = transcode.value
    return (
        restoredVideoDraft.value ||
        currentDetail?.primaryVideo?.status === 'READY' ||
        currentTranscode?.videoStatus === 'READY' ||
        currentTranscode?.status === 'READY'
    )
})
const canGoNext = computed(() => hasRequiredInfo.value && hasReadyVideo.value)
const isPublishedApproved = computed(() => {
    const current = detail.value
    return current !== null && current.status === 'PUBLISHED' && current.reviewStatus === 'APPROVED'
})
const canEnterEditMode = computed(() => !detail.value || (detail.value.status === 'DRAFT' && ['DRAFT', 'REJECTED', 'WITHDRAWN'].includes(detail.value.reviewStatus)) || isPublishedApproved.value)
const uploadDisabled = computed(() => loading.value || isTranscoding.value || !tutorialId.value || !detail.value || primaryVideoId.value == null || !canEnterEditMode.value)

function displayError(caught: unknown, fallback: string): string {
    return caught instanceof ApiRequestError || caught instanceof Error ? caught.message : fallback
}

function applyDetailToForm(): void {
    if (!detail.value || restoredFormDraft.value) return
    form.title = detail.value.title
    form.summary = detail.value.summary
    form.communityId = Number(detail.value.community.id)
}

async function loadCommunities(): Promise<void> {
    communitiesLoading.value = true
    try {
        const page = await getCommunityPageApi({ view: 'ALL', page: 1, size: 100 })
        communityItems.value = page.items.map((community) => ({
            title: community.name,
            value: community.id,
        }))
        if (!communityItems.value.some((item) => item.value === form.communityId) && detail.value?.community) {
            communityItems.value = [
                { title: detail.value.community.name, value: Number(detail.value.community.id) },
                ...communityItems.value,
            ]
        }
    } finally {
        communitiesLoading.value = false
    }
}

async function reloadUploadDetail(): Promise<void> {
    await loadDetail()
    applyDetailToForm()
}

onMounted(async () => {
    await reloadUploadDetail()
    await loadCommunities()

    const raw = window.localStorage.getItem(draftKey.value)
    if (!raw) return

    try {
        const draft = JSON.parse(raw) as Partial<CreatorUploadForm> & { videoReady?: boolean }
        Object.assign(form, {
            title: typeof draft.title === 'string' ? draft.title : form.title,
            summary: typeof draft.summary === 'string' ? draft.summary : form.summary,
            communityId: typeof draft.communityId === 'number' ? draft.communityId : form.communityId,
        })
        restoredFormDraft.value = typeof draft.title === 'string' || typeof draft.summary === 'string'
        restoredVideoDraft.value = draft.videoReady === true
    } catch {
        window.localStorage.removeItem(draftKey.value)
    }
})

function uploadVideo(): void {
    if (uploadDisabled.value) return
    restoredVideoDraft.value = false
    videoInputRef.value?.click()
}

function uploadAsset(purpose: CreatorUploadCardViewModel['purpose']): void {
    if (uploadDisabled.value) return
    pendingAssetPurpose.value = purpose
    assetInputRef.value?.click()
}

async function handleVideoSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    input.value = ''
    if (!file) return
    restoredVideoDraft.value = false
    actionError.value = null
    try {
        await uploadFile('PRIMARY_VIDEO', file)
        uploadedVideoFileName.value = file.name
        if (primaryVideoId.value == null) return
        await startTranscode(primaryVideoId.value)
    } catch (caught) {
        actionError.value = displayError(caught, '视频上传或转码启动失败，请稍后重试')
    }
}

async function handleAssetSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    const purpose = pendingAssetPurpose.value
    input.value = ''
    pendingAssetPurpose.value = null
    if (!file || !purpose) return
    actionError.value = null
    assetSlotStates[purpose] = 'UPLOADING'
    try {
        await uploadFile(purpose, file)
        assetSlotStates[purpose] = 'READY'
    } catch (caught) {
        assetSlotStates[purpose] = 'FAILED'
        actionError.value = displayError(caught, '素材上传失败，请稍后重试')
    }
}

async function saveDraft(): Promise<void> {
    actionError.value = null
    try {
        detail.value = await creatorRepository.updateTutorial(tutorialId.value, {
            title: form.title,
            summary: form.summary,
            communityId: form.communityId,
        })
    } catch (caught) {
        actionError.value = displayError(caught, '草稿保存失败，请稍后重试')
        return
    }
    window.localStorage.setItem(
        draftKey.value,
        JSON.stringify({
            title: form.title,
            summary: form.summary,
            communityId: form.communityId,
            videoReady: hasReadyVideo.value,
        }),
    )
    draftSaved.value = true
    window.setTimeout(() => {
        draftSaved.value = false
    }, 1600)
}

function cancelVideo(): void {
    restoredVideoDraft.value = false
    cancel()
    const raw = window.localStorage.getItem(draftKey.value)
    if (!raw) return

    try {
        const draft = JSON.parse(raw) as Record<string, unknown>
        draft.videoReady = false
        window.localStorage.setItem(draftKey.value, JSON.stringify(draft))
    } catch {
        window.localStorage.removeItem(draftKey.value)
    }
}
</script>

<template>
    <v-container class="creator-page creator-page--flow" fluid>
        <v-alert v-if="isPublishedApproved" type="warning" variant="tonal" class="mb-4">
            该教程已发布。保存修改后，教程会暂时从公开页面下架，并需要重新提交审核。
        </v-alert>
        <v-alert v-else-if="detail && !canEnterEditMode" type="warning" variant="tonal" class="mb-4">
            当前状态不可编辑：{{ detail.status }} / {{ detail.reviewStatus }}
        </v-alert>
        <v-row class="creator-step-grid">
            <v-col cols="12" md="6">
                <CreatorBasicInfoForm
                    :form="form"
                    :communities-loading="communitiesLoading"
                    :community-items="resolvedCommunityItems"
                    @update:form="Object.assign(form, $event)"
                />
            </v-col>

            <v-col cols="12" md="6">
                <input ref="videoInputRef" class="d-none" type="file" accept="video/mp4,video/quicktime,video/webm" @change="handleVideoSelected" />
                <input ref="assetInputRef" class="d-none" type="file" accept=".md,.vtt,image/png,image/jpeg" @change="handleAssetSelected" />
                <CreatorUploadPanel
                    :progress="progress"
                    :status="effectiveStatus"
                    :disabled="uploadDisabled"
                    :upload-error="uploadError"
                    :video-file-name="uploadedVideoFileName"
                    :transcode="transcode"
                    :transcode-loading="transcodeLoading"
                    :transcode-polling="transcodePolling"
                    :transcode-error="transcodeError"
                    :upload-cards="uploadCards"
                    @upload-video="uploadVideo"
                    @upload-asset="uploadAsset"
                    @cancel="cancelVideo"
                />
            </v-col>
        </v-row>

        <v-alert v-if="detailError" type="warning" variant="tonal" class="mt-4">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>当前投稿信息暂时无法完整加载。</span>
                <v-btn variant="text" color="warning" @click="reloadUploadDetail">重试</v-btn>
            </div>
        </v-alert>

        <v-alert v-if="actionError" type="warning" variant="tonal" class="mt-4">
            {{ actionError }}
        </v-alert>

        <v-alert v-if="draftSaved" class="creator-draft-toast" type="success" variant="tonal" density="compact">
            草稿已保存，返回后会保留当前基础信息和视频状态。
        </v-alert>

        <CreatorFlowFooter
            :can-go-next="canGoNext"
            :save-disabled="!canEnterEditMode"
            @back="router.push('/creator')"
            @save="saveDraft"
            @next="router.push(`/creator/${tutorialId}/edit`)"
        />
    </v-container>
</template>
