import { adaptMockCommunityDirectory, type BackendCommunityDTO } from '@/api/adapters/communityAdapter'
import type { PageResponse } from '@/types/api'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'

const COMMUNITIES_URL = '/mock/communities.json'

async function loadCommunityPage(): Promise<PageResponse<BackendCommunityDTO>> {
    const response = await fetch(COMMUNITIES_URL)
    if (!response.ok) throw new Error(`${COMMUNITIES_URL} load failed (${String(response.status)})`)
    return response.json() as Promise<PageResponse<BackendCommunityDTO>>
}

export async function getMockCommunityDirectory(): Promise<CommunityCategoriesDTO> {
    return adaptMockCommunityDirectory(await loadCommunityPage())
}

export async function getMockCommunityDetail(communityId: string | number): Promise<CommunityDetail> {
    const directory = await getMockCommunityDirectory()
    const community = directory.categories.flatMap((category) => category.communities).find((item) => item.id === String(communityId))
    if (!community) throw new Error('社区不存在')
    return {
        ...community,
        online: directory.defaults.online,
        createdAt: directory.defaults.createdAt,
        rules: directory.defaults.rules,
    }
}

export async function followMockCommunity(): Promise<void> {}
export async function unfollowMockCommunity(): Promise<void> {}
