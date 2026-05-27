/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { adaptHomeTutorial, adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import type { HomeTutorialDTO, HomeTutorialViewModel, PageResponse } from '@/types/home'
import type {
    CommunityCategoriesDTO,
    CommunityDetail,
    CommunityDirectoryViewModel,
    CommunitySummary,
} from '@/types/community'

const defaultCommunity: CommunityDetail = {
    id: 'ai',
    name: 'AI Study Hub',
    description: 'Discuss artificial intelligence, RAG, model applications, and practical engineering patterns.',
    members: '345K',
    icon: 'A',
    tone: 'blue',
    online: '1.2K',
    createdAt: 'Created Sep 2012',
    rules: [
        'Be respectful to other members.',
        'Avoid self-promotion without context.',
        'Keep discussions focused on the community topic.',
        'Search existing posts before asking duplicate questions.',
    ],
}

export function adaptCommunityDirectory(dto: CommunityCategoriesDTO): CommunityDirectoryViewModel {
    return dto
}

export function adaptCommunityDetail(
    community: CommunitySummary | undefined,
    defaults: CommunityCategoriesDTO['defaults'],
): CommunityDetail {
    return {
        ...(community ?? defaultCommunity),
        online: defaults.online,
        createdAt: defaults.createdAt,
        rules: defaults.rules,
    }
}

export function adaptCommunityTutorial(dto: HomeTutorialDTO): HomeTutorialViewModel {
    return adaptHomeTutorial(dto)
}

export function adaptCommunityTutorialPage(
    page: PageResponse<HomeTutorialDTO>,
): PageResponse<HomeTutorialViewModel> {
    return adaptHomeTutorialPage(page)
}

export { defaultCommunity }
