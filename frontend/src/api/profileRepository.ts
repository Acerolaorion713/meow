import { getProfileCenterMockApi } from '@/api/profileMockApi'
import type { ProfileCenterViewModel } from '@/types/profile'

export async function getProfileCenter(): Promise<ProfileCenterViewModel> {
    return getProfileCenterMockApi()
}
