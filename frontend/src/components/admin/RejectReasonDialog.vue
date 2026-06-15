<script setup lang="ts">
import type { StepAuditDraft } from '@/types/adminReview'
import { formatDisplayStep } from '@/utils/steps'

defineProps<{
    modelValue: boolean
    rejectReason: string
    rejectType: string
    rejectTypes: { title: string; value: string }[]
    issueDrafts: StepAuditDraft[]
    loading?: boolean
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
                    驳回教程
                </h2>
                <v-btn icon="mdi-close" variant="text" density="comfortable" :disabled="loading" @click="emit('update:modelValue', false)" />
            </div>
            <div class="admin-reject-form">
                <label>驳回原因类型</label>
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
                    :disabled="loading"
                    @update:model-value="emit('update:rejectType', String($event))"
                />

                <div v-if="issueDrafts.length > 0" class="admin-rejected-steps">
                    <strong>已标记问题的步骤：</strong>
                    <div>
                        <span v-for="draft in issueDrafts" :key="draft.stepIndex">步骤 {{ formatDisplayStep(draft.stepIndex) }}</span>
                    </div>
                </div>

                <label>详细说明</label>
                <v-textarea
                    :model-value="rejectReason"
                    class="rounded-input"
                    rows="4"
                    counter="2000"
                    hide-details
                    variant="outlined"
                    placeholder="说明该教程未通过审核的原因..."
                    :disabled="loading"
                    @update:model-value="emit('update:rejectReason', String($event))"
                />
            </div>
            <div class="admin-modal-actions">
                <v-btn class="admin-modal-cancel" variant="flat" :disabled="loading" @click="emit('update:modelValue', false)">取消</v-btn>
                <v-btn class="admin-modal-confirm admin-modal-confirm--error" variant="flat" :loading="loading" @click="emit('confirm')">确认驳回</v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
