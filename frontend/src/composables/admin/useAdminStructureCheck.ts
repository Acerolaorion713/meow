import { computed, type Ref } from 'vue'
import type { AdminReviewDetailDTO } from '@/types/adminReview'

export function useAdminStructureCheck(detail: Ref<AdminReviewDetailDTO | null>) {
    const totalSteps = computed(() => detail.value?.structureCheck.parsedSteps.length ?? 0)
    const hasBlockingStructureError = computed(() => (detail.value?.structureCheck.errorCount ?? 0) > 0)
    const hasSubtitle = computed(() => (detail.value?.video.tracks.length ?? 0) > 0)
    const missingTimestampSteps = computed(() =>
        detail.value?.structureCheck.parsedSteps.filter((step) => step.timeStartMs === null || step.timeEndMs === null) ?? [],
    )
    const displayedStructureIssues = computed(
        () => detail.value?.structureCheck.issues.filter((issue) => !issue.message.includes('封面') && !issue.code.toUpperCase().includes('COVER')) ?? [],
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
