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

export function getRealCommunityOverview(): Promise<CommunityOverviewDTO> {
    return request<CommunityOverviewDTO>('/api/communities/overview', {
        optionalAuth: true,
    })
}

export function getRealCommunityPage(
    params: {
        view?: CommunityListView
        page?: number
        size?: number
    } = {},
): Promise<PageResponse<CommunitySummaryDTO>> {
    return request<PageResponse<CommunitySummaryDTO>>('/api/communities', {
        params: {
            view: params.view ?? 'ALL',
            page: params.page ?? 1,
            size: params.size ?? 24,
        },
        optionalAuth: true,
    })
}

export function createRealCommunity(payload: CreateCommunityRequest): Promise<CreateCommunityResponseDTO> {
    return request<CreateCommunityResponseDTO>('/api/communities', {
        method: 'POST',
        data: payload,
    })
}

export function getRealCommunityDetail(communityIdOrSlug: string | number): Promise<CommunityDetailDTO> {
    return request<CommunityDetailDTO>(`/api/communities/${String(communityIdOrSlug)}`, {
        optionalAuth: true,
    })
}

export function getRealCommunityTutorials(
    communityIdOrSlug: string | number,
    params: { page?: number; size?: number } = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return request<PageResponse<CommunityTutorialDTO>>(
        `/api/communities/${String(communityIdOrSlug)}/tutorials`,
        {
            params: {
                page: params.page ?? 1,
                size: params.size ?? 20,
            },
            optionalAuth: true,
        },
    )
}

export function followRealCommunity(
    communityIdOrSlug: string | number,
): Promise<CommunityFollowStateDTO> {
    return request<CommunityFollowStateDTO>(`/api/communities/${String(communityIdOrSlug)}/follow`, {
        method: 'POST',
    })
}

export function unfollowRealCommunity(
    communityIdOrSlug: string | number,
): Promise<CommunityFollowStateDTO> {
    return request<CommunityFollowStateDTO>(`/api/communities/${String(communityIdOrSlug)}/follow`, {
        method: 'DELETE',
    })
}
