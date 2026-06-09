import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adminReviewRepository } from '@/api/admin'
import type { AdminReviewDetailDTO, StepAuditDraft, StepIssueType } from '@/types/adminReview'
import { resolveFileUrl } from '@/utils/fileUrl'
import { formatDisplayStep } from '@/utils/steps'

export function useAdminReviewDetail() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const detail = ref<AdminReviewDetailDTO | null>(null)
    const sourceMarkdown = ref('')
    const drafts = ref<StepAuditDraft[]>([])
    const loading = ref(false)
    const error = ref<string | null>(null)

    async function load(): Promise<void> {
        if (!tutorialId.value) {
            detail.value = null
            sourceMarkdown.value = ''
            drafts.value = []
            error.value = '审核详情加载失败'
            return
        }
        loading.value = true
        error.value = null
        try {
            detail.value = await adminReviewRepository.getDetail(tutorialId.value)
            sourceMarkdown.value = await fetch(resolveFileUrl(detail.value.source.url)).then((response) => {
                if (!response.ok) throw new Error('Failed to load review source')
                return response.text()
            })
            drafts.value = detail.value.structureCheck.parsedSteps.map((step) => ({ stepIndex: step.index, stepTitle: step.title, status: 'UNREVIEWED' }))
        } catch {
            error.value = '审核详情加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    function markStep(stepIndex: number, status: StepAuditDraft['status'], issueType?: StepIssueType, note?: string): void {
        const draft = drafts.value.find((item) => item.stepIndex === stepIndex)
        if (draft) Object.assign(draft, { status, issueType, note })
    }

    function buildRejectReason(): string {
        const issueLines = drafts.value
            .filter((item) => item.status === 'ISSUE')
            .map((item) => `步骤 ${formatDisplayStep(item.stepIndex)} ${item.stepTitle}: ${item.issueType ?? 'OTHER'} ${item.note ?? ''}`.trim())
        const structureLines = detail.value?.structureCheck.issues.map((issue) => `${issue.level}: ${issue.message}`) ?? []
        return [...structureLines, ...issueLines].join('\n').slice(0, 2000)
    }

    async function approve(): Promise<void> {
        await adminReviewRepository.approve(tutorialId.value)
    }

    async function reject(reason: string): Promise<void> {
        await adminReviewRepository.reject(tutorialId.value, reason.trim())
    }

    return { tutorialId, detail, sourceMarkdown, drafts, loading, error, load, markStep, buildRejectReason, approve, reject }
}
