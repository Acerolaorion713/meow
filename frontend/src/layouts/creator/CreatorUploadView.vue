<script setup lang="ts">
import { computed, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CreatorBasicInfoForm from '@/components/creator/CreatorBasicInfoForm.vue'
import CreatorFlowFooter from '@/components/creator/CreatorFlowFooter.vue'
import CreatorUploadPanel from '@/components/creator/CreatorUploadPanel.vue'
import { useCreatorUpload } from '@/composables/useCreatorUpload'
import type { CreatorUploadCardViewModel, CreatorUploadForm } from '@/types/view-models/creatorUploadViewModel'
import '@/styles/creator.scss'

const router = useRouter()
const route = useRoute()
const { tutorialId, progress, status, transcode, simulateUpload, startTranscode, cancel } = useCreatorUpload()
const initialCommunityId = Number.parseInt(String(route.query.communityId ?? '3'), 10)
const initialCommunityName = String(route.query.communityName ?? 'Frontend')

const form = reactive<CreatorUploadForm>({
    title: 'RAG 全栈技术从基础到精进',
    summary: '从知识库到 AI 应用落地的完整教程草稿。',
    communityId: Number.isFinite(initialCommunityId) ? initialCommunityId : 3,
})

const communityItems = computed(() => {
    const fallback = [
        { title: 'Frontend', value: 3 },
        { title: 'AI 应用实验室', value: 4 },
    ]
    if (!Number.isFinite(initialCommunityId) || fallback.some((item) => item.value === initialCommunityId)) {
        return fallback
    }
    return [{ title: initialCommunityName, value: initialCommunityId }, ...fallback]
})

const uploadCards: CreatorUploadCardViewModel[] = [
    { title: 'Markdown 教程', purpose: 'SOURCE_MARKDOWN', required: false, icon: 'mdi-file-document-outline', hint: '上传 .md' },
    { title: '封面图', purpose: 'COVER', required: false, icon: 'mdi-image-outline', hint: '已上传' },
    { title: 'VTT 字幕', purpose: 'SUBTITLE', required: false, icon: 'mdi-subtitles-outline', hint: '上传 .vtt' },
]

const hasRequiredInfo = computed(() => Boolean(form.title.trim() && form.summary.trim() && form.communityId))
const hasReadyVideo = computed(() => status.value === 'COMPLETED' || transcode.value?.status === 'READY')
const canGoNext = computed(() => hasRequiredInfo.value && hasReadyVideo.value)

async function uploadVideo(): Promise<void> {
    await simulateUpload('PRIMARY_VIDEO', 'mock-video.mp4')
    await startTranscode(501)
}

function uploadAsset(purpose: CreatorUploadCardViewModel['purpose'], filename: string): void {
    void simulateUpload(purpose, filename)
}
</script>

<template>
    <v-container class="creator-page creator-page--flow" fluid>
        <v-row class="creator-step-grid">
            <v-col cols="12" md="6">
                <CreatorBasicInfoForm :form="form" :community-items="communityItems" @update:form="Object.assign(form, $event)" />
            </v-col>

            <v-col cols="12" md="6">
                <CreatorUploadPanel
                    :progress="progress"
                    :status="status"
                    :transcode="transcode"
                    :upload-cards="uploadCards"
                    @upload-video="uploadVideo"
                    @upload-asset="uploadAsset"
                    @cancel="cancel"
                />
            </v-col>
        </v-row>

        <CreatorFlowFooter :can-go-next="canGoNext" @back="router.push('/creator')" @next="router.push(`/creator/${tutorialId}/edit`)" />
    </v-container>
</template>
