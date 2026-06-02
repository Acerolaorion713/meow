<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import PlyrPlayer from '@/components/player/PlyrPlayer.vue'
import { useAdminReviewDetail } from '@/composables/useAdminReviewDetail'
import type { StepAuditDraft } from '@/types/adminReview'
import { formatMs } from '@/utils/time'
import '@/styles/admin-review.scss'

interface SeekableStep {
    timeStartMs: number | null
}

const router = useRouter()
const { detail, drafts, loading, error, load, markStep, approve, reject } = useAdminReviewDetail()

const currentTime = ref(0)
const activePage = ref(1)
const rejectDialog = ref(false)
const confirmDialog = ref(false)
const stepMenu = ref(false)
const rejectReason = ref('')
const rejectType = ref('content')
const tldrMode = ref(false)
const pendingSeekMs = ref<number | null>(null)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)

const rejectTypes = [
    { title: '视频内容问题', value: 'content' },
    { title: 'Step 内容问题', value: 'step' },
    { title: 'Step 与视频不匹配', value: 'match' },
    { title: 'Markdown 解析异常', value: 'markdown' },
    { title: '时间戳异常', value: 'timestamp' },
    { title: '字幕异常', value: 'subtitle' },
    { title: '资源链接问题', value: 'resource' },
    { title: '其他', value: 'other' },
]

const activeStep = computed(() => detail.value?.structureCheck.parsedSteps[activePage.value - 1] ?? null)
const activeDraft = computed(() => drafts.value.find((draft) => draft.stepIndex === activeStep.value?.stepIndex) ?? null)
const reviewedCount = computed(() => drafts.value.filter((draft) => draft.status !== 'UNREVIEWED').length)
const issueDrafts = computed(() => drafts.value.filter((draft) => draft.status === 'ISSUE'))
const issueCount = computed(() => issueDrafts.value.length)
const unreviewedCount = computed(() => Math.max(0, drafts.value.length - reviewedCount.value))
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
const approvalIsClean = computed(() => unreviewedCount.value === 0 && !hasStructureWarning.value && issueCount.value === 0)

const visibleStepPages = computed(() => {
    const count = totalSteps.value
    if (count <= 5) return Array.from({ length: count }, (_, index) => index + 1)

    const start = Math.min(Math.max(activePage.value - 2, 1), count - 4)
    return Array.from({ length: 5 }, (_, index) => start + index)
})

const headerStatus = computed(() => {
    if (issueCount.value > 0) {
        return {
            label: `${String(issueCount.value)} 个 Step 有问题`,
            icon: 'mdi-close-circle-outline',
            className: 'admin-review-status--issue',
        }
    }

    if (reviewedCount.value === drafts.value.length && drafts.value.length > 0) {
        return {
            label: 'Step 已审完',
            icon: 'mdi-check-circle-outline',
            className: 'admin-review-status--approved',
        }
    }

    return {
        label: '未审核',
        icon: 'mdi-shield-alert-outline',
        className: 'admin-review-status--pending',
    }
})

function openReject(): void {
    rejectReason.value = issueDrafts.value.map((draft) => `Step ${String(draft.stepIndex)} ${draft.stepTitle}: ${draft.issueType ?? 'CONTENT'}`).join('\n')
    rejectType.value = issueDrafts.value.length > 0 ? 'step' : 'content'
    rejectDialog.value = true
}

function stepStatusLabel(status?: StepAuditDraft['status']): string {
    if (status === 'APPROVED') return '已通过'
    if (status === 'ISSUE') return '有问题'
    return '未审核'
}

function stepStatusClass(status?: StepAuditDraft['status']): string {
    if (status === 'APPROVED') return 'admin-step-status--approved'
    if (status === 'ISSUE') return 'admin-step-status--issue'
    return 'admin-step-status--pending'
}

function draftForPage(page: number): StepAuditDraft | undefined {
    const stepIndex = detail.value?.structureCheck.parsedSteps[page - 1]?.stepIndex
    return drafts.value.find((draft) => draft.stepIndex === stepIndex)
}

function timeRange(start?: number | null, end?: number | null): string {
    if (typeof start !== 'number' || typeof end !== 'number') return '无时间戳'
    return `${formatMs(start)} - ${formatMs(end)}`
}

