import { adaptSearchResponse } from '@/api/adapters/searchAdapter'
import { searchRepositoryApi } from '@/api/repository'
import type { PageResponse } from '@/types/api'
import type { SearchQuery, SearchResponseDTO, SearchViewModel } from '@/types/search'

export async function searchRepository(query: SearchQuery): Promise<{ response: SearchResponseDTO; view: SearchViewModel }> {
    const response = await searchRepositoryApi(query)
    const view = adaptSearchResponse(response)
    return { response, view }
}

export function emptySearchPage(query: SearchQuery): PageResponse<never> {
    return { items: [], page: query.page, size: query.size, total: 0, hasNext: false }
}
