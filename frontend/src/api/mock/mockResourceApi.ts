import type { ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

export function uploadMockResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
    return Promise.resolve({
        id: Date.now(),
        resourceType: input.resourceType,
        url: URL.createObjectURL(file),
        contentType: file.type || 'application/octet-stream',
        sizeBytes: file.size,
        visibility: 'PUBLIC',
        status: 'READY',
    })
}

export function getMockUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
    return Promise.resolve({
        uploadSessionId,
        resourceId: null,
        resourceType: 'ATTACHMENT',
        ownerType: 'USER',
        ownerId: 1,
        purpose: 'upload_avatar',
        url: '',
        uploadUrl: '',
        writeToken: null,
        fileName: null,
        contentType: null,
        sizeBytes: null,
        sha256: null,
        status: 'CREATED',
        writeTokenExpiresAt: null,
        expiresAt: new Date(Date.now() + 3600000).toISOString(),
    })
}
