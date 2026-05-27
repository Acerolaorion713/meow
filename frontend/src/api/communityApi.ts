import { adaptBackendCommunityDetail, adaptBackendCommunityDirectory } from '@/api/adapters/communityAdapter'
import { shouldUseRealApi } from '@/api/env'
import {
    followMockCommunity,
    getMockCommunityDetail,
    getMockCommunityDirectory,
    unfollowMockCommunity,
} from '@/api/mock/mockCommunityApi'
import {
    followRealCommunity,
    getRealCommunityDetail,
    getRealCommunityPage,
    unfollowRealCommunity,
} from '@/api/real/communityRealApi'
import type { HomeTutorialQuery, HomeTutorialViewModel } from '@/types/home'
import type { PageResponse } from '@/types/api'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'

export function getCommunityDirectoryApi(): Promise<CommunityCategoriesDTO> {
    if (!shouldUseRealApi('communities')) return getMockCommunityDirectory()
    return getRealCommunityPage().then(adaptBackendCommunityDirectory)
}

export function getCommunityDetailApi(communityId: string | number): Promise<CommunityDetail> {
    if (!shouldUseRealApi('communities')) return getMockCommunityDetail(communityId)
    return getRealCommunityDetail(communityId).then(adaptBackendCommunityDetail)
}

export async function followCommunityApi(communityId: string | number): Promise<void> {
    return shouldUseRealApi('communityFollow') ? followRealCommunity(communityId) : followMockCommunity()
}

export async function unfollowCommunityApi(communityId: string | number): Promise<void> {
    return shouldUseRealApi('communityFollow') ? unfollowRealCommunity(communityId) : unfollowMockCommunity()
}

export async function getCommunityTutorialsApi(
    _communityId: string | number,
    _query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialViewModel>> {
    // Hybrid keeps this mocked/stubbed because the backend endpoint is not ready.
    return { items: [], page: 1, size: 20, total: 0, hasNext: false }
}
