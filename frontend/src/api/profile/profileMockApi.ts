import type { ApiResponse } from '@/types/home'
import type { ProfileCenterDTO } from '@/types/profile'

const MOCK_PROFILE_URL = '/mock/profile/profile.json'

export async function getProfileCenterMockApi(): Promise<ProfileCenterDTO> {
    const response = await fetch(MOCK_PROFILE_URL)
    if (!response.ok) {
        throw new Error(`${MOCK_PROFILE_URL} \u52a0\u8f7d\u5931\u8d25\uff08${String(response.status)}\uff09`)
    }

    const body = (await response.json()) as ApiResponse<ProfileCenterDTO>
    if (body.code !== 0 || !body.data) {
        throw new Error(body.message || '\u4e2a\u4eba\u4e2d\u5fc3 mock \u6570\u636e\u4e3a\u7a7a')
    }

    return body.data
}
