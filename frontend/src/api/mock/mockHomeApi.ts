import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { ApiResponse, PageResponse } from '@/types/api'

async function fetchMock<T>(url: string): Promise<T> {
    const response = await fetch(url)
    if (!response.ok) throw new Error(`${url} load failed (${String(response.status)})`)
    const payload = await response.json() as T | ApiResponse<T>
    if (isApiResponse(payload)) {
        return payload.data as T
    }
    return payload
}

function isApiResponse<T>(payload: T | ApiResponse<T>): payload is ApiResponse<T> {
    return payload !== null && typeof payload === 'object' && 'data' in payload
}

export async function getMockTutorials(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
    const page = await fetchMock<PageResponse<HomeTutorialDTO>>('/mock/data/tutorials/tutorials.page.json')
    const keyword = query.keyword?.trim().toLowerCase()
    const items = keyword
        ? page.items.filter((item) => `${item.title} ${item.summary}`.toLowerCase().includes(keyword))
        : page.items
    return {
        ...page,
        items,
        total: items.length,
        hasNext: false,
    }
}

export async function getMockContinueLearning(): Promise<ContinueLearningDTO | null> {
    const items = await fetchMock<ContinueLearningDTO[]>('/mock/data/tutorials/continue-learning.json')
    const raw = localStorage.getItem('meow-mock-progress')
    const progressMap = raw ? (JSON.parse(raw) as Record<string, Partial<ContinueLearningDTO>>) : {}
    const item = items[0] ?? null
    if (!item) return null
    return {
        ...item,
        ...progressMap[String(item.tutorialId)],
    }
}
