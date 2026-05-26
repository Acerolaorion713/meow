import { useProfileCenter } from '@/composables/useProfileCenter'

export type { ProfileTab } from '@/composables/useProfileCenter'

export function useProfilePage() {
    return useProfileCenter()
}
