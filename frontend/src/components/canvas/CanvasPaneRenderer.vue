<script setup lang="ts">
import CanvasCommentsPane from '@/components/canvas/CanvasCommentsPane.vue'
import CanvasInfoPane from '@/components/canvas/CanvasInfoPane.vue'
import CanvasNotesPane from '@/components/canvas/CanvasNotesPane.vue'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import VideoPlayerPane from '@/components/player/VideoPlayerPane.vue'
import { useCanvasStore } from '@/stores/canvasStore'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import type { CanvasWidgetKey } from '@/types/canvasLayout'

defineProps<{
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
</script>

<template>
    <VideoPlayerPane
        v-if="pane === 'player'"
        :mode="mode"
        :readonly="readonly"
        :disable-progress="disableProgress"
    />

    <div v-else-if="pane === 'tutorial'" class="canvas-pane-tutorial">
        <v-alert
            v-if="tutorialStore.compileError && tutorialStore.rawMarkdown.trim()"
            type="error"
            variant="tonal"
            density="compact"
            class="canvas-tutorial-alert"
        >
            当前教程内容暂不可用。
        </v-alert>
        <v-alert
            v-else-if="tutorialStore.stepTimeWarnings.length > 0 && tutorialStore.rawMarkdown.trim()"
            type="warning"
            variant="tonal"
            density="compact"
            class="canvas-tutorial-alert"
        >
            当前教程内容需要调整。
        </v-alert>
        <v-alert
            v-if="tutorialHint"
            type="info"
            variant="tonal"
            density="compact"
            class="canvas-tutorial-alert"
        >
            {{ tutorialHint }}
        </v-alert>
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
    display: flex;
    height: 100%;
    min-height: 0;
    flex-direction: column;
    overflow: hidden;
}

.canvas-tutorial-alert {
    flex-shrink: 0;
    margin: 10px 12px 0;
    position: relative;
    z-index: 1;
}

.canvas-pane-tutorial :deep(.canvas-tutorial) {
    min-height: 0;
    flex: 1;
}
</style>
