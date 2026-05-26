import type { ApiResponse, HomeTutorialDTO, PageResponse } from '@/types/home'
import type { CommunityCategoriesDTO } from '@/types/community'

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

export async function getCommunityTutorialsMockApi(): Promise<PageResponse<HomeTutorialDTO>> {
    const data = await fetchMockResponse<PageResponse<HomeTutorialDTO>>(
        `${MOCK_ROOT}/tutorials.json`,
    )
    if (!data) {
        throw new Error('Community tutorials mock data is empty')
    }

    return data
}
