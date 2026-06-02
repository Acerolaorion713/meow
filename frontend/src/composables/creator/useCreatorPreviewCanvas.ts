import { computed, ref, watch } from 'vue'
import { useCanvasLayout } from '@/composables/canvas/useCanvasLayout'
import { loadPaneStates, useCanvasPersistence } from '@/composables/canvas/useCanvasPersistence'
import { useFloatingPanes } from '@/composables/canvas/useFloatingPanes'
import { useTutorialPlaybackSync } from '@/composables/canvas/useTutorialPlaybackSync'
import { useCanvasStore } from '@/stores/canvasStore'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import type { CanvasCommentPage, CanvasWorkspaceData } from '@/types/canvas'
import type { CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { Ref } from 'vue'

function withPreviewCounts(value: CanvasWorkspaceData): CanvasWorkspaceData {
    return {
        ...value,
        tutorial: {
            ...value.tutorial,
            stats: {
                ...value.tutorial.stats,
                likeCount: 0,
                commentCount: 0,
                saveCount: 0,
                favoriteCount: 0,
            },
        },
        viewerState: value.viewerState
            ? {
                  ...value.viewerState,
                  liked: false,
                  saved: false,
                  favorited: false,
                  lastPositionMs: 0,
                  progressPercent: 0,
                  currentStepIndex: null,
              }
            : null,
        progress: {
            lastPositionMs: 0,
            progressPercent: 0,
            currentStepIndex: null,
            currentTimeMs: 0,
            updatedAt: null,
        },
    }
}

export function useCreatorPreviewCanvas(workspace: Ref<CanvasWorkspaceViewModel | null>, tutorialId: Ref<string>) {
    const canvasStore = useCanvasStore()
    const tutorialStore = useTutorialPlayerStore()
    const {
        activePage,
        tldrMode,
        tutorialHint,
        setActivePage,
        seekTutorialStep,
        backToCurrentPlaybackStep,
    } = useTutorialPlaybackSync()

    const paneStates = ref<Record<CanvasWidgetKey, CanvasPaneState>>(loadPaneStates())
    const {
        layout,
        activePane,
        draggingNodeId,
        hasWorkspace,
        insertPaneToDefaultArea,
        handleDrop,
        handleResize,
        applyPreset,
    } = useCanvasLayout(paneStates)
    const {
        floatingBounds,
        hubPosition,
        openWidgetList,
        floatingPanes,
        toggleWidget,
        closePane,
        bringToFront,
        updateFloatingRect,
        unpinPane,
        pinPane,
        maximizePane,
    } = useFloatingPanes({
        layout,
        activePane,
        paneStates,
        insertPaneToDefaultArea,
    })

    hubPosition.value = { x: Math.max(24, Math.round(window.innerWidth / 2 - 28)), y: Math.max(180, Math.round(window.innerHeight * 0.7)) }
    useCanvasPersistence({
        layout,
        paneStates,
        hubPosition,
    })

    const previewWorkspace = computed(() => workspace.value)

    watch(previewWorkspace, (value) => {
        if (!value) return
        const nextWorkspace = withPreviewCounts(value)
        canvasStore.tutorialId = tutorialId.value
        canvasStore.workspace = nextWorkspace
        canvasStore.comments = {
            items: [],
            page: 1,
            size: 20,
            total: 0,
            hasNext: false,
            hasMore: false,
        } satisfies CanvasCommentPage
        canvasStore.error = null
        canvasStore.commentsError = null
        tutorialStore.loadWorkspace(nextWorkspace)
        applyPreset('follow')
    })

    return {
        canvasStore,
        activePage,
        tldrMode,
        tutorialHint,
        setActivePage,
        seekTutorialStep,
        backToCurrentPlaybackStep,
        layout,
        activePane,
        draggingNodeId,
        hasWorkspace,
        handleDrop,
        handleResize,
        applyPreset,
        floatingBounds,
        hubPosition,
        openWidgetList,
        floatingPanes,
        toggleWidget,
        closePane,
        bringToFront,
        updateFloatingRect,
        unpinPane,
        pinPane,
        maximizePane,
    }
}
