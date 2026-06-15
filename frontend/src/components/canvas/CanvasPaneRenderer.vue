<script setup lang="ts">
import { computed } from 'vue'
import CanvasCommentsPane from '@/components/canvas/CanvasCommentsPane.vue'
import CanvasInfoPane from '@/components/canvas/CanvasInfoPane.vue'
import CanvasNotesPane from '@/components/canvas/CanvasNotesPane.vue'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import VideoPlayerPane from '@/components/player/VideoPlayerPane.vue'
import { useCanvasStore } from '@/stores/canvasStore'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import type { CanvasWidgetKey } from '@/types/canvasLayout'

const props = defineProps<{
    pane: CanvasWidgetKey
    mode?: 'learning' | 'preview'
    readonly?: boolean
    disableProgress?: boolean
    disableInteractions?: boolean
    activePage: number
    activePane: CanvasWidgetKey
    commentsOpen: boolean
    tldrMode: boolean
    tutorialHint: string | null
}>()

const emit = defineEmits<{
    'update:activePage': [page: number]
    'update:tldrMode': [value: boolean]
    seekStep: [step: { order: number; timeStartMs: number | null }]
    backToCurrentStep: []
}>()

const canvasStore = useCanvasStore()
const playerStore = usePlayerStore()
const tutorialStore = useTutorialPlayerStore()

const tutorialIssue = computed(() => {
    if (tutorialStore.compileError) {
        const line = tutorialStore.compileError.lineNumber ? `第 ${String(tutorialStore.compileError.lineNumber)} 行：` : ''
        return {
            type: 'error' as const,
            icon: 'mdi-alert-circle-outline',
            title: '教程内容解析失败',
            details: [`${line}${tutorialStore.compileError.message}`],
        }
    }
    if (tutorialStore.stepTimeWarnings.length > 0) {
        return {
            type: 'warning' as const,
            icon: 'mdi-alert-outline',
            title: '教程时间戳需要调整',
            details: tutorialStore.stepTimeWarnings,
        }
    }
    if (props.tutorialHint) {
        return {
            type: 'info' as const,
            icon: 'mdi-information-outline',
            title: props.tutorialHint,
            details: [] as string[],
        }
    }
    return null
})
</script>

<template>
    <VideoPlayerPane
        v-if="pane === 'player'"
        :mode="mode"
        :readonly="readonly"
        :disable-progress="disableProgress"
    />

    <div v-else-if="pane === 'tutorial'" class="canvas-pane-tutorial">
        <div v-if="tutorialIssue" :class="['canvas-tutorial-issue', `canvas-tutorial-issue--${tutorialIssue.type}`]">
            <v-icon :icon="tutorialIssue.icon" size="16" />
            <div>
                <strong>{{ tutorialIssue.title }}</strong>
                <p v-for="detail in tutorialIssue.details.slice(0, 3)" :key="detail">{{ detail }}</p>
                <small v-if="tutorialIssue.details.length > 3">还有 {{ tutorialIssue.details.length - 3 }} 个问题</small>
            </div>
        </div>
        <CanvasTutorialPane
            :source="tutorialStore.rawMarkdown"
            :current-time="playerStore.currentTimeMs / 1000"
            :active-page="activePage"
            :tldr-mode="tldrMode"
            @update:active-page="emit('update:activePage', $event)"
            @update:tldr-mode="emit('update:tldrMode', $event)"
            @seek-step="emit('seekStep', $event)"
            @back-to-current-step="emit('backToCurrentStep')"
        />
    </div>

    <CanvasInfoPane
        v-else-if="pane === 'info'"
        :tutorial="canvasStore.workspace?.tutorial ?? null"
        :author="canvasStore.workspace?.author ?? null"
        :viewer-state="canvasStore.workspace?.viewerState ?? null"
        :comments-active="commentsOpen"
        @toggle-like="disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.toggleLike()"
        @toggle-save="disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.toggleSave()"
        @toggle-subscribe="disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.toggleSubscribe()"
    />

    <CanvasNotesPane
        v-else-if="pane === 'notes'"
        :note="canvasStore.myNote"
        :loading="canvasStore.noteLoading"
        :saving="canvasStore.savingNote"
        :error="canvasStore.noteError"
        @save="disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.saveMyNote($event)"
    />

    <CanvasCommentsPane
        v-else-if="pane === 'comments'"
        :comments="canvasStore.comments"
        :loading="canvasStore.commentsLoading"
        :posting="canvasStore.postingComment"
        :error="canvasStore.commentsError"
        @create-comment="(content, parentId, rootId) => disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.createComment(content, parentId, rootId)"
        @update-page="disableInteractions || readonly || mode === 'preview' ? undefined : canvasStore.loadCanvasComments(undefined, $event)"
    />
</template>

<style scoped>
.canvas-pane-tutorial {
    position: relative;
    display: flex;
    height: 100%;
    min-height: 0;
    flex-direction: column;
    overflow: hidden;
}

.canvas-tutorial-issue {
    position: absolute;
    z-index: 4;
    top: 10px;
    right: 12px;
    display: grid;
    max-width: min(360px, calc(100% - 24px));
    grid-template-columns: 16px minmax(0, 1fr);
    gap: 8px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.1);
    border-radius: 8px;
    background: rgba(var(--v-theme-surface), 0.96);
    box-shadow: 0 10px 28px rgba(0, 0, 0, 0.12);
    color: rgba(var(--v-theme-on-surface), 0.78);
    padding: 9px 10px;
    font-size: 12px;
    line-height: 1.45;
}

.canvas-tutorial-issue strong {
    display: block;
    margin-bottom: 2px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 12px;
}

.canvas-tutorial-issue p {
    margin: 2px 0 0;
}

.canvas-tutorial-issue small {
    display: block;
    margin-top: 3px;
    color: rgba(var(--v-theme-on-surface), 0.56);
}

.canvas-tutorial-issue--error {
    border-color: rgba(var(--v-theme-error), 0.32);
}

.canvas-tutorial-issue--error :deep(.v-icon) {
    color: rgb(var(--v-theme-error));
}

.canvas-tutorial-issue--warning {
    border-color: rgba(var(--v-theme-warning), 0.34);
}

.canvas-tutorial-issue--warning :deep(.v-icon) {
    color: rgb(var(--v-theme-warning));
}

.canvas-tutorial-issue--info :deep(.v-icon) {
    color: rgb(var(--v-theme-info));
}

.canvas-pane-tutorial :deep(.canvas-tutorial) {
    min-height: 0;
    flex: 1;
}
</style>
