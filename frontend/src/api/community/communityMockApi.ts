/**
 * @deprecated
 * Compatibility layer for legacy community API imports.
 * New code should use src/api/*Api.ts facades.
 */
import { getMockCommunityDirectory, getMockCommunityTutorials } from '@/api/mock/mockCommunityApi'
import type { HomeTutorialQuery, HomeTutorialDTO, PageResponse } from '@/types/home'
import type { CommunityCategoriesDTO, CommunityTutorialDTO } from '@/types/community'

export function getCommunityCategoriesMockApi(): Promise<CommunityCategoriesDTO> {
    return getMockCommunityDirectory()
}

export function getCommunityTutorialsMockApi(
    communityId: string,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return getMockCommunityTutorials(communityId, query) as Promise<PageResponse<HomeTutorialDTO & CommunityTutorialDTO>>
}
