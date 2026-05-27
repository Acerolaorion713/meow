import type { ProfileBackendDTO } from '@/types/profile'

export async function getMockProfile(): Promise<ProfileBackendDTO> {
    const response = await fetch('/mock/data/profile/current-profile.json')
    if (!response.ok) throw new Error(`Mock profile load failed (${String(response.status)})`)
    return response.json() as Promise<ProfileBackendDTO>
}
