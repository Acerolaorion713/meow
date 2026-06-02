<script setup lang="ts">
import type { StepAuditDraft } from '@/types/adminReview'

defineProps<{
    modelValue: boolean
    rejectReason: string
    rejectType: string
    rejectTypes: { title: string; value: string }[]
    issueDrafts: StepAuditDraft[]
}>()

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    'update:rejectReason': [value: string]
    'update:rejectType': [value: string]
    confirm: []
}>()
</script>

<template>
    <v-dialog :model-value="modelValue" max-width="560" scrim="rgba(0, 0, 0, 0.42)" @update:model-value="emit('update:modelValue', $event)">
        <v-card class="admin-review-modal admin-reject-modal" variant="flat">
            <div class="admin-reject-modal__header">
                <h2>
                    <v-icon icon="mdi-close-circle-outline" size="26" />
                    Reject Tutorial
                </h2>
                <v-btn icon="mdi-close" variant="text" density="comfortable" @click="emit('update:modelValue', false)" />
            </div>
            <div class="admin-reject-form">
                <label>Reject Reason Type</label>
                <v-select
                    :model-value="rejectType"
                    class="rounded-select"
                    :items="rejectTypes"
                    item-title="title"
                    item-value="value"
                    hide-details
                    variant="outlined"
                    density="comfortable"
                    menu-icon="mdi-chevron-down"
                    @update:model-value="emit('update:rejectType', String($event))"
                />

                <div v-if="issueDrafts.length > 0" class="admin-rejected-steps">
                    <strong>Marked issue Steps:</strong>
                    <div>
                        <span v-for="draft in issueDrafts" :key="draft.stepIndex">Step {{ draft.stepIndex }}</span>
                    </div>
                </div>

                <label>Details</label>
                <v-textarea
                    :model-value="rejectReason"
                    class="rounded-input"
                    rows="4"
                    counter="2000"
                    hide-details
                    variant="outlined"
                    placeholder="Describe why the tutorial is rejected..."
                    @update:model-value="emit('update:rejectReason', String($event))"
                />
            </div>
            <div class="admin-modal-actions">
                <v-btn class="admin-modal-cancel" variant="flat" @click="emit('update:modelValue', false)">Cancel</v-btn>
                <v-btn class="admin-modal-confirm admin-modal-confirm--error" variant="flat" @click="emit('confirm')">Confirm Reject</v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
