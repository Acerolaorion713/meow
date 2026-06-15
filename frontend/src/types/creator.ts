import type { PageResponse } from '@/types/api'
import type { UploadSessionDTO as ResourceUploadSessionDTO } from '@/types/resource'
import type { WorkspaceDTO } from '@/types/workspace'

export type TutorialStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
export type TutorialReviewStatus = 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type VideoStatus = 'EMPTY' | 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'REPLACED' | 'DELETED'
export type VideoPlaybackType = 'MP4' | 'HLS'
export type VideoTrackKind = 'SUBTITLE' | 'CAPTION'
export type VideoTrackStatus = 'UPLOADED' | 'READY' | 'FAILED'
export type MediaPipelineStatus = 'CREATED' | 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELED'
export type ResourceType = 'VIDEO' | 'MARKDOWN' | 'COVER' | 'VTT'
export type UploadPurpose = 'PRIMARY_VIDEO' | 'SOURCE_MARKDOWN' | 'COVER' | 'SUBTITLE'
export type AuthoringSort = 'UPDATED_DESC' | 'CREATED_DESC' | 'PUBLISHED_DESC'
export type AuthoringListStatusFilter = TutorialStatus
export type CreatorListFilter =
    | 'ALL'
    | TutorialStatus
    | TutorialReviewStatus
    | 'VIDEO_PROCESSING'
export type AuthoringStatusFilter = CreatorListFilter

export interface AuthoringTutorialQuery {
    status?: TutorialStatus
    reviewStatus?: TutorialReviewStatus
    keyword?: string
    page: number
    size: number
    sort: AuthoringSort
}

export interface AuthoringTutorialListItemDTO {
    id: number | string
    title: string
    summary: string
    status: TutorialStatus
    reviewStatus: TutorialReviewStatus
    rejectedReason?: string | null
    community: { id: number | string; name: string; slug: string }
    coverUrl: string | null
    primaryVideo: AuthoringVideoDTO | null
    hasSource: boolean
    hasSubtitle: boolean
    updatedAt: string
    submittedAt?: string | null
    deletedAt?: string | null
    publishedAt?: string | null
    authorOwned?: boolean
    canEdit?: boolean
    canRestore?: boolean
}

export interface AuthoringTutorialDetailDTO extends AuthoringTutorialListItemDTO {
    createdAt: string
    tracks: AuthoringVideoTrackDTO[]
    source?: AuthoringResourceRefDTO | null
    sourceUrl?: string | null
    publicSourceUrl?: string | null
}

export interface AuthoringResourceRefDTO {
    resourceId?: number | string | null
    url: string
    resourceType?: string | null
    status?: string | null
    contentType?: string | null
    sha256?: string | null
    updatedAt?: string | null
}

export interface AuthoringVideoDTO {
    id: number | string
    status: VideoStatus
    playbackType: VideoPlaybackType
    sourceUrl?: string | null
    playbackUrl: string | null
    posterUrl: string | null
    durationMs: number | null
    resourceId?: number | string | null
}

export interface AuthoringVideoTrackDTO {
    id: number | string
    kind: VideoTrackKind
    language: string
    label: string
    url?: string | null
    rawUrl?: string | null
    vttUrl?: string | null
    status: VideoTrackStatus
}

export interface SourceValidationIssueDTO {
    code: string
    message: string
    line?: number | null
    severity?: 'ERROR' | 'WARNING' | 'INFO'
    stepIndex?: number | null
    stepTitle?: string | null
    suggestion?: string | null
}

export interface SourceValidationDTO {
    valid: boolean
    stepCount: number
    errors: SourceValidationIssueDTO[]
    hints: SourceValidationIssueDTO[]
}

export interface TranscodeStatusDTO {
    tutorialId: number | string
    videoId: number | string
    videoStatus: VideoStatus
    status: VideoStatus
    pipelineStatus: MediaPipelineStatus | null
    pipelineId: string | null
    playbackType: VideoPlaybackType | null
    playbackUrl: string | null
    posterUrl: string | null
    durationMs: number | null
    width: number | null
    height: number | null
    mediaSubmittedAt?: string | null
    mediaCompletedAt?: string | null
    errorMessage?: string | null
    pipeline: {
        pipelineId: string | null
        status: MediaPipelineStatus | null
        errorMessage: string | null
        submittedAt: string | null
        completedAt: string | null
    } | null
}

export type AuthoringPreviewWorkspaceDTO = WorkspaceDTO

export interface CreateTutorialRequest {
    title: string
    summary: string
    communityId: number | string
}

export type UploadSessionDTO = ResourceUploadSessionDTO

export type AuthoringTutorialPage = PageResponse<AuthoringTutorialListItemDTO>

export interface CreatorEditorStepViewModel {
    index: number
    title: string
    startTimeMs: number | null
    endTimeMs: number | null
}

export type CreatorEditorModeViewModel = 'source' | 'split' | 'preview'

export type CreatorPreviewWorkspaceViewModel = import('@/types/canvas').CanvasWorkspaceViewModel

export interface CreatorPreviewSubmitViewModel {
    tutorialId: string
    blockers: string[]
    submitted: boolean
}

export interface CreatorUploadForm {
    title: string
    summary: string
    communityId: number
}

export interface CreatorUploadCardViewModel {
    title: string
    purpose: UploadPurpose
    required: boolean
    icon: string
    hint: string
    fileName?: string | null
    previewUrl?: string | null
    state?: 'EMPTY' | 'UPLOADING' | 'READY' | 'FAILED' | 'CANCELED'
}
