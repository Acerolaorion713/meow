import { computed, onMounted, watch, type ComputedRef } from 'vue'
import { useCanvasStore } from '@/stores/canvasStore'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'

export function useCanvasWorkspace(tutorialId: ComputedRef<string | number>) {
    const canvasStore = useCanvasStore()
    const tutorialStore = useTutorialPlayerStore()
    const workspace = computed(() => canvasStore.workspace)

    async function loadCanvasData(): Promise<void> {
        await canvasStore.loadCanvasWorkspace(tutorialId.value)
        if (canvasStore.workspace) {
            tutorialStore.loadWorkspace(canvasStore.workspace)
        }
        await Promise.all([
            canvasStore.loadCanvasComments(tutorialId.value),
            canvasStore.loadCanvasMyNote(tutorialId.value),
        ])
    }

    onMounted(() => {
        void loadCanvasData()
    })

    watch(tutorialId, () => {
        void loadCanvasData()
    })

    return {
        canvasStore,
        tutorialStore,
        workspace,
        loadCanvasData,
    }
}
