<script setup lang="ts">
defineProps<{
    title: string
    status: { label: string; icon: string; className: string }
    reviewedCount: number
    draftCount: number
    approveDisabled: boolean
    approveDisabledReason?: string
    mode?: 'review' | 'delisted'
    restoreLoading?: boolean
}>()

const emit = defineEmits<{
    back: []
    reject: []
    approve: []
    restore: []
}>()
</script>

<template>
    <header class="admin-review-topbar">
        <div class="admin-review-title-group">
            <v-btn icon="mdi-arrow-left" variant="text" density="comfortable" @click="emit('back')" />
            <div class="admin-review-divider" />
            <h1>{{ title }}</h1>
            <span class="admin-review-status" :class="status.className">
                <v-icon :icon="status.icon" size="16" />
                {{ status.label }}
            </span>
            <span class="admin-review-count">已审核 {{ reviewedCount }} / {{ draftCount }} 步</span>
        </div>
        <div class="admin-review-top-actions">
            <template v-if="mode === 'delisted'">
                <span class="admin-review-status admin-status--delisted">
                    <v-icon icon="mdi-delete-clock-outline" size="16" />
                    已下架
                </span>
                <v-btn class="admin-review-approve-btn" color="primary" variant="flat" prepend-icon="mdi-restore" :loading="restoreLoading" @click="emit('restore')">
                    恢复上架
                </v-btn>
            </template>
            <template v-else>
                <v-btn class="admin-review-reject-btn" variant="outlined" prepend-icon="mdi-close-circle-outline" @click="emit('reject')">驳回</v-btn>
                <v-tooltip :disabled="!approveDisabledReason" :text="approveDisabledReason" location="top">
                    <template #activator="{ props }">
                        <span v-bind="props">
                            <v-btn class="admin-review-approve-btn" variant="flat" prepend-icon="mdi-check" :disabled="approveDisabled" @click="emit('approve')">
                                通过
                            </v-btn>
                        </span>
                    </template>
                </v-tooltip>
            </template>
        </div>
    </header>
</template>
