<script setup lang="ts">
import type { HomeTutorialSort } from '@/types/home'
import type { HomeViewMode } from '@/composables/home'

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
    top: calc(var(--v-layout-top, 0px) + 8px);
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
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    background: rgb(var(--v-theme-surface-container-low));
    box-shadow: none;
    pointer-events: auto;
}

.feed-sort-pills {
    display: flex;
    gap: 6px;
    overflow-x: auto;
    max-width: min(100%, 420px);
    padding: 6px;
    border-radius: 24px;
}

.feed-sort-pill {
    min-width: 64px;
    height: 36px !important;
    border-radius: 18px !important;
    color: rgb(var(--v-theme-on-surface-variant)) !important;
    font-size: 0.84rem;
    font-weight: 500;
    text-transform: none;
    transition:
        background 0.18s ease,
        color 0.18s ease;
}

.feed-sort-pill:hover,
.feed-view-toggle :deep(.v-btn:hover) {
    background: rgba(var(--v-theme-on-surface), var(--meow-state-hover-opacity)) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
}

.feed-sort-pill--active {
    background: rgb(var(--v-theme-secondary-container)) !important;
    color: rgb(var(--v-theme-on-secondary-container)) !important;
    box-shadow: none !important;
}

.feed-view-toggle {
    overflow: hidden;
    padding: 4px;
    border-radius: 20px !important;
}

.feed-view-toggle :deep(.v-btn) {
    border-radius: 16px !important;
    text-transform: none;
    font-weight: 500;
    color: rgb(var(--v-theme-on-surface-variant));
    padding-inline: 10px;
    min-height: 32px;
}

.feed-view-toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-secondary-container));
    color: rgb(var(--v-theme-on-secondary-container));
    box-shadow: none;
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
