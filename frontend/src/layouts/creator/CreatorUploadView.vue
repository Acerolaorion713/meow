<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCommunityPageApi } from '@/api/community'
import { creatorRepository } from '@/api/creator'
import ImageCropperDialog from '@/components/common/ImageCropperDialog.vue'
import CreatorBasicInfoForm from '@/components/creator/CreatorBasicInfoForm.vue'
import CreatorFlowFooter from '@/components/creator/CreatorFlowFooter.vue'
import CreatorUploadPanel from '@/components/creator/CreatorUploadPanel.vue'
import { useCreatorUpload } from '@/composables/creator'
import { ApiRequestError } from '@/utils/api'
import {
    clearCreatorDraftStep,
    canDeleteCreatorDraft,
    isCreatorWithdrawRequired,
    resolveCreatorDraftEntryStep,
    resolveCreatorStepRoute,
    TEMP_CREATOR_SUMMARY,
    TEMP_CREATOR_TITLE,
    writeCreatorDraftStep,
} from '@/utils/creatorFlow'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { ImageCropperConfirmPayload } from '@/types/imageCropper'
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
const coverInputRef = ref<HTMLInputElement | null>(null)
const pendingAssetPurpose = ref<CreatorUploadCardViewModel['purpose'] | null>(null)
const uploadedVideoFileName = ref<string | null>(null)
const uploadedAssetFileNames = reactive<Partial<Record<CreatorUploadCardViewModel['purpose'], string>>>({})
const clearedAssetSlots = reactive<Partial<Record<CreatorUploadCardViewModel['purpose'], boolean>>>({})
const restoredAssetDrafts = reactive<Partial<Record<CreatorUploadCardViewModel['purpose'], boolean>>>({})
const videoCleared = ref(false)
const coverCropOpen = ref(false)
const coverCropFile = ref<File | null>(null)
const actionError = ref<string | null>(null)
const savingDraft = ref(false)
const continuing = ref(false)
const videoRequiredDialog = ref(false)
const assetSlotStates = reactive<Partial<Record<CreatorUploadCardViewModel['purpose'], NonNullable<CreatorUploadCardViewModel['state']>>>>({})
const removeDialog = reactive<{
    show: boolean
    target: 'video' | CreatorUploadCardViewModel['purpose'] | null
}>({
    show: false,
    target: null,
})
const draftActionDialog = reactive<{
    show: boolean
    kind: 'withdraw' | 'delete'
    loading: boolean
}>({
    show: false,
    kind: 'withdraw',
    loading: false,
})

