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
    <div class="community-feed-toolbar">
        <h1 class="text-h6 meow-heading">Posts</h1>
        <v-btn-toggle
            :model-value="viewMode"
            mandatory
            class="view-toggle"
            @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
        >
            <v-btn value="card" size="small" prepend-icon="mdi-view-grid-outline">Card</v-btn>
            <v-btn value="compact" size="small" prepend-icon="mdi-format-list-bulleted">
                Compact
            </v-btn>
        </v-btn-toggle>
    </div>
</template>

<style scoped>
.community-feed-toolbar {
    position: sticky;
    top: 0;
    z-index: 2;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-bottom: 18px;
    padding: 4px 0 6px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.07);
    background: color-mix(in srgb, rgb(var(--v-theme-background)) 94%, transparent);
    backdrop-filter: blur(12px) saturate(140%);
}

.community-feed-toolbar h1 {
    margin: 0;
    line-height: 1.15;
}

.view-toggle {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 12px;
    overflow: hidden;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 94%, transparent);
    box-shadow: 0 6px 12px rgba(15, 23, 42, 0.03);
}

.view-toggle :deep(.v-btn) {
    min-height: 28px;
    padding-inline: 10px;
    color: rgba(var(--v-theme-on-surface), 0.7);
    font-weight: 600;
    text-transform: none;
}

.view-toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-surface));
    color: rgb(var(--v-theme-on-surface));
    box-shadow: 0 3px 8px rgba(15, 23, 42, 0.05);
}
</style>
