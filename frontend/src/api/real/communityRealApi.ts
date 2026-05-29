import { request, requestVoid } from '@/utils/api'
import type { PageResponse } from '@/types/api'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'
import type { HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'

export function getRealCommunityPage(page = 1, size = 20): Promise<PageResponse<BackendCommunityDTO>> {
    return request<PageResponse<BackendCommunityDTO>>('/api/communities', {
        params: { page, size },
        skipAuth: true,
    })
}

export function getRealCommunityDetail(communityId: string | number): Promise<BackendCommunityDTO> {
    return request<BackendCommunityDTO>(`/api/communities/${String(communityId)}`, {
        skipAuth: true,
    })
}

export function followRealCommunity(communityId: string | number): Promise<void> {
    return requestVoid(`/api/communities/${String(communityId)}/follow`, { method: 'POST' })
}

export function unfollowRealCommunity(communityId: string | number): Promise<void> {
    return requestVoid(`/api/communities/${String(communityId)}/follow`, { method: 'DELETE' })
}

export function getRealCommunityTutorials(
    communityId: string | number,
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    return request<PageResponse<HomeTutorialDTO>>(`/api/communities/${String(communityId)}/tutorials`, {
        params: query,
        skipAuth: true,
    })
}
