import type { ApiResponse } from '@/types/home'
import type { ProfileCenterDTO } from '@/types/profile'

const MOCK_PROFILE_URL = '/mock/profile/profile.json'

export async function getProfileCenterMockApi(): Promise<ProfileCenterDTO> {
    const response = await fetch(MOCK_PROFILE_URL)
    if (!response.ok) {
        throw new Error(`${MOCK_PROFILE_URL} load failed (${String(response.status)})`)
    }

    const body = (await response.json()) as ApiResponse<ProfileCenterDTO>
    if (body.code !== 0 || !body.data) {
        throw new Error(body.message || 'Profile mock data is empty')
    }

    return body.data
}
