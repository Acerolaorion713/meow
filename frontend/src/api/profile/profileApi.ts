/**
 * @deprecated
 * Compatibility layer for legacy profile API imports.
 * New code should use src/api/*Api.ts facades.
 */
import { profileApi } from '@/api/profileApi'
import type { ProfileCenterDTO } from '@/types/profile'

export function getProfileCenterApi(): Promise<ProfileCenterDTO> {
    return profileApi.getProfile()
}
