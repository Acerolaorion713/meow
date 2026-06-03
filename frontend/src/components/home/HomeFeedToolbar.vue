<script setup lang="ts">
import type { HomeTutorialSort } from '@/types/home'
import type { HomeViewMode } from '@/composables/home/useHomeFeed'

defineProps<{
    sortOptions: { label: string; value: HomeTutorialSort }[]
    activeSort: HomeTutorialSort
    viewMode: HomeViewMode
}>()

const emit = defineEmits<{
    'update:activeSort': [value: HomeTutorialSort]
    'update:viewMode': [value: HomeViewMode]
}>()
</script>

<template>
    <div class="feed-toolbar">
        <div class="feed-sort-pills">
            <v-btn
                v-for="option in sortOptions"
                :key="option.value"
                class="feed-sort-pill"
                :class="{ 'feed-sort-pill--active': activeSort === option.value }"
                :variant="activeSort === option.value ? 'flat' : 'text'"
                @click="emit('update:activeSort', option.value)"
            >
                {{ option.label }}
            </v-btn>
        </div>

        <v-btn-toggle
            :model-value="viewMode"
            mandatory
            class="feed-view-toggle"
            @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
        >
            <v-btn value="card" size="x-small" prepend-icon="mdi-view-grid-outline">卡片</v-btn>
            <v-btn value="compact" size="x-small" prepend-icon="mdi-format-list-bulleted">
                紧凑
            </v-btn>
        </v-btn-toggle>
    </div>
</template>

<style scoped>
.feed-toolbar {
    position: sticky;
    top: 0;
    z-index: 12;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    padding: 8px 0;
    pointer-events: none;
}

.feed-sort-pills,
.feed-view-toggle {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 94%, transparent);
    box-shadow:
        0 1px 2px rgba(15, 23, 42, 0.035),
        0 8px 18px rgba(15, 23, 42, 0.035);
    backdrop-filter: blur(16px);
    pointer-events: auto;
}

.feed-sort-pills {
    display: flex;
    gap: 6px;
    overflow-x: auto;
    max-width: min(100%, 420px);
    padding: 6px;
    border-radius: 999px;
}

.feed-sort-pill {
    min-width: 64px;
    height: 36px !important;
    border-radius: 999px !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    font-size: 0.84rem;
    font-weight: 800;
    text-transform: none;
    transition:
        background 0.18s ease,
        color 0.18s ease,
        transform 0.18s ease;
}

.feed-sort-pill:hover,
.feed-view-toggle :deep(.v-btn:hover) {
    transform: translateY(-1px);
    background: rgba(var(--v-theme-on-surface), 0.06) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
}

.feed-sort-pill--active {
    background: rgb(var(--v-theme-on-surface)) !important;
    color: rgb(var(--v-theme-surface)) !important;
    box-shadow: 0 8px 16px rgba(15, 23, 42, 0.14) !important;
}

.feed-view-toggle {
    overflow: hidden;
    padding: 4px;
    border-radius: 16px !important;
}

.feed-view-toggle :deep(.v-btn) {
    border-radius: 12px !important;
    text-transform: none;
    font-weight: 800;
    color: rgba(var(--v-theme-on-surface), 0.66);
    padding-inline: 10px;
    min-height: 32px;
}

.feed-view-toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-on-surface));
    color: rgb(var(--v-theme-surface));
    box-shadow: 0 6px 14px rgba(15, 23, 42, 0.12);
}

@media (max-width: 900px) {
    .feed-toolbar {
        align-items: stretch;
        flex-direction: column;
    }

    .feed-view-toggle,
    .feed-sort-pills {
        max-width: 100%;
    }
}
</style>
