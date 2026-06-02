import { computed, ref, type Ref } from 'vue'
import type { AdminParsedStepDTO, StepAuditDraft, StepIssueType } from '@/types/adminReview'

export function useAdminStepAudit(input: {
    drafts: Ref<StepAuditDraft[]>
    steps: Ref<AdminParsedStepDTO[]>
}) {
    const activePage = ref(1)
    const stepMenu = ref(false)

    const activeStep = computed(() => input.steps.value[activePage.value - 1] ?? null)
    const activeDraft = computed(() => input.drafts.value.find((draft) => draft.stepIndex === activeStep.value?.stepIndex) ?? null)
    const reviewedCount = computed(() => input.drafts.value.filter((draft) => draft.status !== 'UNREVIEWED').length)
    const issueDrafts = computed(() => input.drafts.value.filter((draft) => draft.status === 'ISSUE'))
    const issueCount = computed(() => issueDrafts.value.length)
    const unreviewedCount = computed(() => Math.max(0, input.drafts.value.length - reviewedCount.value))

    const visibleStepPages = computed(() => {
        const count = input.steps.value.length
        if (count <= 5) return Array.from({ length: count }, (_, index) => index + 1)

        const start = Math.min(Math.max(activePage.value - 2, 1), count - 4)
        return Array.from({ length: 5 }, (_, index) => start + index)
    })

    const headerStatus = computed(() => {
        if (issueCount.value > 0) {
            return {
                label: `${String(issueCount.value)} Step has issues`,
                icon: 'mdi-close-circle-outline',
                className: 'admin-review-status--issue',
            }
        }

        if (reviewedCount.value === input.drafts.value.length && input.drafts.value.length > 0) {
            return {
                label: 'Steps reviewed',
                icon: 'mdi-check-circle-outline',
                className: 'admin-review-status--approved',
            }
        }

        return {
            label: 'Pending review',
            icon: 'mdi-shield-alert-outline',
            className: 'admin-review-status--pending',
        }
    })

    function stepStatusLabel(status?: StepAuditDraft['status']): string {
        if (status === 'APPROVED') return 'Approved'
        if (status === 'ISSUE') return 'Has issue'
        return 'Unreviewed'
    }

    function stepStatusClass(status?: StepAuditDraft['status']): string {
        if (status === 'APPROVED') return 'admin-step-status--approved'
        if (status === 'ISSUE') return 'admin-step-status--issue'
        return 'admin-step-status--pending'
    }

    function draftForPage(page: number): StepAuditDraft | undefined {
        const stepIndex = input.steps.value[page - 1]?.stepIndex
        return input.drafts.value.find((draft) => draft.stepIndex === stepIndex)
    }

    function setStep(page: number): void {
        activePage.value = page
        stepMenu.value = false
    }

    function goStep(delta: number): void {
        const count = input.steps.value.length
        activePage.value = Math.min(Math.max(activePage.value + delta, 1), Math.max(1, count))
    }

    function buildRejectReason(): string {
        return issueDrafts.value.map((draft) => `Step ${String(draft.stepIndex)} ${draft.stepTitle}: ${draft.issueType ?? 'OTHER'} ${draft.note ?? ''}`.trim()).join('\n')
    }

    function markStep(stepIndex: number, status: StepAuditDraft['status'], issueType?: StepIssueType, note?: string): void {
        const draft = input.drafts.value.find((item) => item.stepIndex === stepIndex)
        if (draft) Object.assign(draft, { status, issueType, note })
    }

    return {
        activePage,
        stepMenu,
        activeStep,
        activeDraft,
        reviewedCount,
        issueDrafts,
        issueCount,
        unreviewedCount,
        visibleStepPages,
        headerStatus,
        stepStatusLabel,
        stepStatusClass,
        draftForPage,
        setStep,
        goStep,
        buildRejectReason,
        markStep,
    }
}
