import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adaptWorkspace } from '@/api/canvas'
import { creatorRepository } from '@/api/creator'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'

export function useCreatorPreview() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const workspace = ref<CanvasWorkspaceViewModel | null>(null)
    const blockers = ref<string[]>([])
    const loading = ref(false)
    const submitted = ref(false)

    async function load(): Promise<void> {
        if (!tutorialId.value) {
            blockers.value = ['教程不存在']
            workspace.value = null
            return
        }
        loading.value = true
        try {
            const dto = await creatorRepository.getPreviewWorkspace(tutorialId.value)
            blockers.value = dto.blockers
            workspace.value = adaptWorkspace(dto, dto.source?.url ? await fetch(dto.source.url).then((response) => response.text()) : '')
        } finally {
            loading.value = false
        }
    }

    async function submitReview(): Promise<void> {
        await creatorRepository.submitReview(tutorialId.value)
        submitted.value = true
    }

    return { tutorialId, workspace, blockers, loading, submitted, load, submitReview }
}
