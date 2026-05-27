import { request, requestVoid } from '@/utils/api'
import type { PageResponse } from '@/types/api'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'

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
