import { profileApi } from '@/api/profileApi'
import type { ProfileCenterDTO } from '@/types/profile'

export function getProfileCenterApi(): Promise<ProfileCenterDTO> {
    return profileApi.getProfile()
}
