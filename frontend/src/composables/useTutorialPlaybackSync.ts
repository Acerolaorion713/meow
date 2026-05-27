import { ref, watch } from 'vue'
import { useCanvasStore } from '@/stores/canvasStore'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import { findStepByTimeMs } from '@/utils/time'

export function useTutorialPlaybackSync() {
    const playerStore = usePlayerStore()
    const canvasStore = useCanvasStore()
    const tutorialStore = useTutorialPlayerStore()
    const activePage = ref(1)
    const tldrMode = ref(false)
    const tutorialHint = ref<string | null>(null)

    watch(
        () => tutorialStore.currentStepIndex,
        (index) => {
            activePage.value = index + 1
            tldrMode.value = false
        },
    )

    watch(
        () => playerStore.currentTimeMs,
        (currentTimeMs) => {
            if (!tutorialStore.tutorialReady || !playerStore.playing || playerStore.lastSeekSource) return
            tutorialStore.goToStepByTime(currentTimeMs)
        },
    )

    function setActivePage(page: number): void {
        activePage.value = page
        tutorialStore.currentStepIndex = page - 1
        void canvasStore.reportProgress({
            lastPositionMs: playerStore.currentTimeMs,
            progressPercent: playerStore.durationMs > 0 ? playerStore.currentTimeMs / playerStore.durationMs : 0,
            currentStepIndex: tutorialStore.currentStepIndex,
        })
    }

    function seekTutorialStep(step: { order: number; timeStartMs: number | null }): void {
        if (typeof step.timeStartMs !== 'number') {
            tutorialHint.value = 'Current step does not have a bound video time.'
            return
        }

        tutorialHint.value = null
        playerStore.requestSeek(step.timeStartMs, 'tutorial')
        tutorialStore.goToStepIndex(step.order - 1)
    }

    function backToCurrentPlaybackStep(): void {
        const step = findStepByTimeMs(tutorialStore.stepsForPlayer, playerStore.currentTimeMs)
        if (!step) {
            tutorialHint.value = 'Current playback time does not match a tutorial step.'
            return
        }

        tutorialHint.value = null
        tutorialStore.goToStepIndex(step.index)
    }

    return {
        playerStore,
        tutorialStore,
        activePage,
        tldrMode,
        tutorialHint,
        setActivePage,
        seekTutorialStep,
        backToCurrentPlaybackStep,
    }
}
