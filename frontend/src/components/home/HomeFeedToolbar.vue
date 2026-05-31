<script setup lang="ts">
import type { HomeViewMode } from '@/composables/home/useHomeFeed'

defineProps<{
    tags: string[]
    activeCategory: string
    viewMode: HomeViewMode
}>()

const emit = defineEmits<{
    'update:activeCategory': [value: string]
    'update:viewMode': [value: HomeViewMode]
}>()
</script>

<template>
    <div class="feed-toolbar">
        <div class="feed-toolbar-row">
            <div>
                <div class="text-h6 meow-heading">Your Feed</div>
            </div>
            <v-btn-toggle
                :model-value="viewMode"
                mandatory
                class="view-toggle"
                @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
            >
                <v-btn value="card" size="x-small" prepend-icon="mdi-view-grid-outline">Card</v-btn>
                <v-btn value="compact" size="x-small" prepend-icon="mdi-format-list-bulleted">
                    Compact
                </v-btn>
            </v-btn-toggle>
        </div>

        <v-chip-group
            :model-value="activeCategory"
            class="home-chip-group"
            mandatory
            @update:model-value="emit('update:activeCategory', String($event))"
        >
            <v-chip
                v-for="tag in tags"
                :key="tag"
                :value="tag"
                :color="activeCategory === tag ? 'primary' : 'primary'"
                :variant="activeCategory === tag ? 'flat' : 'outlined'"
                class="mr-2 px-4 shadow-sm chip-interactive"
                :class="{
                    'text-white elevation-2': activeCategory === tag,
                    'text-on-surface': activeCategory !== tag,
                }"
            >
                {{ tag }}
            </v-chip>
        </v-chip-group>
    </div>
</template>

<style scoped>
.feed-toolbar {
    position: sticky;
    top: 0;
    z-index: 2;
    background: color-mix(in srgb, rgb(var(--v-theme-background)) 90%, transparent);
    backdrop-filter: blur(12px) saturate(140%);
    -webkit-backdrop-filter: blur(12px) saturate(140%);
    padding: 8px 0 12px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
}

.feed-toolbar-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-bottom: 12px;
}

.chip-interactive {
    transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1) !important;
    border-color: rgba(var(--v-border-color), 0.1) !important;
}

.chip-interactive:hover {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05) !important;
    background-color: var(--v-theme-surface-variant) !important;
}

.chip-interactive.v-chip--selected:hover {
    background-color: rgb(var(--v-theme-primary)) !important;
}

.chip-interactive:active {
    transform: translateY(0);
}

.view-toggle {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 12px;
    overflow: hidden;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 94%, transparent);
    box-shadow: 0 6px 12px rgba(15, 23, 42, 0.03);
}

.view-toggle :deep(.v-btn) {
    text-transform: none;
    font-weight: 600;
    color: rgba(var(--v-theme-on-surface), 0.7);
    padding-inline: 10px;
    min-height: 28px;
}

.view-toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-surface));
    color: rgb(var(--v-theme-on-surface));
    box-shadow: 0 3px 8px rgba(15, 23, 42, 0.05);
}

@media (max-width: 900px) {
    .feed-toolbar {
        position: static;
    }
}
</style>
