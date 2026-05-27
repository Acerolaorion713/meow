/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import {
    getCommunityDetailApi as getCommunityDetailFacade,
    getCommunityDirectoryApi as getCommunityDirectoryFacade,
    getCommunityTutorialsApi as getCommunityTutorialsFacade,
} from '@/api/communityApi'
import type { HomeTutorialDTO, HomeTutorialQuery, PageResponse } from '@/types/home'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'

export function getCommunityDirectoryApi(): Promise<CommunityCategoriesDTO> {
    return getCommunityDirectoryFacade()
}

export function getCommunityDetailApi(communityId: string): Promise<CommunityDetail> {
    return getCommunityDetailFacade(communityId)
}

export function getCommunityTutorialsApi(
    communityId: string,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    return getCommunityTutorialsFacade(communityId, query)
}
