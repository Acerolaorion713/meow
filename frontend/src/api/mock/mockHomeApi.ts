import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { ApiResponse, PageResponse } from '@/types/api'

async function fetchMock<T>(url: string): Promise<T> {
    const response = await fetch(url)
    if (!response.ok) throw new Error(`${url} load failed (${String(response.status)})`)
    const payload = (await response.json()) as T | ApiResponse<T>
    if (payload && typeof payload === 'object' && 'data' in payload) {
        return (payload as ApiResponse<T>).data as T
    }
    return payload as T
}

export async function getMockTutorials(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
    const page = await fetchMock<PageResponse<HomeTutorialDTO>>('/mock/tutorials.json')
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
    const items = await fetchMock<ContinueLearningDTO[]>('/mock/continue-learning.json')
    const raw = localStorage.getItem('meow-mock-progress')
    const progressMap = raw ? (JSON.parse(raw) as Record<string, Partial<ContinueLearningDTO>>) : {}
    const item = items[0] ?? null
    if (!item) return null
    return {
        ...item,
        ...progressMap[String(item.tutorialId)],
    }
}
