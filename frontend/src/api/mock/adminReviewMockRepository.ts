import { adminMockStore, getMockTutorialSource } from '@/api/mock/mockStore'
import { mockDelay } from '@/api/mock/mockDelay'
import type {
    AdminReviewDetailDTO,
    AdminReviewOverviewDTO,
    AdminReviewPage,
    AdminReviewQuery,
    AdminReviewRecordDTO,
    AdminStructureCheckDTO,
} from '@/types/adminReview'

export const adminReviewMockRepository = {
    getOverview(): Promise<AdminReviewOverviewDTO> {
        return mockDelay(adminMockStore.overview())
    },
    listReviews(query: AdminReviewQuery): Promise<AdminReviewPage> {
        return mockDelay(adminMockStore.list(query))
    },
    async getDetail(id: string | number): Promise<AdminReviewDetailDTO> {
        const base = adminMockStore.detail(id)
        const sourceMarkdown = await getMockTutorialSource(Number(id))
        return mockDelay({ ...base, sourceMarkdown })
    },
    getStructureCheck(_id: string | number): Promise<AdminStructureCheckDTO> {
        return mockDelay(adminMockStore.structure())
    },
    getRecords(_id: string | number): Promise<AdminReviewRecordDTO[]> {
        return mockDelay(adminMockStore.records())
    },
    approve(id: string | number): Promise<void> {
        adminMockStore.approve(id)
        return mockDelay(undefined)
    },
    reject(id: string | number, reason: string): Promise<void> {
        adminMockStore.reject(id, reason)
        return mockDelay(undefined)
    },
}
