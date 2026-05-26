import { adaptProfileCenter } from '@/api/profile/profileAdapter'
import { getProfileCenterApi } from '@/api/profile/profileApi'
import { getProfileCenterMockApi } from '@/api/profile/profileMockApi'
import type { ProfileCenterViewModel } from '@/types/profile'
import { isMockEnabled } from '@/utils/env'

const useMock = isMockEnabled()

export async function getProfileCenter(): Promise<ProfileCenterViewModel> {
    const profile = useMock ? await getProfileCenterMockApi() : await getProfileCenterApi()
    return adaptProfileCenter(profile)
}
