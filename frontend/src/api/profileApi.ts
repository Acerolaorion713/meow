import { adaptProfileCenter } from '@/api/adapters/profileAdapter'
import { shouldUseRealApi } from '@/api/env'
import { getMockProfile } from '@/api/mock/mockProfileApi'
import { getRealProfile } from '@/api/real/profileRealApi'
import type { ProfileCenterViewModel } from '@/types/profile'

export const profileApi = {
    async getProfile(): Promise<ProfileCenterViewModel> {
        const dto = shouldUseRealApi('profile') ? await getRealProfile() : await getMockProfile()
        return adaptProfileCenter(dto)
    },
}
