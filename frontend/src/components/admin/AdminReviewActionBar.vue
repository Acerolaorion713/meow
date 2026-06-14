<script setup lang="ts">
defineProps<{
    modelValue: boolean
    approvalIsClean: boolean
    unreviewedCount: number
    hasStructureWarning: boolean
    issueCount: number
    loading?: boolean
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
            <h2>确认通过审核？</h2>
            <p>通过后该教程将发布给学习者。</p>
            <div v-if="unreviewedCount > 0" class="admin-modal-warning">
                <v-icon icon="mdi-alert-outline" size="20" />
                <span>还有 {{ unreviewedCount }} 个步骤未审核，请先完成审核。</span>
            </div>
            <div v-else-if="issueCount > 0" class="admin-modal-warning">
                <v-icon icon="mdi-alert-outline" size="20" />
                <span>当前还有 {{ issueCount }} 个步骤被标记为有问题，请先处理。</span>
            </div>
            <div v-else-if="hasStructureWarning" class="admin-modal-warning">
                <v-icon icon="mdi-alert-outline" size="20" />
                <span>当前仍存在结构警告，请先确认是否需要修复。</span>
            </div>
            <div class="admin-modal-actions">
                <v-btn class="admin-modal-cancel" variant="flat" :disabled="loading" @click="emit('update:modelValue', false)">取消</v-btn>
                <v-btn class="admin-modal-confirm admin-modal-confirm--success" variant="flat" :loading="loading" @click="emit('confirm')">确认通过</v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
