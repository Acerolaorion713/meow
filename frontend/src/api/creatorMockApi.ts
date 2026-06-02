/**
 * @deprecated Use creatorMockRepository from '@/api/mock/creatorMockRepository' directly.
 * This file is kept as a compatibility forwarding layer.
 */
import { creatorMockRepository } from '@/api/mock/creatorMockRepository'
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

export const creatorMockApi = {
    listTutorials(query: AuthoringTutorialQuery): Promise<AuthoringTutorialPage> {
        return creatorMockRepository.listTutorials(query)
    },
    getTutorial(id: string | number): Promise<AuthoringTutorialDetailDTO> {
        return creatorMockRepository.getTutorial(id)
    },
    createTutorial(payload: CreateTutorialRequest): Promise<AuthoringTutorialDetailDTO> {
        return creatorMockRepository.createTutorial(payload)
    },
    getSource(id: string | number): Promise<string> {
        return creatorMockRepository.getSource(id)
    },
    saveSource(id: string | number, content: string): Promise<void> {
        return creatorMockRepository.saveSource(id, content)
    },
    validateSource(id: string | number, content: string): Promise<SourceValidationDTO> {
        return creatorMockRepository.validateSource(id, content)
    },
    createUploadSession(payload: { purpose: UploadPurpose; filename: string }): Promise<UploadSessionDTO> {
        return creatorMockRepository.createUploadSession(payload)
    },
    completeUploadSession(id: string): Promise<UploadSessionDTO> {
        return creatorMockRepository.completeUploadSession(id)
    },
    startTranscode(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return creatorMockRepository.startTranscode(tutorialId, videoId)
    },
    getTranscodeStatus(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return creatorMockRepository.getTranscodeStatus(tutorialId, videoId)
    },
    retryTranscode(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return creatorMockRepository.retryTranscode(tutorialId, videoId)
    },
    getPreviewWorkspace(id: string | number): Promise<AuthoringPreviewWorkspaceDTO> {
        return creatorMockRepository.getPreviewWorkspace(id)
    },
    submitReview(id: string | number): Promise<void> {
        return creatorMockRepository.submitReview(id)
    },
    withdrawReview(id: string | number): Promise<void> {
        return creatorMockRepository.withdrawReview(id)
    },
}
