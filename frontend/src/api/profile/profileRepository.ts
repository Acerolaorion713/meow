/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { profileApi } from '@/api/profileApi'
import type { ProfileCenterViewModel } from '@/types/profile'

export async function getProfileCenter(): Promise<ProfileCenterViewModel> {
    return profileApi.getProfile()
}