const videoPreviewUrl = computed(() => {
    const poster = currentTranscode.value?.posterUrl ?? detail.value?.primaryVideo?.posterUrl
    return poster ? resolveFileUrl(poster) : null
})
const currentTranscode = computed(() => {
    const current = transcode.value
    if (!current || primaryVideoId.value == null) return null
    return String(current.videoId) === String(primaryVideoId.value) ? current : null
})
const customCoverUrl = computed(() => {
    if (clearedAssetSlots.COVER) return null
    return detail.value?.coverUrl ? resolveFileUrl(detail.value.coverUrl) : null
})
const hasSourceAsset = computed(() => !clearedAssetSlots.SOURCE_MARKDOWN && (Boolean(detail.value?.hasSource) || restoredAssetDrafts.SOURCE_MARKDOWN === true))
const hasSubtitleAsset = computed(() => {
    if (clearedAssetSlots.SUBTITLE) return false
    return (
        Boolean(detail.value?.hasSubtitle) ||
        restoredAssetDrafts.SUBTITLE === true ||
        Boolean(detail.value?.tracks?.some((track) => track.kind === 'SUBTITLE' && (track.rawUrl || track.vttUrl || track.url || track.status === 'UPLOADED' || track.status === 'READY')))
    )
})
const hasCustomCover = computed(() => Boolean(customCoverUrl.value))
const removeDialogCopy = computed(() => {
    if (removeDialog.target === 'video') {
        return {
            title: '确认移除当前视频？',
            message: '移除后需要重新上传视频，并等待转码完成。',
        }
    }
    if (removeDialog.target === 'COVER') {
        return {
            title: '确认移除当前自定义封面？',
            message: '移除后将不再使用自定义封面，发布时默认使用视频首帧。',
        }
    }
    if (removeDialog.target === 'SOURCE_MARKDOWN') {
        return {
            title: '确认移除 Markdown 教程？',
            message: '移除后需要重新上传或在下一步重新编辑教程内容。',
        }
    }
    return {
        title: '确认移除 VTT 字幕？',
        message: '移除后该教程将不会显示字幕轨道。',
    }
})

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
        hint: assetSlotStates.SOURCE_MARKDOWN === 'READY' || hasSourceAsset.value ? '文件名：' : '上传 .md',
        fileName: uploadedAssetFileNames.SOURCE_MARKDOWN ?? (hasSourceAsset.value ? '已上传 Markdown 文件' : null),
        state: assetSlotStates.SOURCE_MARKDOWN ?? (hasSourceAsset.value ? 'READY' : 'EMPTY'),
    },
    {
        title: '封面图',
        purpose: 'COVER',
        required: false,
        icon: 'mdi-image-outline',
        hint: assetSlotStates.COVER === 'READY' || hasCustomCover.value ? '已上传自定义封面' : '发布后默认使用视频首帧',
        fileName: uploadedAssetFileNames.COVER ?? (hasCustomCover.value ? '自定义封面' : null),
        previewUrl: customCoverUrl.value,
        state: assetSlotStates.COVER ?? (hasCustomCover.value ? 'READY' : 'EMPTY'),
    },
    {
        title: 'VTT 字幕',
        purpose: 'SUBTITLE',
        required: false,
        icon: 'mdi-subtitles-outline',
        hint: assetSlotStates.SUBTITLE === 'READY' || hasSubtitleAsset.value ? '文件名：' : '上传 .vtt',
        fileName: uploadedAssetFileNames.SUBTITLE ?? (hasSubtitleAsset.value ? '已上传 VTT 文件' : null),
        state: assetSlotStates.SUBTITLE ?? (hasSubtitleAsset.value ? 'READY' : 'EMPTY'),
    },
])

const hasRequiredInfo = computed(() => Boolean(form.title.trim() && form.summary.trim() && form.communityId))
const draftKey = computed(() => `meow:creator:upload-draft:${tutorialId.value}`)
const effectiveStatus = computed(() => (restoredVideoDraft.value && status.value === 'IDLE' ? 'COMPLETED' : status.value))
const isTranscoding = computed(() => transcodeLoading.value || transcodePolling.value)
const hasReadyVideo = computed(() => {
    const currentDetail = detail.value
    const current = currentTranscode.value
    if (videoCleared.value) return false
    return (
        (currentDetail?.primaryVideo?.status === 'READY' && Boolean(currentDetail.primaryVideo.playbackUrl ?? currentDetail.primaryVideo.posterUrl)) ||
        ((current?.videoStatus === 'READY' || current?.status === 'READY') && Boolean(current.playbackUrl ?? current.posterUrl))
    )
})
const canGoNext = computed(() => canEnterEditMode.value && !savingDraft.value && !continuing.value)
const withdrawRequired = computed(() => isCreatorWithdrawRequired(detail.value))
const withdrawRequiredMessage = computed(() => {
    if (detail.value?.reviewStatus === 'REJECTED') return '该投稿未通过审核，需先撤回草稿后才能继续编辑。'
    if (detail.value?.reviewStatus === 'PENDING_REVIEW') return '该投稿正在审核中，需先撤回草稿后才能继续编辑。'
    return '该作品已通过或已发布，需先撤回为草稿后才能继续编辑。'
})
const canEnterEditMode = computed(() => !detail.value || (detail.value.status === 'DRAFT' && ['DRAFT', 'WITHDRAWN'].includes(detail.value.reviewStatus)))
const canDeleteDraft = computed(() => canDeleteCreatorDraft(detail.value))
const uploadDisabled = computed(() => loading.value || isTranscoding.value || !tutorialId.value || !detail.value || primaryVideoId.value == null || !canEnterEditMode.value)

