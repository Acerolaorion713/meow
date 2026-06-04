import { apiClient } from '@/api/client'
import { uploadSessionToResource } from '@/api/adapters/resourceAdapter'
import { env } from '@/config/env'
import type { ApiResponse } from '@/types/api'
import type { CompleteUploadSessionRequest, ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

function resolveFileUrl(url: string): string {
    if (url.startsWith('http://') || url.startsWith('https://')) return url
    return `${String(env.apiBaseUrl)}${url}`
}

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

export async function completeRealUploadSession(uploadSessionId: string, payload: CompleteUploadSessionRequest = {}): Promise<UploadSessionDTO> {
    const response = await apiClient.post<ApiResponse<UploadSessionDTO>>(`/api/resources/upload-sessions/${uploadSessionId}/complete`, payload)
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
    await fetch(resolveFileUrl(session.uploadUrl), {
        method: 'PUT',
        headers: {
            'Content-Type': file.type || 'application/octet-stream',
            ...(session.writeToken ? { Authorization: `Bearer ${session.writeToken}` } : {}),
        },
        body: file,
    })
    return uploadSessionToResource(await completeRealUploadSession(session.uploadSessionId, { sizeBytes: file.size }))
}
