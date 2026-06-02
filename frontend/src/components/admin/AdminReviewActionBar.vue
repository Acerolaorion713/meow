<script setup lang="ts">
defineProps<{
    modelValue: boolean
    approvalIsClean: boolean
    unreviewedCount: number
    hasStructureWarning: boolean
}>()

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    confirm: []
}>()
</script>

<template>
    <v-dialog :model-value="modelValue" max-width="430" scrim="rgba(0, 0, 0, 0.42)" @update:model-value="emit('update:modelValue', $event)">
        <v-card class="admin-review-modal admin-approve-modal" :class="{ 'admin-approve-modal--clean': approvalIsClean }" variant="flat">
            <div class="admin-approve-icon">
                <v-icon icon="mdi-check-circle-outline" size="34" />
            </div>
            <h2>Confirm approve?</h2>
            <p>This tutorial will be published after approval.</p>
            <div v-if="unreviewedCount > 0" class="admin-modal-warning">
                <v-icon icon="mdi-alert-outline" size="20" />
                <span>{{ unreviewedCount }} Steps are still unreviewed. Continue?</span>
            </div>
            <div v-else-if="hasStructureWarning" class="admin-modal-warning">
                <v-icon icon="mdi-alert-outline" size="20" />
                <span>Structure warnings exist. Continue?</span>
            </div>
            <div class="admin-modal-actions">
                <v-btn class="admin-modal-cancel" variant="flat" @click="emit('update:modelValue', false)">Cancel</v-btn>
                <v-btn class="admin-modal-confirm admin-modal-confirm--success" variant="flat" @click="emit('confirm')">Confirm Approve</v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