function displayError(caught: unknown, fallback: string): string {
    return caught instanceof ApiRequestError || caught instanceof Error ? caught.message : fallback
}

function applyDetailToForm(): void {
    if (!detail.value || restoredFormDraft.value) return
    form.title = detail.value.title === TEMP_CREATOR_TITLE ? '' : detail.value.title
    form.summary = detail.value.summary === TEMP_CREATOR_SUMMARY ? '' : detail.value.summary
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
    const entryStep = resolveCreatorDraftEntryStep(detail.value)
    if (detail.value && (entryStep === 'READONLY' || entryStep === 'PUBLIC_VIEW')) {
        await router.replace(resolveCreatorStepRoute(tutorialId.value, 'READONLY'))
        return
    }
    if (tutorialId.value) {
        writeCreatorDraftStep(tutorialId.value, 'UPLOAD')
    }
}

function persistUploadDraft(): void {
    window.localStorage.setItem(
        draftKey.value,
        JSON.stringify({
            title: form.title,
            summary: form.summary,
            communityId: form.communityId,
            videoReady: hasReadyVideo.value,
            sourceUploaded: hasSourceAsset.value,
            subtitleUploaded: hasSubtitleAsset.value,
        }),
    )
}

onMounted(async () => {
    await reloadUploadDetail()
    await loadCommunities()

    const raw = window.localStorage.getItem(draftKey.value)
    if (!raw) return

    try {
        const draft = JSON.parse(raw) as Partial<CreatorUploadForm> & { videoReady?: boolean; sourceUploaded?: boolean; subtitleUploaded?: boolean }
        Object.assign(form, {
            title: typeof draft.title === 'string' ? draft.title : form.title,
            summary: typeof draft.summary === 'string' ? draft.summary : form.summary,
            communityId: typeof draft.communityId === 'number' ? draft.communityId : form.communityId,
        })
        restoredFormDraft.value = typeof draft.title === 'string' || typeof draft.summary === 'string'
        restoredVideoDraft.value = draft.videoReady === true
        restoredAssetDrafts.SOURCE_MARKDOWN = draft.sourceUploaded === true
        restoredAssetDrafts.SUBTITLE = draft.subtitleUploaded === true
    } catch {
        window.localStorage.removeItem(draftKey.value)
    }
})

function uploadVideo(): void {
    if (uploadDisabled.value) return
    if (hasReadyVideo.value || status.value === 'COMPLETED') return
    restoredVideoDraft.value = false
    videoInputRef.value?.click()
}

function uploadAsset(purpose: CreatorUploadCardViewModel['purpose']): void {
    if (uploadDisabled.value) return
    const state = uploadCards.value.find((item) => item.purpose === purpose)?.state ?? 'EMPTY'
    if (state === 'READY' || state === 'UPLOADING') return
    if (purpose === 'COVER') {
        coverInputRef.value?.click()
        return
    }
    pendingAssetPurpose.value = purpose
    assetInputRef.value?.click()
}

async function handleVideoSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    input.value = ''
    if (!file) return
    await uploadVideoFile(file)
}

async function uploadVideoFile(file: File): Promise<void> {
    restoredVideoDraft.value = false
    videoCleared.value = false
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
    await uploadAssetFile(purpose, file)
}

async function handleDroppedAsset(purpose: CreatorUploadCardViewModel['purpose'], file: File): Promise<void> {
    if (purpose === 'COVER') {
        coverCropFile.value = file
        coverCropOpen.value = true
        return
    }
    await uploadAssetFile(purpose, file)
}

function handleCoverSelected(event: Event): void {
    const input = event.target as HTMLInputElement
    const file = input.files?.[0]
    input.value = ''
    if (!file) return
    coverCropFile.value = file
    coverCropOpen.value = true
}

async function confirmCoverCrop(payload: ImageCropperConfirmPayload): Promise<void> {
    URL.revokeObjectURL(payload.previewUrl)
    coverCropFile.value = null
    coverCropOpen.value = false
    await uploadAssetFile('COVER', payload.file)
}

