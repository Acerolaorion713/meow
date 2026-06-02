/**
 * @deprecated Use adminReviewMockRepository from '@/api/mock/adminReviewMockRepository' directly.
 * This file is kept as a compatibility forwarding layer.
 */
import { adminReviewMockRepository } from '@/api/mock/adminReviewMockRepository'
import type {
    AdminReviewDetailDTO,
    AdminReviewOverviewDTO,
    AdminReviewPage,
    AdminReviewQuery,
    AdminReviewRecordDTO,
    AdminStructureCheckDTO,
} from '@/types/adminReview'

export const adminReviewMockApi = {
    getOverview(): Promise<AdminReviewOverviewDTO> {
        return adminReviewMockRepository.getOverview()
    },
    listReviews(query: AdminReviewQuery): Promise<AdminReviewPage> {
        return adminReviewMockRepository.listReviews(query)
    },
    getDetail(id: string | number): Promise<AdminReviewDetailDTO> {
        return adminReviewMockRepository.getDetail(id)
    },
    getStructureCheck(id: string | number): Promise<AdminStructureCheckDTO> {
        return adminReviewMockRepository.getStructureCheck(id)
    },
    getRecords(id: string | number): Promise<AdminReviewRecordDTO[]> {
        return adminReviewMockRepository.getRecords(id)
    },
    approve(id: string | number): Promise<void> {
        return adminReviewMockRepository.approve(id)
    },
    reject(id: string | number, reason: string): Promise<void> {
        return adminReviewMockRepository.reject(id, reason)
    },
}
