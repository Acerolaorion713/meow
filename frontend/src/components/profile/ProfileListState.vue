<script setup lang="ts">
defineProps<{
    loading: boolean
    error: string | null
    empty: boolean
    emptyIcon: string
    emptyTitle: string
    emptyText?: string
    page?: number
    pageCount?: number
    skeletonType?: string
    span?: boolean
    errorType?: 'error' | 'warning'
}>()

const emit = defineEmits<{
    retry: []
    updatePage: [page: number]
}>()
</script>

<template>
    <template v-if="error">
        <v-alert :type="errorType ?? 'error'" variant="tonal" :class="{ 'profile-grid-span': span }">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ error }}</span>
                <v-btn variant="text" :color="errorType ?? 'error'" @click="emit('retry')">重试</v-btn>
            </div>
        </v-alert>
    </template>

    <template v-else-if="loading">
        <v-skeleton-loader :class="{ 'profile-grid-span': span }" :type="skeletonType ?? 'list-item-avatar-three-line@3'" />
    </template>

    <template v-else-if="empty">
        <v-card class="profile-empty-state pa-10" :class="{ 'profile-grid-span': span }" variant="flat">
            <v-icon :icon="emptyIcon" size="42" />
            <h3>{{ emptyTitle }}</h3>
            <p v-if="emptyText">{{ emptyText }}</p>
        </v-card>
    </template>

    <template v-else>
        <slot />
    </template>

    <div v-if="!loading && !error && !empty && (pageCount ?? 1) > 1" class="profile-list-pagination" :class="{ 'profile-grid-span': span }">
        <v-pagination
            :model-value="page ?? 1"
            :length="pageCount"
            rounded="circle"
            @update:model-value="emit('updatePage', $event)"
        />
    </div>
</template>
