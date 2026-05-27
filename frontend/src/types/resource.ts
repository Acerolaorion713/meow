export type ResourceType = 'IMAGE' | 'VIDEO' | 'TUTORIAL_SOURCE' | 'SUBTITLE' | 'ATTACHMENT' | 'AVATAR'

export type ResourceOwnerType = 'USER' | 'COMMUNITY' | 'TUTORIAL' | 'VIDEO'

export type UploadPurpose =
    | 'upload_cover'
    | 'upload_avatar'
    | 'upload_source_video'
    | 'upload_tutorial_source'
    | 'upload_subtitle'

export interface UploadResourceInput {
    resourceType: ResourceType
    ownerType: ResourceOwnerType
    ownerId: number
    purpose: UploadPurpose
    metadata?: Record<string, string>
}

export interface UploadSessionDTO {
    uploadSessionId: string
    resourceId: number | null
    resourceType: ResourceType
    ownerType: ResourceOwnerType
    ownerId: number
    purpose: UploadPurpose
    url: string
    uploadUrl: string
    writeToken: string | null
    fileName: string | null
    contentType: string | null
    sizeBytes: number | null
    sha256: string | null
    status: string
    writeTokenExpiresAt: string | null
    expiresAt: string
    completedAt?: string | null
    canceledAt?: string | null
}

export interface ResourceDTO {
    id: number
    resourceType: ResourceType
    url: string
    contentType: string | null
    sizeBytes: number | null
    visibility: 'PUBLIC' | 'PRIVATE'
    status: 'CREATED' | 'READY' | 'FAILED'
}
