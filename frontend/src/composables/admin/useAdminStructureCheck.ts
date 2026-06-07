import { computed, type Ref } from 'vue'
import type { AdminReviewDetailDTO } from '@/types/adminReview'

export function useAdminStructureCheck(detail: Ref<AdminReviewDetailDTO | null>) {
    const totalSteps = computed(() => detail.value?.structureCheck.parsedSteps.length ?? 0)
    const hasBlockingStructureError = computed(() => detail.value?.structureCheck.issues.some((issue) => issue.level === 'ERROR') ?? false)
    const hasSubtitle = computed(() => (detail.value?.video.tracks.length ?? 0) > 0)
    const missingTimestampSteps = computed(() =>
        detail.value?.structureCheck.parsedSteps.filter((step) => step.timestamp.startMs === null || step.timestamp.endMs === null) ?? [],
    )
    const displayedStructureIssues = computed(
        () =>
            detail.value?.structureCheck.issues.filter((issue) => {
                const code = issue.code.toUpperCase()
                return !issue.message.includes('封面') && !code.includes('COVER') && !code.includes('TIMESTAMP')
            }) ?? [],
    )
    const hasStructureWarning = computed(() => missingTimestampSteps.value.length > 0 || displayedStructureIssues.value.some((issue) => issue.level === 'WARNING'))

    return {
        totalSteps,
        hasBlockingStructureError,
        hasSubtitle,
        missingTimestampSteps,
        displayedStructureIssues,
        hasStructureWarning,
    }
}
