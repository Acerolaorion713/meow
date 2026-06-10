import { request } from '@/utils/api'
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
import type { HomeTutorialSort } from '@/types/home'

function getOverview(): Promise<CommunityOverviewDTO> {
    return request<CommunityOverviewDTO>('/api/communities/overview', {
        optionalAuth: true,
    })
}

function getCommunityPage(params: {
    view?: CommunityListView
    page?: number
    size?: number
} = {}): Promise<PageResponse<CommunitySummaryDTO>> {
    return request<PageResponse<CommunitySummaryDTO>>('/api/communities', {
        params: {
            view: params.view ?? 'ALL',
            page: params.page ?? 1,
            size: params.size ?? 24,
        },
        optionalAuth: true,
    })
}

function createCommunity(payload: CreateCommunityRequest): Promise<CreateCommunityResponseDTO> {
    return request<CreateCommunityResponseDTO>('/api/communities', {
        method: 'POST',
        data: payload,
    })
}

function getCommunityDetail(communityIdOrSlug: string | number): Promise<CommunityDetailDTO> {
    return request<CommunityDetailDTO>(`/api/communities/${String(communityIdOrSlug)}`, {
        optionalAuth: true,
    })
}

function getCommunityTutorials(
    communityIdOrSlug: string | number,
    params: { page?: number; size?: number; sort?: HomeTutorialSort } = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return request<PageResponse<CommunityTutorialDTO>>(
        `/api/communities/${String(communityIdOrSlug)}/tutorials`,
        {
            params: {
                page: params.page ?? 1,
                size: params.size ?? 20,
                sort: params.sort ?? 'RECOMMENDED',
            },
            optionalAuth: true,
        },
    )
}

function followCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return request<CommunityFollowStateDTO>(`/api/communities/${String(communityIdOrSlug)}/follow`, {
        method: 'POST',
    })
}

function unfollowCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
    return request<CommunityFollowStateDTO>(`/api/communities/${String(communityIdOrSlug)}/follow`, {
        method: 'DELETE',
    })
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
