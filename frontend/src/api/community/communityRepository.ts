/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import {
    adaptCommunityDetail,
    adaptCommunityDirectory,
    adaptCommunityTutorialPage,
} from '@/api/community/communityAdapter'
import {
    getCommunityDetailApi,
    getCommunityDirectoryApi,
    getCommunityTutorialsApi,
} from '@/api/communityApi'
import type { HomeTutorialQuery, HomeTutorialViewModel, PageResponse } from '@/types/home'
import type { CommunityDetail, CommunityDirectoryViewModel } from '@/types/community'

export async function getCommunityDirectory(): Promise<CommunityDirectoryViewModel> {
    const directory = await getCommunityDirectoryApi()
    return adaptCommunityDirectory(directory)
}

export async function getCommunityDetail(communityId: string): Promise<CommunityDetail> {
    try {
        return await getCommunityDetailApi(communityId)
    } catch {
        const directory = await getCommunityDirectory()
        const community = directory.categories
            .flatMap((category) => category.communities)
            .find((item) => item.id === communityId)
        if (!community) throw new Error('Community not found')
        return adaptCommunityDetail(community, directory.defaults)
    }
}

export async function getCommunityTutorials(
    communityId: string,
    query?: HomeTutorialQuery,
): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = await getCommunityTutorialsApi(communityId, query)
    return adaptCommunityTutorialPage(page)
}
