<script setup lang="ts">
import { computed, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useCreatorUpload } from '@/composables/useCreatorUpload'
import type { UploadPurpose } from '@/types/creator'
import '@/styles/creator.scss'

const router = useRouter()
const { tutorialId, progress, status, transcode, simulateUpload, startTranscode, cancel } = useCreatorUpload()

const form = reactive({
    title: 'RAG 全栈技术从基础到精通',
    summary: '从知识库到 AI 应用落地的完整教程草稿。',
    communityId: 3,
})

const uploadCards: { title: string; purpose: UploadPurpose; required: boolean; icon: string; hint: string }[] = [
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
</script>

<template>
    <v-container class="creator-page creator-page--flow" fluid>
        <v-row class="creator-step-grid">
            <v-col cols="12" md="6">
                <v-card class="creator-flow-card" variant="flat">
                    <h2>基础信息</h2>
                    <label>标题 <span>*</span></label>
                    <v-text-field v-model="form.title" class="creator-md-field" hide-details variant="outlined" density="comfortable" />
                    <label>简介 <span>*</span></label>
                    <v-textarea v-model="form.summary" class="creator-md-field" hide-details variant="outlined" rows="6" />
                    <label>所属社区 <span>*</span></label>
                    <v-select
                        v-model="form.communityId"
                        :items="[{ title: 'Frontend', value: 3 }, { title: 'AI 应用实验室', value: 4 }]"
                        class="creator-md-field"
                        hide-details
                        variant="outlined"
                    />
                </v-card>
            </v-col>

            <v-col cols="12" md="6">
                <v-card class="creator-flow-card" variant="flat">
                    <h2>素材上传</h2>
                    <label>视频文件 <span>*</span></label>
                    <button class="creator-video-drop" type="button" @click="uploadVideo">
                        <v-icon icon="mdi-video-outline" size="34" />
                        <strong>{{ status === 'COMPLETED' ? '视频已选择（mock-video.mp4）' : '点击模拟上传视频' }}</strong>
                        <small>支持 mp4 / mov / webm，上传后会模拟转码</small>
                        <v-progress-linear v-if="status === 'UPLOADING'" :model-value="progress" height="6" rounded />
                    </button>

                    <div class="creator-upload-mini-grid">
                        <button v-for="item in uploadCards" :key="item.purpose" class="creator-mini-upload" type="button" @click="simulateUpload(item.purpose, `${item.purpose}.mock`)">
                            <v-icon :icon="item.icon" size="26" />
                            <strong>{{ item.title }} <span v-if="!item.required">（可选）</span></strong>
                            <small>{{ item.hint }}</small>
                        </button>
                    </div>

                    <v-alert v-if="transcode" class="mt-4" :type="transcode.status === 'READY' ? 'success' : 'info'" variant="tonal" density="compact">
                        {{ transcode.pipeline?.message }} · {{ transcode.pipeline?.progress }}%
                    </v-alert>
                    <v-btn v-if="status !== 'IDLE'" class="mt-2" variant="text" color="error" @click="cancel">取消上传</v-btn>
                </v-card>
            </v-col>
        </v-row>

        <div class="creator-flow-footer">
            <v-btn variant="text" prepend-icon="mdi-chevron-left" @click="router.push('/creator')">返回上一步</v-btn>
            <v-btn color="primary" class="creator-next-btn" append-icon="mdi-chevron-right" :disabled="!canGoNext" @click="router.push(`/creator/${tutorialId}/edit`)">
                下一步，编辑教程
            </v-btn>
        </div>
    </v-container>
</template>
