import { adaptBackendCommunityDetail, adaptBackendCommunityDirectory } from '@/api/adapters/communityAdapter'
import { shouldUseRealApi } from '@/api/env'
import {
    followMockCommunity,
    getMockCommunityDetail,
    getMockCommunityDirectory,
    getMockCommunityTutorials,
    loadMockCommunityPage,
    unfollowMockCommunity,
} from '@/api/mock/mockCommunityApi'
import {
    followRealCommunity,
    getRealCommunityDetail,
    getRealCommunityPage,
    unfollowRealCommunity,
} from '@/api/real/communityRealApi'
import type { HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'
import { request } from '@/utils/api'

export function getCommunityPageApi(page = 1, size = 20): Promise<PageResponse<BackendCommunityDTO>> {
    if (!shouldUseRealApi('communities')) return loadMockCommunityPage()
    return getRealCommunityPage(page, size)
}

export function getCommunityDirectoryApi(): Promise<CommunityCategoriesDTO> {
    if (!shouldUseRealApi('communities')) return getMockCommunityDirectory()
    return getCommunityPageApi().then(adaptBackendCommunityDirectory)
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
    communityId: string | number,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    if (!shouldUseRealApi('communityTutorials')) return getMockCommunityTutorials(communityId, query)
    return request<PageResponse<HomeTutorialDTO>>(`/api/communities/${String(communityId)}/tutorials`, {
        params: query,
    })
}

export const communityApi = {
    getCommunities: getCommunityDirectoryApi,
    getCommunityPage: getCommunityPageApi,
    getCommunity: getCommunityDetailApi,
    followCommunity: followCommunityApi,
    unfollowCommunity: unfollowCommunityApi,
    getCommunityTutorials: getCommunityTutorialsApi,
}
