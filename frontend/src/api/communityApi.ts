import { adaptBackendCommunityDetail, adaptBackendCommunityDirectory } from '@/api/adapters/communityAdapter'
import {
    followRealCommunity,
    getRealCommunityDetail,
    getRealCommunityPage,
    getRealCommunityTutorials,
    unfollowRealCommunity,
} from '@/api/real/communityRealApi'
import type { HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'

export function getCommunityPageApi(page = 1, size = 20): Promise<PageResponse<BackendCommunityDTO>> {
    return getRealCommunityPage(page, size)
}

export function getCommunityDirectoryApi(): Promise<CommunityCategoriesDTO> {
    return getCommunityPageApi().then(adaptBackendCommunityDirectory)
}

export function getCommunityDetailApi(communityId: string | number): Promise<CommunityDetail> {
    return getRealCommunityDetail(communityId).then(adaptBackendCommunityDetail)
}

export async function followCommunityApi(communityId: string | number): Promise<void> {
    return followRealCommunity(communityId)
}

export async function unfollowCommunityApi(communityId: string | number): Promise<void> {
    return unfollowRealCommunity(communityId)
}

export async function getCommunityTutorialsApi(
    communityId: string | number,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    return getRealCommunityTutorials(communityId, query)
}

export const communityApi = {
    getCommunities: getCommunityDirectoryApi,
    getCommunityPage: getCommunityPageApi,
    getCommunity: getCommunityDetailApi,
    followCommunity: followCommunityApi,
    unfollowCommunity: unfollowCommunityApi,
    getCommunityTutorials: getCommunityTutorialsApi,
}
