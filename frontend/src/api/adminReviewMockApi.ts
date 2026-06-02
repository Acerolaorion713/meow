import type {
    AdminReviewDetailDTO,
    AdminReviewOverviewDTO,
    AdminReviewPage,
    AdminReviewQuery,
    AdminReviewRecordDTO,
    AdminStructureCheckDTO,
} from '@/types/adminReview'
import { parseDSL } from '@/utils/compiler'

async function loadJson<T>(path: string): Promise<T> {
    const response = await fetch(path)
    if (!response.ok) throw new Error(`mock 数据加载失败: ${path}`)
    return (await response.json()) as T
}

async function loadText(path: string): Promise<string> {
    const response = await fetch(path)
    if (!response.ok) throw new Error(`mock 文本加载失败: ${path}`)
    return response.text()
}

function withUploadDemoSource(detail: AdminReviewDetailDTO, sourceMarkdown: string): AdminReviewDetailDTO {
    const parsedSteps = parseDSL(sourceMarkdown).map((step, index) => ({
        stepIndex: index + 1,
        title: step.title,
        timeStartMs: step.startMs ?? null,
        timeEndMs: step.endMs ?? null,
        brief: step.briefHtmlContent ? '已解析省流内容' : null,
        issues: [],
    }))
    const issues = detail.structureCheck.issues.filter((issue) => !issue.code.toUpperCase().includes('BRIEF') && !issue.message.includes('省流'))

    return {
        ...detail,
        sourceMarkdown,
        structureCheck: {
            ...detail.structureCheck,
            parsedSteps,
            issues,
            errorCount: issues.filter((issue) => issue.level === 'ERROR').length,
            warningCount: issues.filter((issue) => issue.level === 'WARNING').length,
            valid: issues.every((issue) => issue.level !== 'ERROR'),
        },
    }
}

export const adminReviewMockApi = {
    getOverview(): Promise<AdminReviewOverviewDTO> {
        return loadJson<AdminReviewOverviewDTO>('/mock/admin/review-overview.json')
    },
    async listReviews(query: AdminReviewQuery): Promise<AdminReviewPage> {
        const data = await loadJson<AdminReviewPage>('/mock/admin/reviews.json')
        const keyword = query.keyword?.trim().toLowerCase() ?? ''
        const items = data.items.filter((item) => {
            const statusMatched = query.reviewStatus === 'ALL' || item.reviewStatus === query.reviewStatus
            const keywordMatched = !keyword || `${item.title} ${item.summary} ${item.author.nickname}`.toLowerCase().includes(keyword)
            return statusMatched && keywordMatched
        })
        const start = (query.page - 1) * query.size
        return { items: items.slice(start, start + query.size), page: query.page, size: query.size, total: items.length, hasNext: start + query.size < items.length }
    },
    async getDetail(id: string | number): Promise<AdminReviewDetailDTO> {
        const detail = await loadJson<AdminReviewDetailDTO>(`/mock/admin/review-detail-${String(id)}.json`)
        const sourceMarkdown = await loadText('/mock/upload-demo/tutorial.md')
        return withUploadDemoSource(detail, sourceMarkdown)
    },
    getStructureCheck(id: string | number): Promise<AdminStructureCheckDTO> {
        return loadJson<AdminStructureCheckDTO>(`/mock/admin/structure-check-${String(id)}.json`)
    },
    getRecords(id: string | number): Promise<AdminReviewRecordDTO[]> {
        return loadJson<AdminReviewRecordDTO[]>(`/mock/admin/review-records-${String(id)}.json`)
    },
    async approve(): Promise<void> {
        await Promise.resolve()
    },
    async reject(): Promise<void> {
        await Promise.resolve()
    },
}
