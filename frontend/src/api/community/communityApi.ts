import { request } from '@/utils/api'
import type { HomeTutorialQuery, PageResponse } from '@/types/home'
import type { CommunityCategoriesDTO, CommunityDetail, CommunityTutorialDTO } from '@/types/community'

export function getCommunityDirectoryApi(): Promise<CommunityCategoriesDTO> {
    return request<CommunityCategoriesDTO>('/api/communities')
}

export function getCommunityDetailApi(communityId: string): Promise<CommunityDetail> {
    return request<CommunityDetail>(`/api/communities/${communityId}`)
}

export function getCommunityTutorialsApi(
    communityId: string,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<CommunityTutorialDTO>> {
    return request<PageResponse<CommunityTutorialDTO>>(`/api/communities/${communityId}/tutorials`, {
        params: query,
    })
}
