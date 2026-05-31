import {
    createRealCommunity,
    followRealCommunity,
    getRealCommunityDetail,
    getRealCommunityOverview,
    getRealCommunityPage,
    getRealCommunityTutorials,
    unfollowRealCommunity,
} from '@/api/real/communityRealApi'
import type { PageResponse } from '@/types/api'
import type {
    CommunityDetailDTO,
    CommunityFollowStateDTO,
    CommunityListView,
    CommunityOverviewDTO,
    CommunitySummaryDTO,
    CommunityTutorialDTO,
    CreateCommunityRequest,
    CreateCommunityResponseDTO,
} from '@/types/community'

function getOverview(): Promise<CommunityOverviewDTO> {
    return getRealCommunityOverview()
}

function getCommunityPage(params: {
    view?: CommunityListView
    page?: number
    size?: number
} = {}): Promise<PageResponse<CommunitySummaryDTO>> {
    return getRealCommunityPage(params)
}

function createCommunity(payload: CreateCommunityRequest): Promise<CreateCommunityResponseDTO> {
    return createRealCommunity(payload)
}

function getCommunityDetail(communityIdOrSlug: string | number): Promise<CommunityDetailDTO> {
    return getRealCommunityDetail(communityIdOrSlug)
}

function getCommunityTutorials(
    communityIdOrSlug: string | number,
    params: { page?: number; size?: number } = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return getRealCommunityTutorials(communityIdOrSlug, params)
}

function followCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return followRealCommunity(communityIdOrSlug)
}

function unfollowCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return unfollowRealCommunity(communityIdOrSlug)
}

export const communityApi = {
    getOverview,
    getCommunityPage,
    createCommunity,
    getCommunityDetail,
    getCommunityTutorials,
    followCommunity,
    unfollowCommunity,
}

export const getCommunityOverviewApi = getOverview
export const getCommunityPageApi = getCommunityPage
export const createCommunityApi = createCommunity
export const getCommunityDetailApi = getCommunityDetail
export const getCommunityTutorialsApi = getCommunityTutorials
export const followCommunityApi = followCommunity
export const unfollowCommunityApi = unfollowCommunity
