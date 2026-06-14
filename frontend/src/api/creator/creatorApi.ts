import { request, requestNullable, requestVoid } from '@/utils/api'
import type {
    AuthoringPreviewWorkspaceDTO,
    AuthoringTutorialDetailDTO,
    AuthoringTutorialPage,
    AuthoringTutorialQuery,
    CreateTutorialRequest,
    SourceValidationDTO,
    TranscodeStatusDTO,
    UploadSessionDTO,
} from '@/types/creator'
import type { CompleteUploadSessionRequest, CreateUploadSessionRequest } from '@/types/resource'

export const creatorRepository = {
    listTutorials(query: AuthoringTutorialQuery): Promise<AuthoringTutorialPage> {
        return request<AuthoringTutorialPage>('/api/me/tutorials', { params: query })
    },
    getTutorial(id: string | number): Promise<AuthoringTutorialDetailDTO> {
        return request<AuthoringTutorialDetailDTO>(`/api/me/tutorials/${String(id)}`)
    },
    createTutorial(payload: CreateTutorialRequest): Promise<AuthoringTutorialDetailDTO> {
        return request<AuthoringTutorialDetailDTO>('/api/tutorials', { method: 'POST', data: payload })
    },
    updateTutorial(id: string | number, payload: Partial<CreateTutorialRequest>): Promise<AuthoringTutorialDetailDTO> {
        return request<AuthoringTutorialDetailDTO>(`/api/tutorials/${String(id)}`, { method: 'PATCH', data: payload })
    },
    getSource(id: string | number): Promise<string> {
        return requestNullable<{ content: string }>(`/api/me/tutorials/${String(id)}/source`).then((data) => data?.content ?? '')
    },
    saveSource(id: string | number, content: string): Promise<void> {
        return requestVoid(`/api/me/tutorials/${String(id)}/source`, { method: 'PUT', data: { content } })
    },
    validateSource(id: string | number, content: string): Promise<SourceValidationDTO> {
        return request<SourceValidationDTO>(`/api/me/tutorials/${String(id)}/source/validate`, { method: 'POST', data: { content } })
    },
    createUploadSession(payload: CreateUploadSessionRequest): Promise<UploadSessionDTO> {
        return request<UploadSessionDTO>('/api/resources/upload-sessions', { method: 'POST', data: payload })
    },
    completeUploadSession(id: string, payload: CompleteUploadSessionRequest = {}): Promise<UploadSessionDTO> {
        return request<UploadSessionDTO>(`/api/resources/upload-sessions/${id}/complete`, { method: 'POST', data: payload })
    },
    startTranscode(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return request<TranscodeStatusDTO>(`/api/me/tutorials/${String(tutorialId)}/videos/${String(videoId)}/transcode`, { method: 'POST' })
    },
    getTranscodeStatus(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return request<TranscodeStatusDTO>(`/api/me/tutorials/${String(tutorialId)}/videos/${String(videoId)}/transcode-status`)
    },
    retryTranscode(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return request<TranscodeStatusDTO>(`/api/me/tutorials/${String(tutorialId)}/videos/${String(videoId)}/retry-transcode`, { method: 'POST' })
    },
    getPreviewWorkspace(id: string | number): Promise<AuthoringPreviewWorkspaceDTO> {
        return request<AuthoringPreviewWorkspaceDTO>(`/api/me/tutorials/${String(id)}/preview-workspace`)
    },
    submitReview(id: string | number): Promise<void> {
        return requestVoid(`/api/tutorials/${String(id)}/submit-review`, { method: 'POST' })
    },
    withdrawReview(id: string | number): Promise<void> {
        return requestVoid(`/api/tutorials/${String(id)}/withdraw-review`, { method: 'POST' })
    },
    withdrawToDraft(id: string | number): Promise<AuthoringTutorialDetailDTO> {
        return request<AuthoringTutorialDetailDTO>(`/api/me/tutorials/${String(id)}/withdraw-to-draft`, { method: 'POST' })
    },
    deleteDraft(id: string | number): Promise<void> {
        return requestVoid(`/api/tutorials/${String(id)}`, { method: 'DELETE' })
    },
}

export const creatorApi = creatorRepository
