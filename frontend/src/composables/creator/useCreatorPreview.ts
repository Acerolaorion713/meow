import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adaptWorkspace } from '@/api/canvas'
import { creatorRepository } from '@/api/creator'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { AuthoringPreviewWorkspaceDTO, AuthoringTutorialDetailDTO, AuthoringVideoTrackDTO } from '@/types/creator'
import { ApiRequestError } from '@/utils/api'
import { hasReadyCreatorVideo, hasValidCreatorBasicInfo, isCreatorEditableDraft } from '@/utils/creatorFlow'
import { resolveFileUrl } from '@/utils/fileUrl'
import { ensureDefaultMarkdownSource } from './useDefaultMarkdownSource'

const SOURCE_LOAD_ERROR = '文本教程资源暂不可用，请稍后重试或重新保存 Markdown。'
const SOURCE_NOT_READY_ERROR = '文本教程资源尚未保存完成，请稍后重试。'
const SUBTITLE_INVALID_ERROR = '字幕文件处理失败，请删除后重新上传，或移除字幕后再提交审核。'

function hasSubtitlePayload(track: AuthoringVideoTrackDTO): boolean {
    return Boolean(track.rawUrl ?? track.vttUrl ?? track.url ?? track.status)
}

function invalidSubtitleTracks(detail: AuthoringTutorialDetailDTO | null): AuthoringVideoTrackDTO[] {
    return detail?.tracks.filter((track) => track.kind === 'SUBTITLE' && hasSubtitlePayload(track) && track.status !== 'READY') ?? []
}

function readinessBlockers(dto: Partial<AuthoringPreviewWorkspaceDTO>, detail: AuthoringTutorialDetailDTO | null): string[] {
    const next: string[] = []
    if (!detail) {
        next.push('教程信息不存在')
    } else {
        if (!isCreatorEditableDraft(detail)) next.push('当前教程状态不可提交审核，请先撤回为草稿。')
        if (!hasValidCreatorBasicInfo(detail)) next.push('请先填写标题、简介和社区。')
        if (!hasReadyCreatorVideo(detail)) next.push('请先等待视频转码完成并生成播放地址。')
        if (detail.sourceUrl && detail.source?.status !== 'READY') next.push(SOURCE_NOT_READY_ERROR)
        if (invalidSubtitleTracks(detail).length > 0) next.push(SUBTITLE_INVALID_ERROR)
    }
    if ('video' in dto && !dto.video) {
        next.push('教程视频不存在或尚未完成上传')
    } else if (dto.video && (dto.video.status !== 'READY' || !dto.video.playbackUrl)) {
        next.push('请先等待视频转码完成并生成播放地址。')
    }
    return Array.from(new Set(next))
}

async function loadSourceText(url: string | null | undefined): Promise<string> {
    const resolvedUrl = resolveFileUrl(url)
    if (!resolvedUrl) return ''
    const response = await fetch(resolvedUrl)
    if (!response.ok) throw new Error(SOURCE_LOAD_ERROR)
    return response.text()
}

function normalizePreviewErrorMessage(error: unknown): string {
    const raw = error instanceof ApiRequestError || error instanceof Error ? error.message : ''
    if (raw.includes('primary video must be READY')) return '视频尚未转码完成，请等待转码完成后再预览。'
    if (raw.includes('primary video playbackUrl is not ready')) return '视频播放地址尚未生成，请稍后重试或重新触发转码。'
    if (raw.includes('source not ready') || raw.includes('source is not ready')) return SOURCE_NOT_READY_ERROR
    return raw.length > 0 ? raw : '预览信息加载失败，请稍后重试。'
}

export function useCreatorPreview() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const workspace = ref<CanvasWorkspaceViewModel | null>(null)
    const detail = ref<AuthoringTutorialDetailDTO | null>(null)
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
            detail.value = await ensureDefaultMarkdownSource(tutorialId.value)
            const dto = await creatorRepository.getPreviewWorkspace(tutorialId.value)
            const nextBlockers = readinessBlockers(dto, detail.value)
            let sourceText = ''
            if (dto.source?.url) {
                try {
                    sourceText = await loadSourceText(dto.source.url)
                } catch {
                    nextBlockers.push(SOURCE_LOAD_ERROR)
                }
            } else if (detail.value.sourceUrl) {
                nextBlockers.push(SOURCE_NOT_READY_ERROR)
            }
            blockers.value = Array.from(new Set(nextBlockers))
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

    async function submitReview(): Promise<boolean> {
        detail.value = await ensureDefaultMarkdownSource(tutorialId.value, detail.value)
        const sourceText = await creatorRepository.getSource(tutorialId.value)
        const validation = await creatorRepository.validateSource(tutorialId.value, sourceText)
        const nextBlockers = readinessBlockers({}, detail.value)
        if (validation.errors.length > 0) {
            nextBlockers.push(validation.errors[0]?.message ?? '教程结构存在阻塞错误，请修正后再提交审核。')
        }
        blockers.value = Array.from(new Set(nextBlockers))
        if (blockers.value.length > 0) return false
        await creatorRepository.submitReview(tutorialId.value)
        submitted.value = true
        return true
    }

    return { tutorialId, workspace, detail, blockers, primaryErrorMessage, loading, submitted, load, submitReview }
}
