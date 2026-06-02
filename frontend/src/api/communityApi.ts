import { communityRepository } from '@/api/repository'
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
    return communityRepository.getOverview()
}

function getCommunityPage(params: {
    view?: CommunityListView
    page?: number
    size?: number
} = {}): Promise<PageResponse<CommunitySummaryDTO>> {
    return communityRepository.getCommunityPage(params)
}

function createCommunity(payload: CreateCommunityRequest): Promise<CreateCommunityResponseDTO> {
    return communityRepository.createCommunity(payload)
}

function getCommunityDetail(communityIdOrSlug: string | number): Promise<CommunityDetailDTO> {
    return communityRepository.getCommunityDetail(communityIdOrSlug)
}

function getCommunityTutorials(
    communityIdOrSlug: string | number,
    params: { page?: number; size?: number } = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return communityRepository.getCommunityTutorials(communityIdOrSlug, params)
}

function followCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return communityRepository.followCommunity(communityIdOrSlug)
}

function unfollowCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return communityRepository.unfollowCommunity(communityIdOrSlug)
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
