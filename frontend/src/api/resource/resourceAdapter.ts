import type { ResourceDTO, UploadSessionDTO } from '@/types/resource'

export function uploadSessionToResource(session: UploadSessionDTO): ResourceDTO {
    return {
        id: session.resourceId ?? Date.now(),
        resourceType: session.resourceType,
        url: session.url,
        contentType: session.contentType,
        sizeBytes: session.sizeBytes,
        visibility: session.url.startsWith('/file/public/') ? 'PUBLIC' : 'PRIVATE',
        status: session.status === 'COMPLETED' ? 'READY' : 'CREATED',
    }
}
