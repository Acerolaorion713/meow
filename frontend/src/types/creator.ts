import type { PageResponse } from '@/types/api'
import type { UploadSessionDTO as ResourceUploadSessionDTO } from '@/types/resource'
import type { WorkspaceDTO } from '@/types/workspace'

export type TutorialStatus = 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'PUBLISHED' | 'REJECTED' | 'WITHDRAWN' | 'ARCHIVED'
export type TutorialReviewStatus = 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type VideoStatus = 'EMPTY' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED'
export type VideoPlaybackType = 'MP4' | 'HLS'
export type VideoTrackKind = 'SUBTITLE' | 'CAPTION'
export type VideoTrackStatus = 'UPLOADED' | 'READY' | 'FAILED'
export type MediaPipelineStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED'
export type ResourceType = 'VIDEO' | 'MARKDOWN' | 'COVER' | 'VTT'
export type UploadPurpose = 'PRIMARY_VIDEO' | 'SOURCE_MARKDOWN' | 'COVER' | 'SUBTITLE'
export type AuthoringSort = 'UPDATED_DESC' | 'CREATED_DESC' | 'SUBMITTED_DESC'
export type AuthoringListStatusFilter = TutorialStatus | 'ALL' | 'PROCESSING'

export interface AuthoringTutorialQuery {
    status?: AuthoringListStatusFilter
    reviewStatus?: TutorialReviewStatus | 'ALL'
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
    community: { id: number | string; name: string; slug: string }
    coverUrl: string | null
    primaryVideo: AuthoringVideoDTO | null
    hasSource: boolean
    hasSubtitle: boolean
    updatedAt: string
    submittedAt?: string | null
}

export interface AuthoringTutorialDetailDTO extends AuthoringTutorialListItemDTO {
    createdAt: string
    tracks: AuthoringVideoTrackDTO[]
}

export interface AuthoringVideoDTO {
    id: number | string
    status: VideoStatus
    playbackType: VideoPlaybackType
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
    url: string
    status: VideoTrackStatus
}

export interface SourceValidationIssueDTO {
    code: string
    message: string
    stepIndex?: number | null
}

export interface SourceValidationDTO {
    valid: boolean
    stepCount: number
    errors: SourceValidationIssueDTO[]
    hints: SourceValidationIssueDTO[]
}

export interface TranscodeStatusDTO {
    videoId: number | string
    status: VideoStatus
    pipeline: {
        status: MediaPipelineStatus
        progress: number
        message: string
    } | null
}

export interface AuthoringPreviewWorkspaceDTO extends WorkspaceDTO {
    ready: boolean
    blockers: string[]
}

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
}
