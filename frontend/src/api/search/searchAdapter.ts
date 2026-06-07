import { adaptHomeTutorial } from '@/api/home'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { HomeTutorialDTO } from '@/types/home'
import type { SearchResponseDTO, SearchViewModel, TutorialSearchDTO } from '@/types/search'

function toHomeTutorialDTO(dto: TutorialSearchDTO): HomeTutorialDTO {
    return {
        id: dto.id,
        title: dto.title,
        summary: dto.summary,
        cover: dto.cover ? { resourceId: dto.cover.resourceId, url: dto.cover.url } : null,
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
        tutorials: response.items.flatMap((item) => (item.tutorial ? [adaptHomeTutorial(toHomeTutorialDTO(item.tutorial))] : [])),
        users: response.items.flatMap((item) => (item.user ? [{ ...item.user, avatarUrl: item.user.avatarUrl ? resolveFileUrl(item.user.avatarUrl) : null }] : [])),
        communities: response.items.flatMap((item) => (
            item.community
                ? [{ ...item.community, avatarUrl: item.community.avatarUrl ? resolveFileUrl(item.community.avatarUrl) : null }]
                : []
        )),
        raw: response.items,
    }
}
