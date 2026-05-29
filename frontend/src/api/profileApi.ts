import { adaptProfileCenter } from '@/api/adapters/profileAdapter'
import { getRealProfile } from '@/api/real/profileRealApi'
import type { ProfileCenterViewModel } from '@/types/profile'

export const profileApi = {
    async getProfile(): Promise<ProfileCenterViewModel> {
        const dto = await getRealProfile()
        return adaptProfileCenter(dto)
    },
}
