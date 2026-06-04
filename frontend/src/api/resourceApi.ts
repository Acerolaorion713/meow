import { resourceRepository } from '@/api/repository'
import type { CompleteUploadSessionRequest, ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

export const resourceApi = {
    uploadResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
        return resourceRepository.uploadResource(file, input)
    },
    createUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
        return resourceRepository.createUploadSession(file, input)
    },
    getUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return resourceRepository.getUploadSession(uploadSessionId)
    },
    completeUploadSession(uploadSessionId: string, payload: CompleteUploadSessionRequest = {}): Promise<UploadSessionDTO> {
        return resourceRepository.completeUploadSession(uploadSessionId, payload)
    },
    cancelUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return resourceRepository.cancelUploadSession(uploadSessionId)
    },
}
