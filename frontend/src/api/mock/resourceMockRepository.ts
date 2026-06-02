import { mockDelay } from '@/api/mock/mockDelay'
import { mockResourceFromSession, mockStore } from '@/api/mock/mockStore'
import { MOCK_MEDIA } from '@/api/mock/mockPaths'
import type { ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'

const sessions = new Map<string, UploadSessionDTO>()

function fallbackSession(uploadSessionId: string): UploadSessionDTO {
    return {
        uploadSessionId,
        resourceId: Date.now(),
        resourceType: 'IMAGE',
        ownerType: 'USER',
        ownerId: 1,
        purpose: 'upload_avatar',
        url: MOCK_MEDIA.placeholders.avatar,
        uploadUrl: MOCK_MEDIA.placeholders.avatar,
        writeToken: null,
        fileName: null,
        contentType: null,
        sizeBytes: null,
        sha256: null,
        status: 'READY',
        writeTokenExpiresAt: null,
        expiresAt: new Date().toISOString(),
    }
}

export const resourceMockRepository = {
    createUploadSession(file: File, input: UploadResourceInput): Promise<UploadSessionDTO> {
        const session = mockStore.createResourceSession(file, input)
        sessions.set(session.uploadSessionId, session)
        return mockDelay(session)
    },
    getUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        return mockDelay(sessions.get(uploadSessionId) ?? [...sessions.values()][0] ?? fallbackSession(uploadSessionId))
    },
    completeUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        const session = sessions.get(uploadSessionId)
        if (session) session.status = 'READY'
        return mockDelay(session ?? [...sessions.values()][0] ?? fallbackSession(uploadSessionId))
    },
    cancelUploadSession(uploadSessionId: string): Promise<UploadSessionDTO> {
        const session = sessions.get(uploadSessionId)
        if (session) session.status = 'CANCELED'
        return mockDelay(session ?? [...sessions.values()][0] ?? fallbackSession(uploadSessionId))
    },
    async uploadResource(file: File, input: UploadResourceInput): Promise<ResourceDTO> {
        const session = await this.createUploadSession(file, input)
        const completed = await this.completeUploadSession(session.uploadSessionId)
        return mockDelay(mockResourceFromSession(completed))
    },
}
