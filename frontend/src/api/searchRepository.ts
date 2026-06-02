import { adaptHomeTutorial } from '@/api/home/homeAdapter'
import { API_BASE_URL } from '@/api/env'
import { searchMockApi } from '@/api/searchMockApi'
import { searchRealApi } from '@/api/searchRealApi'
import type { PageResponse } from '@/types/api'
import type { HomeTutorialDTO } from '@/types/home'
import type { SearchQuery, SearchResponseDTO, SearchViewModel, TutorialSearchDTO } from '@/types/search'

function toHomeTutorialDTO(dto: TutorialSearchDTO): HomeTutorialDTO {
    return {
        id: dto.id,
        title: dto.title,
        summary: dto.summary,
        cover: dto.coverUrl ? { resourceId: dto.id, url: dto.coverUrl } : null,
        durationMs: dto.durationMs,
        publishedAt: dto.publishedAt,
        author: {
            id: dto.author.id,
            nickname: dto.author.nickname,
            avatar: dto.author.avatarUrl ? { resourceId: dto.author.id, url: dto.author.avatarUrl } : null,
        },
        stats: dto.stats,
        viewerState: dto.viewerState ?? null,
    }
}

export async function searchRepository(query: SearchQuery): Promise<{ response: SearchResponseDTO; view: SearchViewModel }> {
    const response = API_BASE_URL ? await searchRealApi(query) : await searchMockApi(query)
    const view: SearchViewModel = {
        tutorials: response.page.items.flatMap((item) => (item.tutorial ? [adaptHomeTutorial(toHomeTutorialDTO(item.tutorial))] : [])),
        users: response.page.items.flatMap((item) => (item.user ? [item.user] : [])),
        communities: response.page.items.flatMap((item) => (item.community ? [item.community] : [])),
        raw: response.page.items,
    }
    return { response, view }
}

export function emptySearchPage(query: SearchQuery): PageResponse<never> {
    return { items: [], page: query.page, size: query.size, total: 0, hasNext: false }
}
