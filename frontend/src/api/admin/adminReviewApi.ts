import { request, requestVoid } from '@/utils/api'
import type {
    AdminReviewDetailDTO,
    AdminReviewOverviewDTO,
    AdminReviewPage,
    AdminReviewQuery,
    AdminReviewRecordDTO,
    AdminStructureCheckDTO,
} from '@/types/adminReview'
import type { UserStatus } from '@/types/profile'

export interface AdminUserModerationDTO {
    id: number | string
    username: string
    nickname: string
    status: UserStatus
}

export const adminReviewRepository = {
    getOverview(): Promise<AdminReviewOverviewDTO> {
        return request<AdminReviewOverviewDTO>('/api/admin/reviews/overview')
    },
    listReviews(query: AdminReviewQuery): Promise<AdminReviewPage> {
        return request<AdminReviewPage>('/api/admin/reviews', { params: query })
    },
    getDetail(id: string | number): Promise<AdminReviewDetailDTO> {
        return request<AdminReviewDetailDTO>(`/api/admin/reviews/${String(id)}`)
    },
    getStructureCheck(id: string | number): Promise<AdminStructureCheckDTO> {
        return request<AdminStructureCheckDTO>(`/api/admin/reviews/${String(id)}/structure-check`)
    },
    getRecords(id: string | number): Promise<AdminReviewRecordDTO[]> {
        return request<AdminReviewRecordDTO[]>(`/api/admin/reviews/${String(id)}/records`)
    },
    approve(id: string | number): Promise<void> {
        return requestVoid(`/api/tutorials/${String(id)}/review/approve`, { method: 'POST' })
    },
    reject(id: string | number, reason: string): Promise<void> {
        return requestVoid(`/api/tutorials/${String(id)}/review/reject`, { method: 'POST', data: { reason } })
    },
    delistTutorial(id: string | number, reason?: string): Promise<AdminReviewDetailDTO['tutorial']> {
        return request<AdminReviewDetailDTO['tutorial']>(`/api/admin/tutorials/${String(id)}/delist`, {
            method: 'POST',
            data: reason?.trim() ? { reason: reason.trim() } : {},
        })
    },
    restoreTutorial(id: string | number): Promise<AdminReviewDetailDTO['tutorial']> {
        return request<AdminReviewDetailDTO['tutorial']>(`/api/admin/tutorials/${String(id)}/restore`, { method: 'POST' })
    },
    banUser(id: string | number, reason?: string): Promise<AdminUserModerationDTO> {
        return request<AdminUserModerationDTO>(`/api/admin/users/${String(id)}/ban`, {
            method: 'POST',
            data: reason?.trim() ? { reason: reason.trim() } : {},
        })
    },
    unbanUser(id: string | number): Promise<AdminUserModerationDTO> {
        return request<AdminUserModerationDTO>(`/api/admin/users/${String(id)}/unban`, { method: 'POST' })
    },
}

export const adminReviewApi = adminReviewRepository
