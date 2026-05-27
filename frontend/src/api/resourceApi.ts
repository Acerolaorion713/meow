import { shouldUseRealApi } from '@/api/env'
import { getMockUploadSession, uploadMockResource } from '@/api/mock/mockResourceApi'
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
        return shouldUseRealApi('resourceUpload') ? uploadRealResource(file, input) : uploadMockResource(file, input)
    },
    createUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
        return shouldUseRealApi('resourceUpload')
            ? createRealUploadSession(file, input)
            : getMockUploadSession(`mock-${String(Date.now())}`)
    },
    getUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return shouldUseRealApi('resourceUpload') ? getRealUploadSession(uploadSessionId) : getMockUploadSession(uploadSessionId)
    },
    completeUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return shouldUseRealApi('resourceUpload') ? completeRealUploadSession(uploadSessionId) : getMockUploadSession(uploadSessionId)
    },
    cancelUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return shouldUseRealApi('resourceUpload') ? cancelRealUploadSession(uploadSessionId) : getMockUploadSession(uploadSessionId)
    },
}
