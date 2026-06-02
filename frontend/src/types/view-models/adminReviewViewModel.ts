import type { AdminParsedStepDTO, AdminReviewDetailDTO } from '@/types/adminReview'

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
