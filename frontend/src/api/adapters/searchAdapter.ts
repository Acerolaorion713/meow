import { adaptHomeTutorial } from '@/api/home/homeAdapter'
import type { HomeTutorialDTO } from '@/types/home'
import type { SearchResponseDTO, SearchViewModel, TutorialSearchDTO } from '@/types/search'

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

export function adaptSearchResponse(response: SearchResponseDTO): SearchViewModel {
    return {
        tutorials: response.page.items.flatMap((item) => (item.tutorial ? [adaptHomeTutorial(toHomeTutorialDTO(item.tutorial))] : [])),
        users: response.page.items.flatMap((item) => (item.user ? [item.user] : [])),
        communities: response.page.items.flatMap((item) => (item.community ? [item.community] : [])),
        raw: response.page.items,
    }
}
