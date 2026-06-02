import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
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

export const communityMockRepository = {
    getOverview(): Promise<CommunityOverviewDTO> {
        return mockDelay(mockStore.getCommunityOverview())
    },
    getCommunityPage(params: { view?: CommunityListView; page?: number; size?: number } = {}): Promise<PageResponse<CommunitySummaryDTO>> {
        return mockDelay(mockStore.getCommunities(params))
    },
    createCommunity(payload: CreateCommunityRequest): Promise<CreateCommunityResponseDTO> {
        return mockDelay(mockStore.createCommunity(payload))
    },
    getCommunityDetail(communityIdOrSlug: string | number): Promise<CommunityDetailDTO> {
        return mockDelay(mockStore.getCommunityDetail(communityIdOrSlug))
    },
    getCommunityTutorials(_communityIdOrSlug: string | number, params: { page?: number; size?: number } = {}): Promise<PageResponse<CommunityTutorialDTO>> {
        return mockDelay(mockStore.getCommunityTutorials(params.page, params.size))
    },
    followCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
        return mockDelay(mockStore.followCommunity(communityIdOrSlug, true))
    },
    unfollowCommunity(communityIdOrSlug: string | number): Promise<CommunityFollowStateDTO> {
        return mockDelay(mockStore.followCommunity(communityIdOrSlug, false))
    },
}
