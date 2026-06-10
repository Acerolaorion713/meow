<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AdminReviewActionBar from '@/components/admin/AdminReviewActionBar.vue'
import AdminReviewHeader from '@/components/admin/AdminReviewHeader.vue'
import AdminReviewMetaCard from '@/components/admin/AdminReviewMetaCard.vue'
import AdminReviewStepCard from '@/components/admin/AdminReviewStepCard.vue'
import AdminReviewStepList from '@/components/admin/AdminReviewStepList.vue'
import AdminReviewStructureCard from '@/components/admin/AdminReviewStructureCard.vue'
import AdminReviewVideoPanel from '@/components/admin/AdminReviewVideoPanel.vue'
import RejectReasonDialog from '@/components/admin/RejectReasonDialog.vue'
import { useAdminReviewDetail } from '@/composables/admin'
import { useAdminStepAudit } from '@/composables/admin'
import { useAdminStructureCheck } from '@/composables/admin'
import type { StepAuditDraft } from '@/types/adminReview'
import '@/styles/admin-review.scss'

interface SeekableStep {
    timestamp: { startMs: number | null }
}

const router = useRouter()
const { detail, sourceMarkdown, drafts, loading, error, load, approve, reject } = useAdminReviewDetail()
const structure = useAdminStructureCheck(detail)
const stepAudit = useAdminStepAudit({
    drafts,
    steps: computed(() => detail.value?.structureCheck.parsedSteps ?? []),
})

const currentTime = ref(0)
const rejectDialog = ref(false)
const confirmDialog = ref(false)
const rejectReason = ref('')
const rejectType = ref('content')
const tldrMode = ref(false)
const pendingSeekMs = ref<number | null>(null)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
const approveDisabled = computed(
    () =>
        structure.hasBlockingStructureError.value ||
        stepAudit.unreviewedCount.value > 0 ||
        stepAudit.issueCount.value > 0,
)
const approveDisabledReason = computed(() => {
    if (structure.hasBlockingStructureError.value) return '当前存在阻塞性的结构问题'
    if (stepAudit.unreviewedCount.value > 0) return '请先完成所有步骤审核'
    if (stepAudit.issueCount.value > 0) return '请先处理已标记的问题步骤'
    return ''
})

const rejectTypes = [
    { title: '视频内容问题', value: 'content' },
    { title: '步骤内容问题', value: 'step' },
    { title: '步骤与视频不匹配', value: 'match' },
    { title: 'Markdown 解析问题', value: 'markdown' },
    { title: '时间戳问题', value: 'timestamp' },
    { title: '字幕问题', value: 'subtitle' },
    { title: '资源链接问题', value: 'resource' },
    { title: '其他', value: 'other' },
]

const approvalIsClean = computed(() => stepAudit.unreviewedCount.value === 0 && !structure.hasStructureWarning.value && stepAudit.issueCount.value === 0)

function openReject(): void {
    rejectReason.value = stepAudit.buildRejectReason()
    rejectType.value = stepAudit.issueDrafts.value.length > 0 ? 'step' : 'content'
    rejectDialog.value = true
}

function setStep(page: number): void {
    stepAudit.setStep(page)
    tldrMode.value = false
}

function goStep(delta: number): void {
    stepAudit.goStep(delta)
    tldrMode.value = false
}

function playStep(step: SeekableStep | null = stepAudit.activeStep.value): void {
    if (typeof step?.timestamp.startMs !== 'number') return
    pendingSeekMs.value = step.timestamp.startMs
    playerRef.value?.seekToMs(step.timestamp.startMs)
    playerRef.value?.play()
}

function markActive(status: StepAuditDraft['status'], issueType?: StepAuditDraft['issueType']): void {
    if (!stepAudit.activeStep.value) return
    stepAudit.markStep(stepAudit.activeStep.value.index, status, issueType)
}

async function confirmApprove(): Promise<void> {
    await approve()
    confirmDialog.value = false
    await router.push('/admin/reviews')
}

async function confirmReject(): Promise<void> {
    const selectedType = rejectTypes.find((item) => item.value === rejectType.value)?.title ?? '其他'
    const reason = [`驳回原因类型：${selectedType}`, rejectReason.value.trim()].filter(Boolean).join('\n\n')
    await reject(reason)
    rejectDialog.value = false
    await router.push('/admin/reviews')
}

