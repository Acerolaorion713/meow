import { request } from '@/utils/api'
import type { SearchQuery, SearchResponseDTO } from '@/types/search'

export function searchRealApi(query: SearchQuery): Promise<SearchResponseDTO> {
    return request<SearchResponseDTO>('/api/search', {
        params: query,
        optionalAuth: true,
    })
}
