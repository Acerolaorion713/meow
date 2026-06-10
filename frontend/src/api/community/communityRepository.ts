import {
    adaptCommunityOverview,
    adaptCommunityPage,
    adaptCommunitySidebar,
    adaptCommunityTutorialPage,
} from '@/api/community'
import {
    createCommunityApi,
    followCommunityApi,
    getCommunityDetailApi,
    getCommunityOverviewApi,
    getCommunityPageApi,
    getCommunityTutorialsApi,
    unfollowCommunityApi,
} from '@/api/community'
import type { PageResponse } from '@/types/api'
import type {
    CommunityCardViewModel,
    CommunityFollowStateDTO,
    CommunityListView,
    CommunityOverviewViewModel,
    CommunitySidebarViewModel,
    CreateCommunityRequest,
} from '@/types/community'
import type { HomeTutorialSort, HomeTutorialViewModel } from '@/types/home'

/**
 * Community module boundary:
 * - Community is a tutorial aggregation space.
 * - It is not a category system and not a post/forum system.
 * - Supported views: ALL / HOT / LATEST / FOLLOWED.
 * - Unsupported: categories, tags, rules, online members, posts.
 * - Community module uses the real API boundary.
 */
export async function getCommunityOverview(): Promise<CommunityOverviewViewModel> {
    const overview = await getCommunityOverviewApi()
    return adaptCommunityOverview(overview)
}

export async function getCommunityList(params: {
    view: CommunityListView
    page: number
    size: number
}): Promise<PageResponse<CommunityCardViewModel>> {
    const page = await getCommunityPageApi(params)
    return adaptCommunityPage(page)
}

export async function createCommunity(payload: CreateCommunityRequest): Promise<CommunitySidebarViewModel> {
    const community = await createCommunityApi(payload)
    return adaptCommunitySidebar(community)
}

export async function getCommunityDetail(communityIdOrSlug: string): Promise<CommunitySidebarViewModel> {
    const community = await getCommunityDetailApi(communityIdOrSlug)
    return adaptCommunitySidebar(community)
}

export async function getCommunityTutorials(
    communityIdOrSlug: string,
    params: {
        page: number
        size: number
        sort?: HomeTutorialSort
    },
): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = await getCommunityTutorialsApi(communityIdOrSlug, params)
    return adaptCommunityTutorialPage(page)
}

export function followCommunity(communityIdOrSlug: string): Promise<CommunityFollowStateDTO> {
    return followCommunityApi(communityIdOrSlug)
}

export function unfollowCommunity(communityIdOrSlug: string): Promise<CommunityFollowStateDTO> {
    return unfollowCommunityApi(communityIdOrSlug)
}
