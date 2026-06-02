<script setup lang="ts">
import type { AdminParsedStepDTO, StepAuditDraft } from '@/types/adminReview'
import { formatMs } from '@/utils/time'

defineProps<{
    activePage: number
    activeStep: AdminParsedStepDTO | null
    activeDraft: StepAuditDraft | null
    statusLabel: string
    statusClass: string
}>()

const emit = defineEmits<{
    play: []
}>()

function timeRange(start?: number | null, end?: number | null): string {
    if (typeof start !== 'number' || typeof end !== 'number') return 'No timestamp'
    return `${formatMs(start)} - ${formatMs(end)}`
}
</script>

<template>
    <v-card class="admin-current-step-card" variant="flat">
        <div class="admin-current-step-head">
            <div>
                <span>Step {{ activePage }}</span>
                <h2>{{ activeStep?.title ?? 'Unparsed Step' }}</h2>
            </div>
            <strong :class="statusClass">{{ statusLabel }}</strong>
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
            @click="emit('play')"
        >
            Play this segment
        </v-btn>
    </v-card>
</template>
