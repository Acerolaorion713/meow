import { ref, watch } from 'vue'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import { findStepByTimeMs } from '@/utils/time'

export function useTutorialPlaybackSync() {
    const playerStore = usePlayerStore()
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
    }

    function seekTutorialStep(step: { order: number; timeStartMs: number | null }): void {
        if (typeof step.timeStartMs !== 'number') {
            tutorialHint.value = '褰撳墠姝ラ娌℃湁缁戝畾瑙嗛鏃堕棿'
            return
        }

        tutorialHint.value = null
        playerStore.requestSeek(step.timeStartMs, 'tutorial')
        tutorialStore.goToStepIndex(step.order - 1)
    }

    function backToCurrentPlaybackStep(): void {
        const step = findStepByTimeMs(tutorialStore.stepsForPlayer, playerStore.currentTimeMs)
        if (!step) {
            tutorialHint.value = '褰撳墠鎾斁鏃堕棿鏈尮閰嶅埌姝ラ'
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