function cancelCoverCrop(): void {
    coverCropFile.value = null
}

async function uploadAssetFile(purpose: CreatorUploadCardViewModel['purpose'], file: File): Promise<void> {
    actionError.value = null
    clearedAssetSlots[purpose] = false
    assetSlotStates[purpose] = 'UPLOADING'
    uploadedAssetFileNames[purpose] = file.name
    try {
        await uploadFile(purpose, file)
        assetSlotStates[purpose] = 'READY'
        restoredAssetDrafts[purpose] = true
        persistUploadDraft()
    } catch (caught) {
        assetSlotStates[purpose] = 'FAILED'
        actionError.value = displayError(caught, '素材上传失败，请稍后重试')
    }
}

async function saveDraft(): Promise<boolean> {
    actionError.value = null
    if (savingDraft.value) return false
    savingDraft.value = true
    try {
        detail.value = await creatorRepository.updateTutorial(tutorialId.value, {
            title: form.title,
            summary: form.summary,
            communityId: form.communityId,
        })
    } catch (caught) {
        actionError.value = displayError(caught, '草稿保存失败，请稍后重试')
        return false
    } finally {
        savingDraft.value = false
    }
    persistUploadDraft()
    draftSaved.value = true
    window.setTimeout(() => {
        draftSaved.value = false
    }, 1600)
    return true
}

async function goNext(): Promise<void> {
    if (continuing.value || !canEnterEditMode.value) return
    if (!hasRequiredInfo.value) {
        actionError.value = '请先填写标题、简介和社区。'
        return
    }
    if (!hasReadyVideo.value) {
        videoRequiredDialog.value = true
        return
    }
    continuing.value = true
    const saved = await saveDraft()
    continuing.value = false
    if (!saved) return
    writeCreatorDraftStep(tutorialId.value, 'EDIT')
    await router.push(resolveCreatorStepRoute(tutorialId.value, 'EDIT'))
}

