<script setup lang="ts">
import { ref } from 'vue'
import { useDisplay } from 'vuetify'
import type { HomeTutorialSort } from '@/types/home'
import type { HomeViewMode } from '@/composables/home'

const { smAndDown } = useDisplay()
const mobilePanelOpen = ref(false)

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
    <div class="feed-toolbar" :class="{ 'feed-toolbar--mobile': smAndDown }">
        <template v-if="!smAndDown">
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
        </template>

        <template v-else>
            <div class="feed-toolbar-mobile-summary">
                <div>
                    <p class="feed-toolbar-mobile-kicker">首页推荐</p>
                    <p class="feed-toolbar-mobile-copy">排序 {{ sortOptions.find((option) => option.value === activeSort)?.label }} · {{ viewMode === 'card' ? '卡片浏览' : '紧凑浏览' }}</p>
                </div>
                <v-btn
                    color="primary"
                    variant="tonal"
                    rounded="xl"
                    prepend-icon="mdi-tune-variant"
                    @click="mobilePanelOpen = true"
                >
                    筛选与视图
                </v-btn>
            </div>
        </template>
    </div>

    <v-dialog
        v-if="smAndDown"
        v-model="mobilePanelOpen"
        max-width="420"
        scrim="rgba(0, 0, 0, 0.32)"
    >
        <div class="feed-toolbar-panel">
            <div class="feed-toolbar-panel__header">
                <div>
                    <p class="feed-toolbar-panel__kicker">Feed Controls</p>
                    <h3>筛选与视图</h3>
                </div>
                <v-btn icon="mdi-close" variant="text" @click="mobilePanelOpen = false" />
            </div>

            <div class="feed-toolbar-panel__group">
                <p class="feed-toolbar-panel__label">排序方式</p>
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
            </div>

            <div class="feed-toolbar-panel__group">
                <p class="feed-toolbar-panel__label">浏览方式</p>
                <v-btn-toggle
                    :model-value="viewMode"
                    mandatory
                    class="feed-view-toggle"
                    @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
                >
                    <v-btn value="card" size="small" prepend-icon="mdi-view-grid-outline">卡片</v-btn>
                    <v-btn value="compact" size="small" prepend-icon="mdi-format-list-bulleted">紧凑</v-btn>
                </v-btn-toggle>
            </div>

            <p class="feed-toolbar-panel__hint">先浏览内容，需要时再切换排序和视图，首屏会更聚焦。</p>
        </div>
    </v-dialog>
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
    padding: 4px 0;
    background: rgb(var(--v-theme-background));
}

.feed-toolbar--mobile {
    padding: 0;
}

.feed-toolbar-mobile-summary {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    width: 100%;
    padding: 10px 14px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 20px;
    background: rgb(var(--v-theme-surface-container-low));
}

.feed-toolbar-mobile-kicker,
.feed-toolbar-panel__kicker,
.feed-toolbar-panel__label {
    margin: 0 0 4px;
    color: rgba(var(--v-theme-on-surface), 0.5);
    font-size: 0.74rem;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
}

.feed-toolbar-mobile-copy {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.86rem;
    line-height: 1.45;
}

.feed-sort-pills,
.feed-view-toggle {
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    background: rgb(var(--v-theme-surface-container-low));
    box-shadow: none;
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

.feed-toolbar-panel {
    padding: 20px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 28px;
    background: rgb(var(--v-theme-surface));
}

.feed-toolbar-panel__header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 16px;
    margin-bottom: 20px;
}

.feed-toolbar-panel__header h3 {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 1.2rem;
    line-height: 1.3;
}

.feed-toolbar-panel__group + .feed-toolbar-panel__group {
    margin-top: 18px;
}

.feed-toolbar-panel__hint {
    margin: 18px 0 0;
    color: rgba(var(--v-theme-on-surface), 0.66);
    font-size: 0.84rem;
    line-height: 1.5;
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

    .feed-sort-pills {
        flex-wrap: wrap;
    }

    .feed-view-toggle {
        width: 100%;
    }

    .feed-view-toggle :deep(.v-btn) {
        flex: 1 1 0;
    }
}
</style>
