<script setup lang="ts">
import type { HomeViewMode } from '@/composables/home/useHomeFeed'

defineProps<{
    viewMode: HomeViewMode
}>()

const emit = defineEmits<{
    'update:viewMode': [value: HomeViewMode]
}>()
</script>

<template>
    <div class="community-feed-header">
        <h1 class="text-h6 meow-heading">教程</h1>
    </div>
    <div class="community-feed-toolbar">
        <v-btn-toggle
            :model-value="viewMode"
            mandatory
            class="community-view-toggle"
            @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
        >
            <v-btn value="card" size="small" prepend-icon="mdi-view-grid-outline">卡片</v-btn>
            <v-btn value="compact" size="small" prepend-icon="mdi-format-list-bulleted">
                紧凑
            </v-btn>
        </v-btn-toggle>
    </div>
</template>

<style scoped>
.community-feed-header {
    margin: 0 0 12px;
}

.community-feed-header h1 {
    margin: 0;
    line-height: 1.15;
}

.community-feed-toolbar {
    position: sticky;
    top: 0;
    z-index: 12;
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 16px;
    margin-bottom: 12px;
    padding: 8px 0;
    pointer-events: none;
}

.community-view-toggle {
    overflow: hidden;
    padding: 4px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.07);
    border-radius: 16px !important;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 92%, transparent);
    box-shadow: 0 6px 16px rgba(15, 23, 42, 0.045);
    backdrop-filter: blur(16px);
    pointer-events: auto;
}

.community-view-toggle :deep(.v-btn) {
    min-height: 32px;
    padding-inline: 10px;
    border-radius: 12px !important;
    color: rgba(var(--v-theme-on-surface), 0.7);
    font-weight: 800;
    text-transform: none;
}

.community-view-toggle :deep(.v-btn:hover) {
    transform: translateY(-1px);
    background: rgba(var(--v-theme-on-surface), 0.06);
    color: rgb(var(--v-theme-on-surface));
}

.community-view-toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-on-surface));
    color: rgb(var(--v-theme-surface));
    box-shadow: 0 6px 14px rgba(15, 23, 42, 0.12);
}
</style>
