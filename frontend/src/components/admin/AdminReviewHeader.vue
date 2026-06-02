<script setup lang="ts">
defineProps<{
    title: string
    status: { label: string; icon: string; className: string }
    reviewedCount: number
    draftCount: number
    approveDisabled: boolean
}>()

const emit = defineEmits<{
    back: []
    reject: []
    approve: []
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
            <span class="admin-review-count">{{ reviewedCount }} / {{ draftCount }} Step reviewed</span>
        </div>
        <div class="admin-review-top-actions">
            <v-btn class="admin-review-reject-btn" variant="outlined" prepend-icon="mdi-close-circle-outline" @click="emit('reject')">Reject</v-btn>
            <v-btn class="admin-review-approve-btn" variant="flat" prepend-icon="mdi-check" :disabled="approveDisabled" @click="emit('approve')">
                Approve
            </v-btn>
        </div>
    </header>
</template>
