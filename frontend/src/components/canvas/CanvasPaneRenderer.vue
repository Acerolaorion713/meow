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
    <VideoPlayerPane v-if="pane === 'player'" />

    <template v-else-if="pane === 'tutorial'">
        <v-alert
            v-if="tutorialStore.compileError"
            type="error"
            variant="tonal"
            density="compact"
            class="canvas-tutorial-alert"
        >
            Line {{ tutorialStore.compileError.lineNumber }}:
            {{ tutorialStore.compileError.message }}
        </v-alert>
        <v-alert
            v-else-if="tutorialStore.stepTimeWarnings.length > 0"
            type="warning"
            variant="tonal"
            density="compact"
            class="canvas-tutorial-alert"
        >
            {{ tutorialStore.stepTimeWarnings[0] }}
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
    </template>

    <CanvasInfoPane
        v-else-if="pane === 'info'"
        :tutorial="canvasStore.workspace?.tutorial ?? null"
        :author="canvasStore.workspace?.author ?? null"
        :viewer-state="canvasStore.workspace?.viewerState ?? null"
        :comments-active="commentsOpen"
        @toggle-like="canvasStore.toggleLike"
        @toggle-save="canvasStore.toggleSave"
        @toggle-subscribe="canvasStore.toggleSubscribe"
    />

    <CanvasNotesPane
        v-else-if="pane === 'notes'"
        :note="canvasStore.myNote"
        :loading="canvasStore.noteLoading"
        :saving="canvasStore.savingNote"
        :error="canvasStore.noteError"
        @save="canvasStore.saveMyNote"
    />

    <CanvasCommentsPane
        v-else-if="pane === 'comments'"
        :comments="canvasStore.comments"
        :loading="canvasStore.commentsLoading"
        :posting="canvasStore.postingComment"
        :error="canvasStore.commentsError"
        @create-comment="canvasStore.createComment"
        @update-page="canvasStore.loadCanvasComments(undefined, $event)"
    />
</template>
