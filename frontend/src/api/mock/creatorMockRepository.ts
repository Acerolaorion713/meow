import { creatorMockStore } from '@/api/mock/mockStore'
import { mockDelay } from '@/api/mock/mockDelay'
import type {
    AuthoringPreviewWorkspaceDTO,
    AuthoringTutorialDetailDTO,
    AuthoringTutorialPage,
    AuthoringTutorialQuery,
    CreateTutorialRequest,
    SourceValidationDTO,
    TranscodeStatusDTO,
    UploadPurpose,
    UploadSessionDTO,
} from '@/types/creator'

export const creatorMockRepository = {
    listTutorials(query: AuthoringTutorialQuery): Promise<AuthoringTutorialPage> {
        return mockDelay(creatorMockStore.list(query))
    },
    getTutorial(id: string | number): Promise<AuthoringTutorialDetailDTO> {
        return mockDelay(creatorMockStore.detail(id))
    },
    createTutorial(payload: CreateTutorialRequest): Promise<AuthoringTutorialDetailDTO> {
        return mockDelay(creatorMockStore.create(payload))
    },
    getSource(_id: string | number): Promise<string> {
        return mockDelay(creatorMockStore.source)
    },
    saveSource(_id: string | number, content: string): Promise<void> {
        creatorMockStore.source = content
        return mockDelay(undefined)
    },
    validateSource(_id: string | number, content: string): Promise<SourceValidationDTO> {
        return mockDelay(creatorMockStore.validate(content))
    },
    createUploadSession(payload: { tutorialId?: string | number; purpose: UploadPurpose; filename?: string }): Promise<UploadSessionDTO> {
        return mockDelay(creatorMockStore.uploadSession(payload.purpose))
    },
    completeUploadSession(id: string): Promise<UploadSessionDTO> {
        return mockDelay({ uploadSessionId: id, uploadUrl: '/mock/media/videos/101/hls/master.m3u8', resourceId: id, status: 'COMPLETED' })
    },
    startTranscode(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return mockDelay(creatorMockStore.transcode(videoId))
    },
    getTranscodeStatus(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return mockDelay(creatorMockStore.transcode(videoId, true))
    },
    retryTranscode(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return mockDelay(creatorMockStore.transcode(videoId))
    },
    getPreviewWorkspace(_id: string | number): Promise<AuthoringPreviewWorkspaceDTO> {
        return mockDelay(creatorMockStore.preview())
    },
    submitReview(id: string | number): Promise<void> {
        creatorMockStore.submit(id)
        return mockDelay(undefined)
    },
    withdrawReview(id: string | number): Promise<void> {
        creatorMockStore.withdraw(id)
        return mockDelay(undefined)
    },
}
