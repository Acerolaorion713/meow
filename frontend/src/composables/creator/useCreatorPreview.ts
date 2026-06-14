import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adaptWorkspace } from '@/api/canvas'
import { creatorRepository } from '@/api/creator'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { AuthoringPreviewWorkspaceDTO } from '@/types/creator'
import { ApiRequestError } from '@/utils/api'
import { resolveFileUrl } from '@/utils/fileUrl'

const SOURCE_LOAD_ERROR = '教程 Markdown 加载失败，请检查 source 文件是否存在或是否已完成上传。'

function readinessBlockers(dto: Partial<AuthoringPreviewWorkspaceDTO>): string[] {
    const next: string[] = []
    if (!dto.tutorial) {
        next.push('教程信息不存在')
    } else if (dto.tutorial.status === 'PUBLISHED' && dto.tutorial.reviewStatus === 'APPROVED') {
        next.push('该教程已发布。请先保存修改后再提交审核。')
    }
    if (!dto.author) {
        next.push('创作者信息不存在')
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

function normalizePreviewErrorMessage(error: unknown): string {
    const raw = error instanceof ApiRequestError || error instanceof Error ? error.message : ''
    if (raw.includes('primary video must be READY')) {
        return '视频尚未转码完成，请等待转码完成后再预览。'
    }
    if (raw.includes('primary video playbackUrl is not ready')) {
        return '视频播放地址尚未生成，请稍后重试或重新触发转码。'
    }
    if (raw.includes('primary video duration is not ready')) {
        return '视频时长尚未写入，请稍后重试或检查转码结果。'
    }
    if (raw.includes('source not found')) {
        return '教程 Markdown 尚未保存，请先保存教程内容。'
    }
    if (raw.includes('source is not ready')) {
        return '教程 Markdown 文件尚未就绪，请重新保存后再预览。'
    }
    return raw || '预览信息加载失败，请稍后重试。'
}

export function useCreatorPreview() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const workspace = ref<CanvasWorkspaceViewModel | null>(null)
    const blockers = ref<string[]>([])
    const primaryErrorMessage = ref<string | null>(null)
    const loading = ref(false)
    const submitted = ref(false)

    async function load(): Promise<void> {
        if (!tutorialId.value) {
            blockers.value = ['教程不存在']
            workspace.value = null
            return
        }
        loading.value = true
        primaryErrorMessage.value = null
        try {
            const dto = await creatorRepository.getPreviewWorkspace(tutorialId.value)
            const nextBlockers = readinessBlockers(dto)
            let sourceText = ''
            if (dto.source?.url) {
                try {
                    sourceText = await loadSourceText(dto.source.url)
                } catch {
                    primaryErrorMessage.value = SOURCE_LOAD_ERROR
                }
            }
            blockers.value = nextBlockers
            workspace.value = adaptWorkspace(dto, sourceText)
        } catch (caught: unknown) {
            const message = normalizePreviewErrorMessage(caught)
            primaryErrorMessage.value = message
            blockers.value = [message]
            workspace.value = null
        } finally {
            loading.value = false
        }
    }

    async function submitReview(): Promise<void> {
        if (blockers.value.length > 0) return
        await creatorRepository.submitReview(tutorialId.value)
        submitted.value = true
    }

    return { tutorialId, workspace, blockers, primaryErrorMessage, loading, submitted, load, submitReview }
}
