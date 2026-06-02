<script setup lang="ts">
import type { AdminParsedStepDTO, AdminStructureIssueDTO } from '@/types/adminReview'

defineProps<{
    parsedStepCount: number
    hasBlockingStructureError: boolean
    hasSubtitle: boolean
    missingTimestampSteps: AdminParsedStepDTO[]
    displayedStructureIssues: AdminStructureIssueDTO[]
    unreviewedCount: number
    issueCount: number
}>()
</script>

<template>
    <v-card class="admin-structure-card" variant="flat">
        <h3>
            Structure Check
            <v-icon
                :icon="hasBlockingStructureError || missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'"
                :color="hasBlockingStructureError || missingTimestampSteps.length ? 'warning' : 'success'"
                size="18"
            />
        </h3>
        <div class="admin-check-list">
            <div class="admin-check-item admin-check-item--success">
                <v-icon icon="mdi-check-circle-outline" size="18" />
                <span>Markdown parsed successfully, <b>{{ parsedStepCount }}</b> Steps found</span>
            </div>
            <div :class="['admin-check-item', missingTimestampSteps.length ? 'admin-check-item--warning' : 'admin-check-item--success']">
                <v-icon :icon="missingTimestampSteps.length ? 'mdi-alert-outline' : 'mdi-check-circle-outline'" size="18" />
                <span v-if="missingTimestampSteps.length">Missing timestamp: {{ missingTimestampSteps.map((step) => `Step ${step.stepIndex}`).join(', ') }}</span>
                <span v-else>All Steps have timestamps</span>
            </div>
            <div :class="['admin-check-item', hasSubtitle ? 'admin-check-item--success' : 'admin-check-item--info']">
                <v-icon :icon="hasSubtitle ? 'mdi-check-circle-outline' : 'mdi-information-outline'" size="18" />
                <span>{{ hasSubtitle ? 'Subtitle is uploaded and ready' : 'No subtitle uploaded, does not block publishing' }}</span>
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
            <span>{{ unreviewedCount }} Steps unreviewed</span>
            <span v-if="issueCount">{{ issueCount }} Steps have issues</span>
        </div>
    </v-card>
</template>
