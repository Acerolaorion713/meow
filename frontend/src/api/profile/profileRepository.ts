import { profileApi } from '@/api/profileApi'
import type { ProfileCenterViewModel } from '@/types/profile'

export async function getProfileCenter(): Promise<ProfileCenterViewModel> {
    return profileApi.getProfile()
}
