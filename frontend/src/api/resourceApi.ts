import {
    cancelRealUploadSession,
    completeRealUploadSession,
    createRealUploadSession,
    getRealUploadSession,
    uploadRealResource,
} from '@/api/real/resourceRealApi'
import type { ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

export const resourceApi = {
    uploadResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
        return uploadRealResource(file, input)
    },
    createUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
        return createRealUploadSession(file, input)
    },
    getUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return getRealUploadSession(uploadSessionId)
    },
    completeUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return completeRealUploadSession(uploadSessionId)
    },
    cancelUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return cancelRealUploadSession(uploadSessionId)
    },
}
