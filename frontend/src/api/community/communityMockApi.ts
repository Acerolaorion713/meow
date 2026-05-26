import type { ApiResponse, HomeTutorialDTO, HomeTutorialQuery, PageResponse } from '@/types/home'
import type { CommunityCategoriesDTO, CommunityTutorialDTO } from '@/types/community'

const MOCK_ROOT = '/mock/community'

async function fetchMockResponse<T>(url: string): Promise<T | null> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} load failed (${String(response.status)})`)
    }

    const body = (await response.json()) as ApiResponse<T>
    if (body.code !== 0) {
        const error = new Error(body.message || `${url} request failed`)
        Object.assign(error, { code: body.code })
        throw error
    }

    return body.data
}

export async function getCommunityCategoriesMockApi(): Promise<CommunityCategoriesDTO> {
    const data = await fetchMockResponse<CommunityCategoriesDTO>(`${MOCK_ROOT}/categories.json`)
    if (!data) {
        throw new Error('Community categories mock data is empty')
    }

    return data
}

function normalizeQuery(query: HomeTutorialQuery = {}): Required<Omit<HomeTutorialQuery, 'keyword'>> &
    Pick<HomeTutorialQuery, 'keyword'> {
    return {
        keyword: query.keyword?.trim(),
        sort: query.sort ?? 'RECOMMENDED',
        page: Math.max(1, query.page ?? 1),
        size: Math.max(1, query.size ?? 20),
    }
}

function matchesKeyword(item: CommunityTutorialDTO, keyword: string): boolean {
    const normalizedKeyword = keyword.toLowerCase()
    return [item.title, item.summary, item.author.nickname].some((value) =>
        value.toLowerCase().includes(normalizedKeyword),
    )
}

function hotScore(item: CommunityTutorialDTO): number {
    return (
        item.stats.viewCount +
        item.stats.likeCount * 10 +
        item.stats.commentCount * 5 +
        item.stats.saveCount * 8
    )
}

export async function getCommunityTutorialsMockApi(
    communityId: string,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    const data = await fetchMockResponse<PageResponse<HomeTutorialDTO>>(
        `${MOCK_ROOT}/tutorials.json`,
    )
    if (!data) {
        throw new Error('Community tutorials mock data is empty')
    }

    const normalized = normalizeQuery(query)
    let items = (data.items as CommunityTutorialDTO[]).filter((item) =>
        item.communityIds.includes(communityId),
    )

    if (normalized.keyword) {
        items = items.filter((item) => matchesKeyword(item, normalized.keyword ?? ''))
    }

    if (normalized.sort === 'LATEST') {
        items.sort((a, b) => new Date(b.publishedAt).getTime() - new Date(a.publishedAt).getTime())
    } else if (normalized.sort === 'HOT') {
        items.sort((a, b) => hotScore(b) - hotScore(a))
    }

    const start = (normalized.page - 1) * normalized.size
    const pagedItems = items.slice(start, start + normalized.size)

    return {
        items: pagedItems,
        page: normalized.page,
        size: normalized.size,
        total: items.length,
        hasNext: start + normalized.size < items.length,
    }
}
