<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminReviewRepository } from '@/api/admin'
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
import type { PlayerStepMarker } from '@/components/player/PlyrPlayer.vue'
import type { StepAuditDraft } from '@/types/adminReview'
import { ApiRequestError, getApiErrorMessage } from '@/utils/api'
import { formatDisplayStep } from '@/utils/steps'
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
const takeDownDialog = ref(false)
const rejectReason = ref('')
const rejectType = ref('content')
const restoreLoading = ref(false)
const actionLoading = reactive({
    approve: false,
    reject: false,
    takeDown: false,
})
const tldrMode = ref(false)
const pendingSeekMs = ref<number | null>(null)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})
const isAdminDelisted = computed(
    () => {
        const tutorial = detail.value?.tutorial
        return (
            tutorial?.canRestore === true ||
            (tutorial?.status === 'DELETED' && tutorial.reviewStatus === 'APPROVED' && Boolean(tutorial.deletedAt))
        )
    },
)
const isPendingReview = computed(() => detail.value?.tutorial.reviewStatus === 'PENDING_REVIEW')
const isApprovedPublished = computed(() => {
    const tutorial = detail.value?.tutorial
    return tutorial?.reviewStatus === 'APPROVED' && tutorial.status === 'PUBLISHED' && !tutorial.deletedAt
})
const isRejected = computed(() => detail.value?.tutorial.reviewStatus === 'REJECTED')
const showApproveReject = computed(() => isPendingReview.value)
const showTakeDown = computed(() => isApprovedPublished.value)
const showNoActions = computed(() => isRejected.value || (!showApproveReject.value && !showTakeDown.value && !isAdminDelisted.value))
const headerActionMode = computed<'review' | 'takeDown' | 'delisted' | 'none'>(() => {
    if (isAdminDelisted.value) return 'delisted'
    if (showApproveReject.value) return 'review'
    if (showTakeDown.value) return 'takeDown'
    if (showNoActions.value) return 'none'
    return 'none'
})
const headerStatus = computed(() =>
    isAdminDelisted.value
        ? { label: '已下架', icon: 'mdi-delete-clock-outline', className: 'admin-status--delisted' }
        : stepAudit.headerStatus.value,
)
const approveDisabled = computed(
    () =>
        !isPendingReview.value ||
        isAdminDelisted.value ||
        structure.hasBlockingStructureError.value ||
        stepAudit.unreviewedCount.value > 0 ||
        stepAudit.issueCount.value > 0,
)
const approveDisabledReason = computed(() => {
    if (!isPendingReview.value) return '当前教程状态已变化，请刷新后重试'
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
const stepMarkers = computed<PlayerStepMarker[]>(() =>
    (detail.value?.structureCheck.parsedSteps ?? [])
        .filter((step) => typeof step.timestamp.startMs === 'number')
        .map((step) => ({
            id: String(step.index),
            index: step.index,
            startMs: step.timestamp.startMs ?? 0,
            label: `步骤 ${formatDisplayStep(step.index)}`,
        })),
)

function openReject(): void {
    if (!ensurePendingReview()) return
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
    if (!isPendingReview.value) return
    if (!stepAudit.activeStep.value) return
    stepAudit.markStep(stepAudit.activeStep.value.index, status, issueType)
}

function notify(color: 'success' | 'error', message: string): void {
    notification.color = color
    notification.message = message
    notification.show = true
}

function staleStatusMessage(): void {
    notify('error', '当前教程状态已变化，请刷新后重试')
}

function ensurePendingReview(): boolean {
    if (detail.value?.tutorial.reviewStatus === 'PENDING_REVIEW') return true
    staleStatusMessage()
    void load()
    return false
}

function formatActionError(error: unknown, fallback: string): string {
    if (error instanceof ApiRequestError && error.status === 409) return '当前教程状态已变化，请刷新后重试'
    return getApiErrorMessage(error, fallback)
}

async function confirmApprove(): Promise<void> {
    if (actionLoading.approve || actionLoading.reject || actionLoading.takeDown) return
    if (!ensurePendingReview()) return
    actionLoading.approve = true
    try {
        await approve()
        confirmDialog.value = false
        await router.push('/admin/reviews')
    } catch (error) {
        notify('error', formatActionError(error, '通过审核失败，请稍后重试'))
        if (error instanceof ApiRequestError && error.status === 409) await load()
    } finally {
        actionLoading.approve = false
    }
}

async function confirmReject(): Promise<void> {
    if (actionLoading.reject || actionLoading.approve || actionLoading.takeDown) return
    if (!ensurePendingReview()) return
    const selectedType = rejectTypes.find((item) => item.value === rejectType.value)?.title ?? '其他'
    const reason = [`驳回原因类型：${selectedType}`, rejectReason.value.trim()].filter(Boolean).join('\n\n')
    actionLoading.reject = true
    try {
        await reject(reason)
        rejectDialog.value = false
        await router.push('/admin/reviews')
    } catch (error) {
        notify('error', formatActionError(error, '驳回教程失败，请稍后重试'))
        if (error instanceof ApiRequestError && error.status === 409) await load()
    } finally {
        actionLoading.reject = false
    }
}

function statusClassForPage(page: number): string {
    return stepAudit.stepStatusClass(stepAudit.draftForPage(page)?.status)
}

async function restoreDelistedTutorial(): Promise<void> {
    if (!detail.value) return
    restoreLoading.value = true
    try {
        await adminReviewRepository.restoreTutorial(detail.value.tutorial.id)
        notification.color = 'success'
        notification.message = '已恢复上架'
        notification.show = true
        await router.push({ path: '/admin/reviews', query: { view: 'DELISTED' } })
    } catch (error) {
        notification.color = 'error'
        notification.message = getApiErrorMessage(error, '恢复上架失败，请稍后重试')
        notification.show = true
    } finally {
        restoreLoading.value = false
    }
}

async function confirmTakeDown(): Promise<void> {
    if (!detail.value || actionLoading.takeDown || actionLoading.approve || actionLoading.reject) return
    if (!showTakeDown.value) {
        staleStatusMessage()
        await load()
        return
    }
    actionLoading.takeDown = true
    try {
        await adminReviewRepository.delistTutorial(detail.value.tutorial.id)
        notify('success', '教程已下架')
        takeDownDialog.value = false
        await load()
    } catch (error) {
        notify('error', formatActionError(error, '下架教程失败，请稍后重试'))
        if (error instanceof ApiRequestError && error.status === 409) await load()
    } finally {
        actionLoading.takeDown = false
    }
}

onMounted(() => void load())
</script>

<template>
    <div class="admin-review-detail-page">
        <AdminReviewHeader
            :title="detail?.tutorial.title ?? '教程审核'"
            :status="headerStatus"
            :reviewed-count="stepAudit.reviewedCount.value"
            :draft-count="drafts.length"
            :approve-disabled="approveDisabled"
            :approve-disabled-reason="approveDisabledReason"
            :action-mode="headerActionMode"
            :approve-loading="actionLoading.approve"
            :reject-loading="actionLoading.reject"
            :take-down-loading="actionLoading.takeDown"
            :restore-loading="restoreLoading"
            @back="router.push('/admin/reviews')"
            @reject="openReject"
            @approve="confirmDialog = true"
            @take-down="takeDownDialog = true"
            @restore="restoreDelistedTutorial"
        />

        <v-alert v-if="error" type="error" variant="tonal" class="ma-4" :text="error" />
        <div v-if="loading" class="admin-review-detail-loading ma-6">
            <v-progress-linear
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
                    :step-markers="stepMarkers"
                    @time-update="currentTime = $event"
                    @pending-seek-handled="pendingSeekMs = null"
                />

                <div class="admin-review-left-row">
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

                    <AdminReviewStepCard
                        :active-page="stepAudit.activePage.value"
                        :active-step="stepAudit.activeStep.value"
                        :active-draft="stepAudit.activeDraft.value"
                        :status-label="stepAudit.stepStatusLabel(stepAudit.activeDraft.value?.status)"
                        :status-class="stepAudit.stepStatusClass(stepAudit.activeDraft.value?.status)"
                        @play="playStep()"
                    />
                </div>

                <AdminReviewMetaCard :detail="detail" />
            </section>

            <section class="admin-review-right">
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
                    :readonly="!isPendingReview"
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
            v-if="showApproveReject"
            v-model="confirmDialog"
            :approval-is-clean="approvalIsClean"
            :unreviewed-count="stepAudit.unreviewedCount.value"
            :has-structure-warning="structure.hasStructureWarning.value"
            :issue-count="stepAudit.issueCount.value"
            :loading="actionLoading.approve"
            @confirm="confirmApprove"
        />

        <RejectReasonDialog
            v-if="showApproveReject"
            v-model="rejectDialog"
            v-model:reject-reason="rejectReason"
            v-model:reject-type="rejectType"
            :reject-types="rejectTypes"
            :issue-drafts="stepAudit.issueDrafts.value"
            :loading="actionLoading.reject"
            @confirm="confirmReject"
        />

        <v-dialog v-model="takeDownDialog" max-width="480">
            <v-card class="admin-confirm-dialog" variant="flat">
                <v-card-title>确认下架该教程？</v-card-title>
                <v-card-text>
                    <p>下架后，该教程将不再出现在首页、搜索结果、社区教程列表和他人主页公开教程列表中。</p>
                    <p>作者仍可在自己的投稿中看到该作品。</p>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="actionLoading.takeDown" @click="takeDownDialog = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="actionLoading.takeDown" @click="confirmTakeDown">下架</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
        </v-snackbar>
    </div>
</template>
