import { computed, onMounted, watch, type ComputedRef } from 'vue'
import { useCanvasStore } from '@/stores/canvasStore'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'

export function useCanvasWorkspace(tutorialId: ComputedRef<string | number>) {
    const canvasStore = useCanvasStore()
    const tutorialStore = useTutorialPlayerStore()
    const workspace = computed(() => canvasStore.workspace)

    async function loadCanvasData(): Promise<void> {
        if (!tutorialId.value) {
            canvasStore.workspace = null
            canvasStore.comments = null
            canvasStore.myNote = null
            canvasStore.error = '播放页数据加载失败'
            tutorialStore.reset()
            return
        }
        await canvasStore.loadCanvasWorkspace(tutorialId.value)
        if (!canvasStore.workspace) {
            canvasStore.comments = null
            canvasStore.myNote = null
            tutorialStore.reset()
            return
        }
        tutorialStore.loadWorkspace(canvasStore.workspace)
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
