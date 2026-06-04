import { adaptSearchResponse } from '@/api/search'
import { searchApi } from '@/api/search'
import type { PageResponse } from '@/types/api'
import type { SearchQuery, SearchResponseDTO, SearchViewModel } from '@/types/search'

export async function searchRepository(query: SearchQuery): Promise<{ response: SearchResponseDTO; view: SearchViewModel }> {
    const response = await searchApi(query)
    const view = adaptSearchResponse(response)
    return { response, view }
}

export function emptySearchPage(query: SearchQuery): PageResponse<never> {
    return { items: [], page: query.page, size: query.size, total: 0, hasNext: false }
}
