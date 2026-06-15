<script setup lang="ts">
import type { AdminParsedStepDTO, AdminStructureIssueDTO } from '@/types/adminReview'
import type { GroupedStructureIssue } from '@/composables/admin/useAdminStructureCheck'
import { formatDisplayStep } from '@/utils/steps'

defineProps<{
    parsedStepCount: number
    hasBlockingStructureError: boolean
    hasSubtitle: boolean
    missingTimestampSteps: AdminParsedStepDTO[]
    displayedStructureIssues: AdminStructureIssueDTO[]
    groupedStructureIssues: GroupedStructureIssue[]
    unreviewedCount: number
    issueCount: number
}>()
</script>

<template>
    <v-card class="admin-structure-card" variant="flat">
        <h3>
            结构检查
            <v-icon
                :icon="hasBlockingStructureError || missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'"
                :color="hasBlockingStructureError || missingTimestampSteps.length ? 'warning' : 'success'"
                size="18"
            />
        </h3>
        <div class="admin-check-list">
            <div class="admin-check-item admin-check-item--success">
                <v-icon icon="mdi-check-circle-outline" size="18" />
                <span>Markdown 解析成功，共发现 <b>{{ parsedStepCount }}</b> 个步骤</span>
            </div>
            <div :class="['admin-check-item', missingTimestampSteps.length ? 'admin-check-item--warning' : 'admin-check-item--success']">
                <v-icon :icon="missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'" size="18" />
                <span v-if="missingTimestampSteps.length">
                    缺少时间戳：{{ missingTimestampSteps.map((step) => `步骤 ${formatDisplayStep(step.index)}`).join('、') }}
                </span>
                <span v-else>所有步骤均已设置时间戳</span>
            </div>
            <div :class="['admin-check-item', hasSubtitle ? 'admin-check-item--success' : 'admin-check-item--info']">
                <v-icon :icon="hasSubtitle ? 'mdi-check-circle-outline' : 'mdi-information-outline'" size="18" />
                <span>{{ hasSubtitle ? '字幕已上传并可用' : '未上传字幕，发布后不会显示字幕开关' }}</span>
            </div>
            <div
                v-for="(issue, index) in displayedStructureIssues"
                :key="`${issue.code}-${issue.stepIndex ?? 'all'}-${index}`"
                :class="[
                    'admin-check-item',
                    issue.level === 'ERROR' ? 'admin-check-item--error' : issue.level === 'INFO' ? 'admin-check-item--info' : 'admin-check-item--warning',
                ]"
            >
                <v-icon
                    :icon="issue.level === 'ERROR' ? 'mdi-close-circle-outline' : issue.level === 'INFO' ? 'mdi-information-outline' : 'mdi-alert-outline'"
                    size="18"
                />
                <span>
                    <b v-if="issue.stepIndex !== null && issue.stepIndex !== undefined">第 {{ formatDisplayStep(issue.stepIndex) }} 步</b>
                    <template v-if="issue.stepTitle">《{{ issue.stepTitle }}》</template>
                    {{ issue.message }}
                    <small v-if="issue.suggestion" class="d-block mt-1">{{ issue.suggestion }}</small>
                </span>
            </div>
        </div>
        <div class="admin-check-summary">
            <span>{{ unreviewedCount }} 个步骤未审核</span>
            <span v-if="issueCount">{{ issueCount }} 个步骤有问题</span>
        </div>
    </v-card>
</template>
