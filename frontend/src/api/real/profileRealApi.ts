import { request } from '@/utils/api'
import type { ProfileBackendDTO, ProfileCenterDTO } from '@/types/profile'

export function getRealProfile(): Promise<ProfileBackendDTO | ProfileCenterDTO> {
    return request<ProfileBackendDTO | ProfileCenterDTO>('/api/profile')
}
