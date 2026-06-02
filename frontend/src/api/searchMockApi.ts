/**
 * @deprecated Use searchMockRepository from '@/api/mock/searchMockRepository' directly.
 * This file is kept as a compatibility forwarding layer.
 */
import { searchMockRepository } from '@/api/mock/searchMockRepository'
import type { SearchQuery, SearchResponseDTO } from '@/types/search'

export function searchMockApi(query: SearchQuery): Promise<SearchResponseDTO> {
    return searchMockRepository(query)
}
