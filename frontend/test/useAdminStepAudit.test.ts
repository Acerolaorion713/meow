import { ref } from 'vue'
import { describe, expect, it } from 'vitest'

import { useAdminStepAudit } from '../src/composables/admin/useAdminStepAudit'
import type { AdminParsedStepDTO, StepAuditDraft } from '../src/types/adminReview'

function step(index: number): AdminParsedStepDTO {
    return {
        index,
        title: `步骤 ${index}`,
        timestamp: { startMs: null, endMs: null },
        brief: null,
        issues: [],
    }
}

function draft(stepIndex: number): StepAuditDraft {
    return {
        stepIndex,
        stepTitle: `步骤 ${stepIndex}`,
        status: 'UNREVIEWED',
    }
}

describe('useAdminStepAudit', () => {
    it('advances to the next step after approving the active step', () => {
        const steps = ref<AdminParsedStepDTO[]>([step(1), step(2), step(3)])
        const drafts = ref<StepAuditDraft[]>([draft(1), draft(2), draft(3)])
        const audit = useAdminStepAudit({ steps, drafts })

        audit.markStep(1, 'APPROVED')

        expect(drafts.value[0].status).toBe('APPROVED')
        expect(audit.activePage.value).toBe(2)
    })

    it('does not advance when marking an issue', () => {
        const steps = ref<AdminParsedStepDTO[]>([step(1), step(2)])
        const drafts = ref<StepAuditDraft[]>([draft(1), draft(2)])
        const audit = useAdminStepAudit({ steps, drafts })

        audit.markStep(1, 'ISSUE', 'CONTENT')

        expect(drafts.value[0].status).toBe('ISSUE')
        expect(audit.activePage.value).toBe(1)
    })

    it('keeps the active page within bounds after approving the final step', () => {
        const steps = ref<AdminParsedStepDTO[]>([step(1), step(2)])
        const drafts = ref<StepAuditDraft[]>([draft(1), draft(2)])
        const audit = useAdminStepAudit({ steps, drafts })

        audit.setStep(2)
        audit.markStep(2, 'APPROVED')

        expect(drafts.value[1].status).toBe('APPROVED')
        expect(audit.activePage.value).toBe(2)
    })
})