function cancelVideo(): void {
    restoredVideoDraft.value = false
    uploadedVideoFileName.value = null
    videoCleared.value = true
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

function removeAsset(purpose: CreatorUploadCardViewModel['purpose']): void {
    if (assetSlotStates[purpose] === 'UPLOADING') return
    removeDialog.target = purpose
    removeDialog.show = true
}

function removeVideo(): void {
    if (status.value === 'UPLOADING' || isTranscoding.value) return
    removeDialog.target = 'video'
    removeDialog.show = true
}

function confirmRemoveAsset(): void {
    const target = removeDialog.target
    removeDialog.show = false
    removeDialog.target = null
    if (!target) return
    if (target === 'video') {
        cancelVideo()
        return
    }
    clearedAssetSlots[target] = true
    assetSlotStates[target] = undefined
    uploadedAssetFileNames[target] = undefined
    restoredAssetDrafts[target] = false
    persistUploadDraft()
}

function openDraftAction(kind: 'withdraw' | 'delete'): void {
    draftActionDialog.kind = kind
    draftActionDialog.show = true
}

async function confirmDraftAction(): Promise<void> {
    if (!tutorialId.value) return
    draftActionDialog.loading = true
    actionError.value = null
    try {
        if (draftActionDialog.kind === 'withdraw') {
            await creatorRepository.withdrawReview(tutorialId.value)
            clearCreatorDraftStep(tutorialId.value)
            detail.value = await creatorRepository.getTutorial(tutorialId.value)
            draftActionDialog.show = false
            await router.replace(resolveCreatorStepRoute(tutorialId.value, 'UPLOAD'))
            return
        }
        await creatorRepository.deleteDraft(tutorialId.value)
        clearCreatorDraftStep(tutorialId.value)
        draftActionDialog.show = false
        await router.replace('/creator')
    } catch (caught) {
        actionError.value = displayError(caught, draftActionDialog.kind === 'withdraw' ? '当前暂时无法撤回，请稍后再试' : '当前暂时无法删除草稿，请稍后再试')
    } finally {
        draftActionDialog.loading = false
    }
}
</script>

<template>
    <v-container class="creator-page creator-page--flow" fluid>
        <v-alert v-if="withdrawRequired" type="warning" variant="tonal" class="mb-4">
            <div class="d-flex align-center justify-space-between ga-4">
                <div>
                    <strong>{{ withdrawRequiredMessage }}</strong>
                    <div v-if="detail?.rejectedReason" class="mt-1">原因：{{ detail.rejectedReason }}</div>
                </div>
                <div class="d-flex ga-2">
                    <v-btn color="warning" variant="flat" @click="openDraftAction('withdraw')">撤回草稿</v-btn>
                    <v-btn v-if="canDeleteDraft" color="error" variant="tonal" @click="openDraftAction('delete')">删除草稿</v-btn>
                </div>
            </div>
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
                <input ref="assetInputRef" class="d-none" type="file" accept=".md,.vtt" @change="handleAssetSelected" />
                <input ref="coverInputRef" class="d-none" type="file" accept="image/png,image/jpeg,image/webp" @change="handleCoverSelected" />
                <CreatorUploadPanel
                    :progress="progress"
                    :status="effectiveStatus"
                    :disabled="uploadDisabled"
                    :upload-error="uploadError"
                    :video-file-name="uploadedVideoFileName"
                    :video-cleared="videoCleared"
                    :primary-video-status="detail?.primaryVideo?.status ?? 'EMPTY'"
                    :primary-video-source-url="detail?.primaryVideo?.sourceUrl ?? null"
                    :primary-video-playback-url="detail?.primaryVideo?.playbackUrl ?? null"
                    :video-preview-url="videoPreviewUrl"
                    :transcode="currentTranscode"
                    :transcode-loading="transcodeLoading"
                    :transcode-polling="transcodePolling"
                    :transcode-error="transcodeError"
                    :upload-cards="uploadCards"
                    @upload-video="uploadVideo"
                    @upload-video-file="uploadVideoFile"
                    @upload-asset="uploadAsset"
                    @upload-asset-file="handleDroppedAsset"
                    @remove-video="removeVideo"
                    @remove-asset="removeAsset"
                />
            </v-col>
        </v-row>

        <ImageCropperDialog
            v-model="coverCropOpen"
            :file="coverCropFile"
            title="裁剪教程封面"
            confirm-text="使用封面"
            purpose="tutorial-cover"
            :aspect-ratio="16 / 9"
            :output-width="1280"
            :output-height="720"
            output-mime-type="image/jpeg"
            :quality="0.9"
            @confirm="confirmCoverCrop"
            @cancel="cancelCoverCrop"
        />

        <v-dialog v-model="removeDialog.show" max-width="460">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>{{ removeDialogCopy.title }}</v-card-title>
                <v-card-text>{{ removeDialogCopy.message }}</v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" @click="removeDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" @click="confirmRemoveAsset">确认移除</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-dialog v-model="videoRequiredDialog" max-width="430">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>视频尚未上传或未处理完成</v-card-title>
                <v-card-text>请先上传视频，并等待转码完成后再继续编辑。</v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn color="primary" variant="flat" @click="videoRequiredDialog = false">知道了</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-dialog v-model="draftActionDialog.show" max-width="460">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>{{ draftActionDialog.kind === 'withdraw' ? '确认撤回这个未通过的投稿？' : '确认删除这个草稿？' }}</v-card-title>
                <v-card-text>
                    <template v-if="draftActionDialog.kind === 'withdraw'">
                        撤回后，该投稿将回到可编辑状态。你可以修改内容后重新提交审核。
                    </template>
                    <template v-else>
                        删除后，该投稿将从创作中心列表中移除。已上传的视频、封面、Markdown 和字幕将不再作为该投稿内容使用。
                    </template>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="draftActionDialog.loading" @click="draftActionDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="draftActionDialog.loading" @click="confirmDraftAction">{{ draftActionDialog.kind === 'withdraw' ? '确认撤回' : '确认删除' }}</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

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
            :save-disabled="!canEnterEditMode || savingDraft"
            :next-loading="continuing"
            @back="router.push('/creator')"
            @save="saveDraft"
            @next="goNext"
        />
    </v-container>
</template>
