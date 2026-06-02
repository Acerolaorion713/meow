import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
import type { SearchQuery, SearchResponseDTO } from '@/types/search'

export function searchMockRepository(query: SearchQuery): Promise<SearchResponseDTO> {
    return mockDelay(mockStore.search(query))
}
