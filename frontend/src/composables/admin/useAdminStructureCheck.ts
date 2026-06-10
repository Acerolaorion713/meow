import { computed, type Ref } from 'vue'
import type { AdminReviewDetailDTO, AdminStructureIssueDTO, StructureIssueLevel } from '@/types/adminReview'
import { toDisplayStepNo } from '@/utils/steps'

export interface GroupedStructureIssue {
    code: string
    level: StructureIssueLevel
    count: number
    message: string
    displayText: string
}

function isCoverIssue(issue: AdminStructureIssueDTO): boolean {
    const code = issue.code.toUpperCase()
    return issue.message.includes('封面') || code.includes('COVER')
}

function isMissingTimestampIssue(issue: AdminStructureIssueDTO): boolean {
    const code = issue.code.toUpperCase()
    return code.includes('TIMESTAMP') && code.includes('MISSING')
}

function issueTitle(issue: AdminStructureIssueDTO): string {
    const code = issue.code.toUpperCase()
    if (isMissingTimestampIssue(issue)) return '缺少时间戳'
    if (code.includes('TIMESTAMP')) return '时间戳异常'
    return issue.message
}

function issueStepText(issues: AdminStructureIssueDTO[]): string | null {
    const steps = Array.from(
        new Set(
            issues
                .map((issue) => toDisplayStepNo(issue.stepIndex))
                .filter((stepNo): stepNo is number => stepNo !== null),
        ),
    ).sort((a, b) => a - b)

    if (steps.length === 0) return null
    return `步骤 ${steps.join('、')}`
}

export function groupStructureIssues(issues: AdminStructureIssueDTO[]): GroupedStructureIssue[] {
    const groups = new Map<string, AdminStructureIssueDTO[]>()

    for (const issue of issues) {
        const list = groups.get(issue.code) ?? []
        list.push(issue)
        groups.set(issue.code, list)
    }

    return Array.from(groups.entries()).map(([code, items]) => {
        const primary = items[0]
        if (!primary) {
            return {
                code,
                level: 'WARNING',
                count: 0,
                message: '',
                displayText: code,
            }
        }
        const stepText = issueStepText(items)
        const title = issueTitle(primary)
        const hasError = items.some((item) => item.level === 'ERROR')

        return {
            code,
            level: hasError ? 'ERROR' : 'WARNING',
            count: items.length,
            message: primary.message,
            displayText: stepText ? `${title}：${stepText}` : items.length > 1 ? `${title}（${String(items.length)} 项）` : title,
        }
    })
}

export function useAdminStructureCheck(detail: Ref<AdminReviewDetailDTO | null>) {
    const totalSteps = computed(() => detail.value?.structureCheck.parsedSteps.length ?? 0)
    const hasBlockingStructureError = computed(() => detail.value?.structureCheck.issues.some((issue) => issue.level === 'ERROR') ?? false)
    const hasSubtitle = computed(() => (detail.value?.video.tracks.length ?? 0) > 0)
    const missingTimestampSteps = computed(() =>
        detail.value?.structureCheck.parsedSteps.filter((step) => step.timestamp.startMs === null || step.timestamp.endMs === null) ?? [],
    )
    const displayedStructureIssues = computed(
        () =>
            detail.value?.structureCheck.issues.filter((issue) => !isCoverIssue(issue) && !isMissingTimestampIssue(issue)) ?? [],
    )
    const groupedStructureIssues = computed(() => groupStructureIssues(displayedStructureIssues.value))
    const hasStructureWarning = computed(() => missingTimestampSteps.value.length > 0 || groupedStructureIssues.value.some((issue) => issue.level === 'WARNING'))

    return {
        totalSteps,
        hasBlockingStructureError,
        hasSubtitle,
        missingTimestampSteps,
        displayedStructureIssues,
        groupedStructureIssues,
        hasStructureWarning,
    }
}
