import type { PageResponse } from '@/types/api'
import type { VideoPlaybackType, VideoTrackKind } from '@/types/creator'

export type AdminReviewStatusFilter = 'ALL' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED'
export type AdminReviewSort = 'SUBMITTED_DESC' | 'SUBMITTED_ASC'
export type StructureIssueLevel = 'ERROR' | 'WARNING'
export type StepAuditStatus = 'UNREVIEWED' | 'APPROVED' | 'ISSUE'
export type StepIssueType = 'CONTENT' | 'TIMING' | 'STRUCTURE' | 'SUBTITLE' | 'OTHER'

export interface AdminReviewOverviewDTO {
    pendingCount: number
    approvedCount: number
    rejectedCount: number
}

export interface AdminReviewListItemDTO {
    id: number | string
    title: string
    summary: string
    reviewStatus: Exclude<AdminReviewStatusFilter, 'ALL'>
    author: { id: number | string; nickname: string; avatarUrl: string | null }
    community: { id: number | string; name: string; slug: string }
    durationMs: number
    submittedAt: string
    coverUrl: string | null
}

export interface AdminReviewDetailDTO extends AdminReviewListItemDTO {
    video: AdminReviewVideoDTO
    sourceMarkdown: string
    structureCheck: AdminStructureCheckDTO
    reviewRecords: AdminReviewRecordDTO[]
}

export interface AdminReviewVideoDTO {
    id: number | string
    playbackType: VideoPlaybackType
    playbackUrl: string
    posterUrl: string | null
    durationMs: number
    tracks: AdminVideoTrackDTO[]
}

export interface AdminVideoTrackDTO {
    kind: VideoTrackKind
    language: string
    label: string
    url: string
}

export interface AdminStructureCheckDTO {
    valid: boolean
    errorCount: number
    warningCount: number
    issues: AdminStructureIssueDTO[]
    parsedSteps: AdminParsedStepDTO[]
}

export interface AdminStructureIssueDTO {
    level: StructureIssueLevel
    code: string
    message: string
    stepIndex?: number | null
}

export interface AdminParsedStepDTO {
    stepIndex: number
    title: string
    timeStartMs: number | null
    timeEndMs: number | null
    brief: string | null
    issues: AdminStructureIssueDTO[]
}

export interface AdminReviewRecordDTO {
    id: number | string
    action: 'SUBMIT' | 'APPROVE' | 'REJECT' | 'WITHDRAW'
    operatorName: string
    reason?: string | null
    createdAt: string
}

export interface StepAuditDraft {
    stepIndex: number
    stepTitle: string
    status: StepAuditStatus
    issueType?: StepIssueType
    note?: string
}

export interface AdminReviewQuery {
    reviewStatus: AdminReviewStatusFilter
    keyword?: string
    page: number
    size: number
    sort: AdminReviewSort
}

export type AdminReviewPage = PageResponse<AdminReviewListItemDTO>

export type AdminReviewDetailViewModel = AdminReviewDetailDTO
export type AdminReviewStepViewModel = AdminParsedStepDTO

export interface AdminReviewStructureViewModel {
    totalSteps: number
    hasBlockingStructureError: boolean
    hasSubtitle: boolean
    missingTimestampSteps: number[]
    displayedStructureIssues: string[]
    hasStructureWarning: boolean
}
