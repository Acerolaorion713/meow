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
import {
    getCommunityCategoriesMockApi,
    getCommunityTutorialsMockApi,
} from '@/api/community/communityMockApi'
import type { HomeTutorialQuery, HomeTutorialViewModel, PageResponse } from '@/types/home'
import type { CommunityDetail, CommunityDirectoryViewModel } from '@/types/community'
import { isMockEnabled } from '@/utils/env'

const useMock = isMockEnabled()

export async function getCommunityDirectory(): Promise<CommunityDirectoryViewModel> {
    const directory = useMock ? await getCommunityCategoriesMockApi() : await getCommunityDirectoryApi()
    return adaptCommunityDirectory(directory)
}

export async function getCommunityDetail(communityId: string): Promise<CommunityDetail> {
    if (!useMock) {
        return getCommunityDetailApi(communityId)
    }

    const directory = await getCommunityDirectory()
    const community = directory.categories
        .flatMap((category) => category.communities)
        .find((item) => item.id === communityId)
    if (!community) {
        throw new Error('该社区暂不存在')
    }
    return adaptCommunityDetail(community, directory.defaults)
}

export async function getCommunityTutorials(
    communityId: string,
    query?: HomeTutorialQuery,
): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = useMock
        ? await getCommunityTutorialsMockApi(communityId, query)
        : await getCommunityTutorialsApi(communityId, query)
    return 'items' in page && page.items.length > 0 && page.items[0] && 'thumbnailUrl' in page.items[0]
        ? page as PageResponse<HomeTutorialViewModel>
        : adaptCommunityTutorialPage(page as never)
}
