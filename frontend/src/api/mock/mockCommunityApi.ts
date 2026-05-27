import { adaptMockCommunityDirectory, type BackendCommunityDTO } from '@/api/adapters/communityAdapter'
import type { PageResponse } from '@/types/api'
import type { CommunityCategoriesDTO, CommunityDetail } from '@/types/community'
import type { HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'

const COMMUNITIES_URL = '/mock/data/communities/communities.page.json'

export async function loadMockCommunityPage(): Promise<PageResponse<BackendCommunityDTO>> {
    const response = await fetch(COMMUNITIES_URL)
    if (!response.ok) throw new Error(`${COMMUNITIES_URL} load failed (${String(response.status)})`)
    return response.json() as Promise<PageResponse<BackendCommunityDTO>>
}

export async function getMockCommunityDirectory(): Promise<CommunityCategoriesDTO> {
    return adaptMockCommunityDirectory(await loadMockCommunityPage())
}

export async function getMockCommunityDetail(communityId: string | number): Promise<CommunityDetail> {
    const directory = await getMockCommunityDirectory()
    const community = directory.categories
        .flatMap((category) => category.communities)
        .find((item) => item.id === String(communityId))
    if (!community) throw new Error('Community not found')
    return {
        ...community,
        online: directory.defaults.online,
        createdAt: directory.defaults.createdAt,
        rules: directory.defaults.rules,
    }
}

export function followMockCommunity(): Promise<void> {
    return Promise.resolve()
}

export function unfollowMockCommunity(): Promise<void> {
    return Promise.resolve()
}

export async function getMockCommunityTutorials(
    communityId: string | number,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    const response = await fetch(
        `/mock/data/communities/community-tutorials-${encodeURIComponent(String(communityId))}.page.json`,
    )
    if (!response.ok) {
        return {
            items: [],
            page: query.page ?? 1,
            size: query.size ?? 20,
            total: 0,
            hasNext: false,
        }
    }

    const page = (await response.json()) as PageResponse<HomeTutorialDTO>
    const keyword = query.keyword?.trim().toLowerCase()
    const items = keyword
        ? page.items.filter((item) => `${item.title} ${item.summary}`.toLowerCase().includes(keyword))
        : page.items
    return {
        ...page,
        page: query.page ?? page.page,
        size: query.size ?? page.size,
        items,
        total: items.length,
        hasNext: false,
    }
}