function statusClassForPage(page: number): string {
    return stepAudit.stepStatusClass(stepAudit.draftForPage(page)?.status)
}

onMounted(() => void load())
</script>

<template>
    <div class="admin-review-detail-page">
        <AdminReviewHeader
            :title="detail?.tutorial.title ?? '教程审核'"
            :status="stepAudit.headerStatus.value"
            :reviewed-count="stepAudit.reviewedCount.value"
            :draft-count="drafts.length"
            :approve-disabled="approveDisabled"
            :approve-disabled-reason="approveDisabledReason"
            @back="router.push('/admin/reviews')"
            @reject="openReject"
            @approve="confirmDialog = true"
        />

        <v-alert v-if="error" type="error" variant="tonal" class="ma-4" :text="error" />
        <div v-if="loading" class="admin-review-detail-loading ma-6">
            <v-progress-linear
                v-for="index in 2"
                :key="index"
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="admin-review-loading-bar"
            />
        </div>

        <main v-else-if="detail" class="admin-review-detail-grid">
            <section class="admin-review-left">
                <AdminReviewVideoPanel
                    ref="playerRef"
                    :video="detail.video"
                    :pending-seek-ms="pendingSeekMs"
                    @time-update="currentTime = $event"
                    @pending-seek-handled="pendingSeekMs = null"
                />

                <AdminReviewStepCard
                    :active-page="stepAudit.activePage.value"
                    :active-step="stepAudit.activeStep.value"
                    :active-draft="stepAudit.activeDraft.value"
                    :status-label="stepAudit.stepStatusLabel(stepAudit.activeDraft.value?.status)"
                    :status-class="stepAudit.stepStatusClass(stepAudit.activeDraft.value?.status)"
                    @play="playStep()"
                />

                <AdminReviewMetaCard :detail="detail" />
            </section>

            <section class="admin-review-right">
                <AdminReviewStructureCard
                    :parsed-step-count="detail.structureCheck.parsedSteps.length"
                    :has-blocking-structure-error="structure.hasBlockingStructureError.value"
                    :has-subtitle="structure.hasSubtitle.value"
                    :missing-timestamp-steps="structure.missingTimestampSteps.value"
                    :displayed-structure-issues="structure.displayedStructureIssues.value"
                    :grouped-structure-issues="structure.groupedStructureIssues.value"
                    :unreviewed-count="stepAudit.unreviewedCount.value"
                    :issue-count="stepAudit.issueCount.value"
                />

                <AdminReviewStepList
                    :active-page="stepAudit.activePage.value"
                    :step-menu="stepAudit.stepMenu.value"
                    :total-steps="structure.totalSteps.value"
                    :visible-step-pages="stepAudit.visibleStepPages.value"
                    :parsed-steps="detail.structureCheck.parsedSteps"
                    :drafts="drafts"
                    :source-markdown="sourceMarkdown"
                    :current-time="currentTime"
                    :tldr-mode="tldrMode"
                    :status-class-for-page="statusClassForPage"
                    @update:active-page="setStep"
                    @update:step-menu="stepAudit.stepMenu.value = $event"
                    @update:tldr-mode="tldrMode = $event"
                    @go-step="goStep"
                    @seek-step="playStep"
                    @back-to-current-step="setStep(stepAudit.activePage.value)"
                    @mark-issue="markActive('ISSUE', 'CONTENT')"
                    @mark-approved="markActive('APPROVED')"
                />
            </section>
        </main>

        <AdminReviewActionBar
            v-model="confirmDialog"
            :approval-is-clean="approvalIsClean"
            :unreviewed-count="stepAudit.unreviewedCount.value"
            :has-structure-warning="structure.hasStructureWarning.value"
            :issue-count="stepAudit.issueCount.value"
            @confirm="confirmApprove"
        />

        <RejectReasonDialog
            v-model="rejectDialog"
            v-model:reject-reason="rejectReason"
            v-model:reject-type="rejectType"
            :reject-types="rejectTypes"
            :issue-drafts="stepAudit.issueDrafts.value"
            @confirm="confirmReject"
        />
    </div>
</template>
