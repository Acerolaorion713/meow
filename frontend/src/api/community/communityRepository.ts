import { adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import {
    getCommunityCategoriesMockApi,
    getCommunityTutorialsMockApi,
} from '@/api/community/communityMockApi'
import type { HomeTutorialViewModel, PageResponse } from '@/types/home'
import type { CommunityDirectoryViewModel } from '@/types/community'

export async function getCommunityDirectory(): Promise<CommunityDirectoryViewModel> {
    return getCommunityCategoriesMockApi()
}

export async function getCommunityTutorials(): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = await getCommunityTutorialsMockApi()
    return adaptHomeTutorialPage(page)
}
