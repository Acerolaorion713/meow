import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adaptWorkspace } from '@/api/canvas'
import { creatorRepository } from '@/api/creator'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { AuthoringPreviewWorkspaceDTO } from '@/types/creator'
import { resolveFileUrl } from '@/utils/fileUrl'

const SOURCE_LOAD_ERROR = '教程 Markdown 加载失败，请检查 source 文件是否存在或是否已完成上传。'

function readinessBlockers(dto: Partial<AuthoringPreviewWorkspaceDTO>): string[] {
    const next: string[] = []
    if (!dto.tutorial) {
        next.push('教程信息不存在')
    }
    if (!dto.author) {
        next.push('创作者信息不存在')
    }
    if (!dto.source?.url) {
        next.push('教程 Markdown 文件不存在或尚未完成上传')
    }
    if (!dto.video) {
        next.push('教程视频不存在或尚未完成上传')
    } else {
        if (dto.video.status !== 'READY') {
            next.push('视频尚未完成转码')
        }
        if (!dto.video.playbackUrl) {
            next.push('视频播放地址不存在')
        }
    }
    return next
}

async function loadSourceText(url: string | null | undefined): Promise<string> {
    const resolvedUrl = resolveFileUrl(url)
    if (!resolvedUrl) return ''
    const response = await fetch(resolvedUrl)
    if (!response.ok) {
        throw new Error(SOURCE_LOAD_ERROR)
    }
    return response.text()
}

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
            const nextBlockers = readinessBlockers(dto)
            let sourceText = ''
            try {
                sourceText = await loadSourceText(dto.source?.url)
            } catch {
                nextBlockers.push(SOURCE_LOAD_ERROR)
            }
            blockers.value = nextBlockers
            workspace.value = adaptWorkspace(dto, sourceText)
        } catch {
            blockers.value = ['预览信息加载失败，请稍后重试']
            workspace.value = null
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
