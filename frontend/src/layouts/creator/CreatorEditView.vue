<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import PlyrPlayer from '@/components/player/PlyrPlayer.vue'
import { useCreatorEditor } from '@/composables/useCreatorEditor'
import { formatMs, parseTimestampToMs } from '@/utils/time'
import '@/styles/creator.scss'

type EditorMode = 'source' | 'preview' | 'split'

const { tutorialId, detail, source, validation, loading, saving, error, load, save } = useCreatorEditor()
const activePage = ref(1)
const currentTime = ref(0)
const pendingSeekMs = ref<number | null>(null)
const editorMode = ref<EditorMode>('preview')
const tldrMode = ref(false)
const dirty = ref(false)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
let loadedOnce = false

const steps = computed(() => {
    const matches = [...source.value.matchAll(/---\s*\n([\s\S]*?)\n---\s*\n##\s+(.+?)(?=\n)/g)]
    return matches.map((match, index) => {
        const meta = match[1] ?? ''
        const title = match[2] ?? `Step ${String(index + 1)}`
        const timeMatch = /(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/.exec(meta)
        return {
            index: index + 1,
            title,
            start: timeMatch?.[1] ?? '00:00:00.000',
            end: timeMatch?.[2] ?? '00:00:00.000',
        }
    })
})

const currentStep = computed(() => {
    const step = steps.value[activePage.value - 1]
    return step ?? null
})
const videoStatus = computed(() => detail.value?.primaryVideo?.status ?? 'EMPTY')
const canContinue = computed(() => videoStatus.value === 'READY' && validation.value?.valid !== false)

function timestamp(ms: number): string {
    const value = Math.max(0, Math.floor(ms))
    const hours = Math.floor(value / 3600000)
    const minutes = Math.floor((value % 3600000) / 60000)
    const seconds = Math.floor((value % 60000) / 1000)
    const millis = value % 1000
    return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}.${String(millis).padStart(3, '0')}`
}

function replaceStepTime(kind: 'start' | 'end'): void {
    let seen = 0
    const next = source.value.replace(/---\s*\n([\s\S]*?)\n---/g, (block, meta: string) => {
        seen += 1
        if (seen !== activePage.value) return block
        const matched = /(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/.exec(meta)
        const current = timestamp(currentTime.value)
        const start = kind === 'start' ? current : (matched?.[1] ?? '00:00:00.000')
        const end = kind === 'end' ? current : (matched?.[2] ?? start)
        return block.replace(/(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/, `${start} - ${end}`)
    })
    source.value = next
    dirty.value = true
}

function playAt(msText: string): void {
    const ms = parseTimestampToMs(msText)
    pendingSeekMs.value = ms
    playerRef.value?.seekToMs(ms)
    playerRef.value?.play()
}

function seekPreviewStep(step: { timeStartMs: number | null }): void {
    if (typeof step.timeStartMs !== 'number') return
    pendingSeekMs.value = step.timeStartMs
    playerRef.value?.seekToMs(step.timeStartMs)
    playerRef.value?.play()
}

function backToCurrentPlaybackStep(): void {
    const matchedIndex = steps.value.findIndex((step) => {
        const start = parseTimestampToMs(step.start)
        const end = parseTimestampToMs(step.end)
        return currentTime.value >= start && currentTime.value <= end
    })
    if (matchedIndex >= 0) activePage.value = matchedIndex + 1
}

async function saveDraft(): Promise<void> {
    await save()
    dirty.value = false
}

watch(source, () => {
    if (loadedOnce) dirty.value = true
})

onMounted(async () => {
    await load()
    loadedOnce = true
})
</script>

<template>
    <v-container class="creator-page creator-editor-page" fluid>
        <v-alert v-if="error" type="error" variant="tonal" class="mb-3" :text="error" />
        <v-skeleton-loader v-if="loading" type="article, article" />

        <section v-else class="creator-editor-grid">
            <div class="creator-editor-left">
                <v-card class="creator-player-card" variant="flat">
                    <div class="creator-player-shell">
                        <PlyrPlayer
                            v-if="detail?.primaryVideo?.playbackUrl"
                            ref="playerRef"
                            :src="detail.primaryVideo.playbackUrl"
                            :type="detail.primaryVideo.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4'"
                            :poster="detail.primaryVideo.posterUrl ?? undefined"
                            :tracks="detail.tracks.map((track) => ({ kind: 'subtitles', label: track.label, srclang: track.language, src: track.url, default: true }))"
                            :pending-seek-ms="pendingSeekMs"
                            @time-update="currentTime = $event"
                            @pending-seek-handled="pendingSeekMs = null"
                        />
                        <v-alert v-else type="warning" variant="tonal">视频尚未就绪，请返回上传页处理主视频。</v-alert>
                        <v-chip v-if="videoStatus !== 'READY'" class="creator-video-status" :color="videoStatus === 'FAILED' ? 'error' : 'info'" variant="flat" size="small">
                            {{ videoStatus === 'FAILED' ? '转码失败' : '转码中' }}
                        </v-chip>
                    </div>
                </v-card>

                <v-card class="creator-timestamp-card" variant="flat">
                    <div class="creator-time-readout">
                        <span>当前时间</span>
                        <strong>{{ formatMs(currentTime) }}</strong>
                    </div>
                    <div class="creator-step-time">
                        <small>当前 Step {{ activePage }}：{{ currentStep?.title ?? '未解析' }}</small>
                        <div><span>开始</span><code>{{ currentStep?.start }}</code></div>
                        <div><span>结束</span><code>{{ currentStep?.end }}</code></div>
                    </div>
                    <div class="creator-time-actions">
                        <v-btn size="small" variant="outlined" prepend-icon="mdi-play-box-outline" @click="replaceStepTime('start')">设为开始时间</v-btn>
                        <v-btn size="small" variant="outlined" prepend-icon="mdi-stop-circle-outline" @click="replaceStepTime('end')">设为结束时间</v-btn>
                        <v-btn size="small" variant="outlined" prepend-icon="mdi-play" :disabled="!currentStep" @click="playAt(currentStep?.start ?? '00:00:00.000')">播放本段开头</v-btn>
                        <v-btn size="small" variant="outlined" prepend-icon="mdi-skip-next" :disabled="!currentStep" @click="playAt(currentStep?.end ?? '00:00:00.000')">播放本段结束</v-btn>
                    </div>
                </v-card>
            </div>

            <v-card class="creator-editor-right" variant="flat">
                <div class="creator-editor-tools">
                    <v-btn-toggle v-model="editorMode" class="creator-mode-toggle" mandatory density="comfortable">
                        <v-btn value="source" prepend-icon="mdi-file-document-outline">Markdown 原文</v-btn>
                        <v-btn value="split" prepend-icon="mdi-view-split-vertical">分屏模式</v-btn>
                        <v-btn value="preview" prepend-icon="mdi-format-list-bulleted">预览</v-btn>
                    </v-btn-toggle>
                    <div class="creator-editor-actions">
                        <span class="creator-save-state" :class="{ 'creator-save-state--clean': !dirty }">
                            {{ dirty ? '● 有未保存修改' : '● 已保存' }}
                        </span>
                        <v-btn class="creator-soft-btn" prepend-icon="mdi-content-save-outline" variant="outlined" size="small" :loading="saving" @click="saveDraft">保存草稿</v-btn>
                    </div>
                </div>

                <div v-if="validation" class="creator-parse-line">
                    {{ validation.valid ? `解析成功 · ${validation.stepCount} Steps` : '解析失败' }}
                </div>

                <div class="creator-editor-surface" :class="`creator-editor-surface--${editorMode}`">
                    <v-textarea
                        v-if="editorMode === 'source' || editorMode === 'split'"
                        v-model="source"
                        class="markdown-editor"
                        rows="20"
                        hide-details
                        variant="plain"
                        placeholder="编写 Markdown..."
                    />
                    <div v-if="editorMode === 'preview' || editorMode === 'split'" class="creator-step-preview">
                        <CanvasTutorialPane
                            :source="source"
                            :current-time="currentTime"
                            :active-page="activePage"
                            :tldr-mode="tldrMode"
                            @update:active-page="activePage = $event"
                            @update:tldr-mode="tldrMode = $event"
                            @seek-step="seekPreviewStep"
                            @back-to-current-step="backToCurrentPlaybackStep"
                        />
                    </div>
                </div>

                <v-alert v-if="validation && (validation.errors.length || validation.hints.length)" class="mt-3" type="info" variant="tonal" density="compact">
                    <div v-for="item in [...validation.errors, ...validation.hints]" :key="item.code + item.message">{{ item.message }}</div>
                </v-alert>
            </v-card>
        </section>

        <div class="creator-editor-footer">
            <v-btn class="creator-soft-btn" variant="text" prepend-icon="mdi-chevron-left" @click="$router.push(`/creator/${tutorialId}/upload`)">返回上一步</v-btn>
            <v-btn class="creator-next-btn" color="primary" append-icon="mdi-chevron-right" :disabled="!canContinue" @click="$router.push(`/creator/${tutorialId}/preview`)">
                预览与提交
            </v-btn>
        </div>
    </v-container>
</template>
