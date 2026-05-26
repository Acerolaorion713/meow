import type {
    ApiResponse,
    ContinueLearningDTO,
    HomeCommunitiesDTO,
    HomeTutorialDTO,
    HomeTutorialQuery,
    PageResponse,
} from '@/types/home'

const MOCK_ROOT = '/mock/home'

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

function normalizeQuery(query: HomeTutorialQuery = {}): Required<Omit<HomeTutorialQuery, 'keyword'>> &
    Pick<HomeTutorialQuery, 'keyword'> {
    return {
        keyword: query.keyword?.trim(),
        sort: query.sort ?? 'RECOMMENDED',
        page: Math.max(1, query.page ?? 1),
        size: Math.max(1, query.size ?? 20),
    }
}

function matchesKeyword(item: HomeTutorialDTO, keyword: string): boolean {
    const normalizedKeyword = keyword.toLowerCase()
    return [item.title, item.summary, item.author.nickname].some((value) =>
        value.toLowerCase().includes(normalizedKeyword),
    )
}

function hotScore(item: HomeTutorialDTO): number {
    return (
        item.stats.viewCount +
        item.stats.likeCount * 10 +
        item.stats.commentCount * 5 +
        item.stats.saveCount * 8
    )
}

export async function getHomeTutorialsMockApi(
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    const data = await fetchMockResponse<PageResponse<HomeTutorialDTO>>(`${MOCK_ROOT}/tutorials.json`)
    if (!data) {
        throw new Error('Home tutorials mock data is empty')
    }

    const normalized = normalizeQuery(query)
    let items = [...data.items]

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

export async function getContinueLearningMockApi(): Promise<ContinueLearningDTO | null> {
    return fetchMockResponse<ContinueLearningDTO>(`${MOCK_ROOT}/continue-learning.json`)
}

export async function getHomeCommunitiesMockApi(): Promise<HomeCommunitiesDTO> {
    const data = await fetchMockResponse<HomeCommunitiesDTO>(`${MOCK_ROOT}/communities.json`)
    return data ?? {
        followedCommunities: [],
        trendingCommunities: [],
    }
}
