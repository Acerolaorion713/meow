import { apiClient } from '@/api/client'
import { uploadSessionToResource } from '@/api/resource'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { ApiResponse } from '@/types/api'
import type { CompleteUploadSessionRequest, ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

export const resourceApi = {
    async uploadResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
        const session = await resourceApi.createUploadSession(file, input)
        await fetch(resolveFileUrl(session.uploadUrl), {
            method: 'PUT',
            headers: {
                'Content-Type': file.type || 'application/octet-stream',
                ...(session.writeToken ? { Authorization: `Bearer ${session.writeToken}` } : {}),
            },
            body: file,
        })
        return uploadSessionToResource(await resourceApi.completeUploadSession(session.uploadSessionId, { sizeBytes: file.size }))
    },
    async createUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
        const response = await apiClient.post<ApiResponse<UploadSessionDTO>>('/api/resources/upload-sessions', {
            ...input,
            fileName: file.name,
            contentType: file.type || 'application/octet-stream',
            sizeBytes: file.size,
        })
        const session = response.data.data
        if (!session) throw new Error('Upload session response is empty')
        return session
    },
    async getUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        const response = await apiClient.get<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}`)
        const session = response.data.data
        if (!session) throw new Error('Upload session response is empty')
        return session
    },
    async completeUploadSession(uploadSessionId: string, payload: CompleteUploadSessionRequest = {}): Promise<UploadSessionDTO> {
        const response = await apiClient.post<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}/complete`, payload)
        const session = response.data.data
        if (!session) throw new Error('Upload session response is empty')
        return session
    },
    async cancelUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        const response = await apiClient.post<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}/cancel`)
        const session = response.data.data
        if (!session) throw new Error('Upload session response is empty')
        return session
    },
}

export const resourceRepository = resourceApi
