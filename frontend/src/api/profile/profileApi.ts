import { request } from '@/utils/api'
import type { ProfileCenterDTO } from '@/types/profile'

export function getProfileCenterApi(): Promise<ProfileCenterDTO> {
    return request<ProfileCenterDTO>('/api/profile')
}
