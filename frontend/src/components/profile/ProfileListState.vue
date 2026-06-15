<script setup lang="ts">
import { computed } from 'vue'
import AppPagination from '@/components/common/AppPagination.vue'

const props = defineProps<{
    loading: boolean
    error: string | null
    empty: boolean
    emptyIcon: string
    emptyTitle: string
    emptyText?: string
    page?: number
    total?: number
    size?: number
    hasNext?: boolean
    skeletonType?: string
    span?: boolean
    errorType?: 'error' | 'warning'
}>()

const emit = defineEmits<{
    retry: []
    updatePage: [page: number]
}>()

const effectiveSize = computed(() => Math.max(1, props.size ?? 1))
const effectivePage = computed(() => Math.max(1, props.page ?? 1))
const effectiveTotal = computed(() => {
    const declaredTotal = Math.max(0, props.total ?? 0)
    const minimumTotal = (effectivePage.value - 1) * effectiveSize.value + (props.hasNext ? effectiveSize.value + 1 : 1)
    return Math.max(declaredTotal, minimumTotal)
})
const showPagination = computed(() => !props.loading && !props.error && !props.empty && effectiveTotal.value > effectiveSize.value)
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

    <div v-if="showPagination" class="profile-list-pagination" :class="{ 'profile-grid-span': span }">
        <AppPagination
            :page="effectivePage"
            :total="effectiveTotal"
            :size="effectiveSize"
            :disabled="loading"
            aria-label="个人中心列表分页"
            @update:page="emit('updatePage', $event)"
        />
    </div>
</template>
