import { ref } from 'vue'
import { creatorRepository } from '@/api/creator'
import { ApiRequestError } from '@/utils/api'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { UploadPurpose } from '@/types/creator'
import type { CreateUploadSessionRequest, UploadSessionDTO } from '@/types/resource'

export function useUploadSession(tutorialId: () => string | number, primaryVideoId: () => string | number | null) {
    const progress = ref(0)
    const status = ref<'IDLE' | 'UPLOADING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'>('IDLE')
    const error = ref<string | null>(null)

    function numericId(value: string | number | null): number {
        const parsed = Number(value)
        return Number.isFinite(parsed) ? parsed : 0
    }

    function contentTypeFor(purpose: UploadPurpose, file: File): string {
        if (file.type) return file.type
        if (purpose === 'PRIMARY_VIDEO') return 'video/mp4'
        if (purpose === 'SOURCE_MARKDOWN') return 'text/markdown'
        if (purpose === 'SUBTITLE') return 'text/vtt'
        if (file.name.toLowerCase().endsWith('.jpg') || file.name.toLowerCase().endsWith('.jpeg')) return 'image/jpeg'
        return 'image/png'
    }

    function requestFor(purpose: UploadPurpose, file: File): CreateUploadSessionRequest {
        const videoId = primaryVideoId()
        if (purpose === 'PRIMARY_VIDEO') {
            return {
                resourceType: 'VIDEO',
                ownerType: 'VIDEO',
                ownerId: numericId(videoId),
                purpose: 'upload_source_video',
                fileName: file.name,
                contentType: contentTypeFor(purpose, file),
                sizeBytes: file.size,
            }
        }
        if (purpose === 'SOURCE_MARKDOWN') {
            return {
                resourceType: 'TUTORIAL_SOURCE',
                ownerType: 'TUTORIAL',
                ownerId: numericId(tutorialId()),
                purpose: 'upload_tutorial_source',
                fileName: file.name,
                contentType: contentTypeFor(purpose, file),
                sizeBytes: file.size,
            }
        }
        if (purpose === 'SUBTITLE') {
            return {
                resourceType: 'SUBTITLE',
                ownerType: 'VIDEO',
                ownerId: numericId(videoId),
                purpose: 'upload_subtitle',
                fileName: file.name,
                contentType: contentTypeFor(purpose, file),
                sizeBytes: file.size,
                metadata: {
                    language: 'zh-CN',
                    format: 'vtt',
                    label: '中文',
                },
            }
        }
        return {
            resourceType: 'IMAGE',
            ownerType: 'TUTORIAL',
            ownerId: numericId(tutorialId()),
            purpose: 'upload_cover',
            fileName: file.name,
            contentType: contentTypeFor(purpose, file),
            sizeBytes: file.size,
        }
    }

    async function uploadFileToObjectStorage(session: UploadSessionDTO, file: File, contentType: string): Promise<void> {
        const headers = new Headers()
        headers.set('Content-Type', contentType)
        if (session.writeToken) {
            headers.set('Authorization', `Bearer ${session.writeToken}`)
        }

        const response = await fetch(resolveFileUrl(session.uploadUrl), {
            method: 'PUT',
            headers,
            body: file,
        })
        if (!response.ok) {
            throw new Error(`文件上传失败：${String(response.status)}`)
        }
    }

    async function upload(purpose: UploadPurpose, file: File): Promise<UploadSessionDTO> {
        status.value = 'UPLOADING'
        progress.value = 20
        error.value = null
        try {
            const payload = requestFor(purpose, file)
            const session = await creatorRepository.createUploadSession(payload)
            progress.value = 60
            await uploadFileToObjectStorage(session, file, payload.contentType)
            progress.value = 85
            const completed = await creatorRepository.completeUploadSession(session.uploadSessionId, {
                sizeBytes: payload.sizeBytes,
                sha256: payload.sha256,
            })
            progress.value = 100
            status.value = 'COMPLETED'
            return completed
        } catch (caught) {
            status.value = 'FAILED'
            error.value = caught instanceof ApiRequestError || caught instanceof Error ? caught.message : '上传失败，请稍后重试'
            throw caught
        }
    }

    function cancel(): void {
        status.value = 'CANCELLED'
        progress.value = 0
    }

    function reset(): void {
        status.value = 'IDLE'
        progress.value = 0
        error.value = null
    }

    return { progress, status, error, upload, cancel, reset }
}
