import { apiClient } from '@/api/client'
import { uploadSessionToResource } from '@/api/adapters/resourceAdapter'
import type { ApiResponse } from '@/types/api'
import type { ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

export async function createRealUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
    const response = await apiClient.post<ApiResponse<UploadSessionDTO>>('/api/resources/upload-sessions', {
        ...input,
        fileName: file.name,
        contentType: file.type || 'application/octet-stream',
        sizeBytes: file.size,
    })
    const session = response.data.data
    if (!session) throw new Error('Upload session response is empty')
    return session
}

export async function getRealUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
    const response = await apiClient.get<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}`)
    const session = response.data.data
    if (!session) throw new Error('Upload session response is empty')
    return session
}

export async function completeRealUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
    const response = await apiClient.post<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}/complete`)
    const session = response.data.data
    if (!session) throw new Error('Upload session response is empty')
    return session
}

export async function cancelRealUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
    const response = await apiClient.post<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}/cancel`)
    const session = response.data.data
    if (!session) throw new Error('Upload session response is empty')
    return session
}

export async function uploadRealResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
    const session = await createRealUploadSession(file, input)
    await fetch(session.uploadUrl, {
        method: 'PUT',
        headers: {
            Authorization: `Bearer ${session.writeToken ?? ''}`,
            'Content-Type': file.type || 'application/octet-stream',
        },
        body: file,
    })
    return uploadSessionToResource(await completeRealUploadSession(session.uploadSessionId))
}