function goStep(delta: number): void {
    const count = totalSteps.value
    activePage.value = Math.min(Math.max(activePage.value + delta, 1), Math.max(1, count))
    tldrMode.value = false
}

function setStep(page: number): void {
    activePage.value = page
    tldrMode.value = false
    stepMenu.value = false
}

function playStep(step: SeekableStep | null = activeStep.value): void {
    if (typeof step?.timeStartMs !== 'number') return
    pendingSeekMs.value = step.timeStartMs
    playerRef.value?.seekToMs(step.timeStartMs)
    playerRef.value?.play()
}

function markActive(status: StepAuditDraft['status'], issueType?: StepAuditDraft['issueType']): void {
    if (!activeStep.value) return
    markStep(activeStep.value.stepIndex, status, issueType)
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

onMounted(() => void load())
</script>

<template>
    <div class="admin-review-detail-page">
        <header class="admin-review-topbar">
            <div class="admin-review-title-group">
                <v-btn icon="mdi-arrow-left" variant="text" density="comfortable" @click="$router.push('/admin/reviews')" />
                <div class="admin-review-divider" />
                <h1>{{ detail?.title ?? '教程审核' }}</h1>
                <span class="admin-review-status" :class="headerStatus.className">
                    <v-icon :icon="headerStatus.icon" size="16" />
                    {{ headerStatus.label }}
                </span>
                <span class="admin-review-count">{{ reviewedCount }} / {{ drafts.length }} Step 已审</span>
            </div>
            <div class="admin-review-top-actions">
                <v-btn class="admin-review-reject-btn" variant="outlined" prepend-icon="mdi-close-circle-outline" @click="openReject">驳回</v-btn>
                <v-btn class="admin-review-approve-btn" variant="flat" prepend-icon="mdi-check" :disabled="hasBlockingStructureError" @click="confirmDialog = true">
                    通过审核
                </v-btn>
            </div>
        </header>

        <v-alert v-if="error" type="error" variant="tonal" class="ma-4" :text="error" />
        <v-skeleton-loader v-if="loading" class="ma-6" type="article, article" />

        <main v-else-if="detail" class="admin-review-detail-grid">
            <section class="admin-review-left">
                <v-card class="admin-detail-video-card" variant="flat">
                    <PlyrPlayer
                        ref="playerRef"
                        :src="detail.video.playbackUrl"
                        :type="detail.video.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4'"
                        :poster="detail.video.posterUrl ?? undefined"
                        :tracks="detail.video.tracks.map((track) => ({ kind: 'subtitles', label: track.label, srclang: track.language, src: track.url, default: true }))"
                        :pending-seek-ms="pendingSeekMs"
                        @time-update="currentTime = $event"
                        @pending-seek-handled="pendingSeekMs = null"
                    />
                </v-card>

                <v-card class="admin-current-step-card" variant="flat">
                    <div class="admin-current-step-head">
                        <div>
                            <span>Step {{ activePage }}</span>
                            <h2>{{ activeStep?.title ?? '未解析 Step' }}</h2>
                        </div>
                        <strong :class="stepStatusClass(activeDraft?.status)">{{ stepStatusLabel(activeDraft?.status) }}</strong>
                    </div>
                    <div class="admin-current-step-time">
                        <v-icon icon="mdi-clock-outline" size="16" />
                        <code>{{ timeRange(activeStep?.timeStartMs, activeStep?.timeEndMs) }}</code>
                    </div>
                    <v-btn
                        class="admin-play-step-btn"
                        variant="tonal"
                        prepend-icon="mdi-play-circle-outline"
                        :disabled="typeof activeStep?.timeStartMs !== 'number'"
                        @click="playStep()"
                    >
                        播放此片段
                    </v-btn>
                </v-card>

                <div class="admin-detail-info-grid">
                    <v-card class="admin-detail-info-card" variant="flat">
                        <h3>基础信息</h3>
                        <dl>
                            <div>
                                <dt>创作者</dt>
                                <dd>{{ detail.author.nickname }}</dd>
                            </div>
                            <div>
                                <dt>所属社区</dt>
                                <dd class="admin-linkish">{{ detail.community.name }}</dd>
                            </div>
                            <div>
                                <dt>视频时长</dt>
                                <dd>{{ formatMs(detail.durationMs) }}</dd>
                            </div>
                            <div>
                                <dt>提交时间</dt>
                                <dd>{{ detail.submittedAt }}</dd>
                            </div>
                        </dl>
                    </v-card>
                    <v-card class="admin-detail-info-card" variant="flat">
                        <h3>简介</h3>
                        <p>{{ detail.summary }}</p>
                    </v-card>
                </div>
            </section>

            <section class="admin-review-right">
                <v-card class="admin-structure-card" variant="flat">
                    <h3>
                        结构检查结果
                        <v-icon
                            :icon="hasBlockingStructureError || missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'"
                            :color="hasBlockingStructureError || missingTimestampSteps.length ? 'warning' : 'success'"
                            size="18"
                        />
                    </h3>
                    <div class="admin-check-list">
                        <div class="admin-check-item admin-check-item--success">
                            <v-icon icon="mdi-check-circle-outline" size="18" />
                            <span>Markdown 解析成功，共解析 <b>{{ detail.structureCheck.parsedSteps.length }}</b> 个 Step</span>
                        </div>
                        <div :class="['admin-check-item', missingTimestampSteps.length ? 'admin-check-item--warning' : 'admin-check-item--success']">
                            <v-icon :icon="missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'" size="18" />
                            <span v-if="missingTimestampSteps.length">存在缺失时间戳的 Step：{{ missingTimestampSteps.map((step) => `Step ${step.stepIndex}`).join('、') }}</span>
                            <span v-else>所有 Step 均已绑定时间戳</span>
                        </div>
                        <div :class="['admin-check-item', hasSubtitle ? 'admin-check-item--success' : 'admin-check-item--info']">
                            <v-icon :icon="hasSubtitle ? 'mdi-check-circle-outline' : 'mdi-information-outline'" size="18" />
                            <span>{{ hasSubtitle ? '字幕已上传并解析成功' : '未上传字幕（不影响发布）' }}</span>
                        </div>
                        <div
                            v-for="issue in displayedStructureIssues"
                            :key="issue.code + issue.message"
                            :class="['admin-check-item', issue.level === 'ERROR' ? 'admin-check-item--error' : 'admin-check-item--warning']"
                        >
                            <v-icon :icon="issue.level === 'ERROR' ? 'mdi-close-circle-outline' : 'mdi-alert-outline'" size="18" />
                            <span>{{ issue.message }}</span>
                        </div>
                    </div>
                    <div class="admin-check-summary">
                        <span>{{ unreviewedCount }} 个 Step 未审核</span>
                        <span v-if="issueCount">{{ issueCount }} 个 Step 有问题</span>
                    </div>
                </v-card>

                <v-card class="admin-preview-card" variant="flat">
                    <div class="admin-preview-nav">
                        <v-btn icon="mdi-chevron-left" variant="text" :disabled="activePage <= 1" @click="goStep(-1)" />
                        <button
                            v-for="page in visibleStepPages"
                            :key="page"
                            type="button"
                            :class="[stepStatusClass(draftForPage(page)?.status), { 'admin-preview-dot--active': activePage === page }]"
                            @click="setStep(page)"
                        >
                            {{ page }}
                        </button>
                        <v-menu v-if="totalSteps > 5" v-model="stepMenu" location="bottom" :close-on-content-click="false">
                            <template #activator="{ props }">
                                <v-btn v-bind="props" class="admin-preview-more" icon="mdi-dots-horizontal" variant="text" aria-label="查看全部 Step 状态" />
                            </template>
                            <v-card class="admin-step-menu" variant="flat">
                                <div class="admin-step-menu__head">全部 Step 状态</div>
                                <div class="admin-step-menu__grid">
                                    <button
                                        v-for="(step, index) in detail.structureCheck.parsedSteps"
                                        :key="step.stepIndex"
                                        type="button"
                                        :class="[stepStatusClass(drafts[index]?.status), { 'admin-preview-dot--active': activePage === index + 1 }]"
                                        @click="setStep(index + 1)"
                                    >
                                        {{ index + 1 }}
                                    </button>
                                </div>
                            </v-card>
                        </v-menu>
                        <v-btn icon="mdi-chevron-right" variant="text" :disabled="activePage >= totalSteps" @click="goStep(1)" />
                    </div>
                    <div class="admin-preview-body">
                        <CanvasTutorialPane
                            :source="detail.sourceMarkdown"
                            :current-time="currentTime"
                            :active-page="activePage"
                            :tldr-mode="tldrMode"
                            @update:active-page="setStep"
                            @update:tldr-mode="tldrMode = $event"
                            @seek-step="playStep"
                            @back-to-current-step="setStep(activePage)"
                        />
                    </div>
                    <div class="admin-step-audit-actions">
                        <div class="admin-step-audit-row">
                            <v-btn class="admin-step-issue-btn" variant="outlined" prepend-icon="mdi-close-circle-outline" @click="markActive('ISSUE', 'CONTENT')">
                                标记有问题
                            </v-btn>
                            <v-btn class="admin-step-pass-btn" variant="flat" prepend-icon="mdi-check-circle-outline" @click="markActive('APPROVED')">
                                通过此 Step
                            </v-btn>
                        </div>
                    </div>
                </v-card>
            </section>
        </main>

        <v-dialog v-model="confirmDialog" max-width="430" scrim="rgba(0, 0, 0, 0.42)">
            <v-card class="admin-review-modal admin-approve-modal" :class="{ 'admin-approve-modal--clean': approvalIsClean }" variant="flat">
                <div class="admin-approve-icon">
                    <v-icon icon="mdi-check-circle-outline" size="34" />
                </div>
                <h2>确认通过审核？</h2>
                <p>通过后该教程将发布到平台，普通用户可以浏览和学习。</p>
                <div v-if="unreviewedCount > 0" class="admin-modal-warning">
                    <v-icon icon="mdi-alert-outline" size="20" />
                    <span>当前仍有 {{ unreviewedCount }} 个 Step 未审核，是否继续通过？</span>
                </div>
                <div v-else-if="hasStructureWarning" class="admin-modal-warning">
                    <v-icon icon="mdi-alert-outline" size="20" />
                    <span>当前存在结构检查警告，是否仍然通过？</span>
                </div>
                <div class="admin-modal-actions">
                    <v-btn class="admin-modal-cancel" variant="flat" @click="confirmDialog = false">取消</v-btn>
                    <v-btn class="admin-modal-confirm admin-modal-confirm--success" variant="flat" @click="confirmApprove">确认通过</v-btn>
                </div>
            </v-card>
        </v-dialog>

        <v-dialog v-model="rejectDialog" max-width="560" scrim="rgba(0, 0, 0, 0.42)">
            <v-card class="admin-review-modal admin-reject-modal" variant="flat">
                <div class="admin-reject-modal__header">
                    <h2>
                        <v-icon icon="mdi-close-circle-outline" size="26" />
                        驳回教程
                    </h2>
                    <v-btn icon="mdi-close" variant="text" density="comfortable" @click="rejectDialog = false" />
                </div>
                <div class="admin-reject-form">
                    <label>驳回原因类型</label>
                    <v-select
                        v-model="rejectType"
                        class="rounded-select"
                        :items="rejectTypes"
                        item-title="title"
                        item-value="value"
                        hide-details
                        variant="outlined"
                        density="comfortable"
                        menu-icon="mdi-chevron-down"
                    />

                    <div v-if="issueDrafts.length > 0" class="admin-rejected-steps">
                        <strong>已标记问题的 Step：</strong>
                        <div>
                            <span v-for="draft in issueDrafts" :key="draft.stepIndex">Step {{ draft.stepIndex }}</span>
                        </div>
                    </div>

                    <label>详细说明</label>
                    <v-textarea
                        v-model="rejectReason"
                        class="rounded-input"
                        rows="4"
                        counter="2000"
                        hide-details
                        variant="outlined"
                        placeholder="请详细说明驳回原因，以便创作者修改..."
                    />
                </div>
                <div class="admin-modal-actions">
                    <v-btn class="admin-modal-cancel" variant="flat" @click="rejectDialog = false">取消</v-btn>
                    <v-btn class="admin-modal-confirm admin-modal-confirm--error" variant="flat" @click="confirmReject">确认驳回</v-btn>
                </div>
            </v-card>
        </v-dialog>
    </div>
</template>
