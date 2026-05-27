/**
 * @deprecated
 * Compatibility layer for legacy profile API imports.
 * New code should use src/api/*Api.ts facades.
 */
import { adaptProfileCenter } from '@/api/adapters/profileAdapter'
import { getMockProfile } from '@/api/mock/mockProfileApi'
import type { ProfileCenterDTO } from '@/types/profile'

export async function getProfileCenterMockApi(): Promise<ProfileCenterDTO> {
    return adaptProfileCenter(await getMockProfile())
}
