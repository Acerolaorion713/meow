<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import CanvasPaneRenderer from '@/components/canvas/CanvasPaneRenderer.vue'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import type { CanvasWidgetKey } from '@/types/canvasLayout'

type MobileTabKey = Exclude<CanvasWidgetKey, 'player'>

const props = defineProps<{
    mode?: 'learning' | 'preview'
    readonly?: boolean
    disableProgress?: boolean
    disableInteractions?: boolean
    initialTab?: MobileTabKey
    activePage: number
    commentsOpen: boolean
    tldrMode: boolean
    tutorialHint: string | null
}>()

const emit = defineEmits<{
    updateActivePage: [page: number]
    updateTldrMode: [mode: boolean]
    seekStep: [step: { order: number; timeStartMs: number | null }]
    backToCurrentStep: []
}>()

const tutorialStore = useTutorialPlayerStore()
const activeTab = ref<MobileTabKey>(props.initialTab ?? 'tutorial')

const tabs: { key: MobileTabKey; label: string; shortLabel: string; icon: string }[] = [
    { key: 'tutorial', label: '学习步骤', shortLabel: '步骤', icon: 'mdi-book-open-page-variant-outline' },
    { key: 'info', label: '课程信息', shortLabel: '信息', icon: 'mdi-information-outline' },
    { key: 'notes', label: '学习笔记', shortLabel: '笔记', icon: 'mdi-notebook-edit-outline' },
    { key: 'comments', label: '讨论区', shortLabel: '评论', icon: 'mdi-message-text-outline' },
]

const totalSteps = computed(() => tutorialStore.stepsForPlayer.length)
const currentStepIndex = computed(() => {
    if (totalSteps.value === 0) return 0
    return Math.min(props.activePage, totalSteps.value)
})
const currentStepTitle = computed(
    () => tutorialStore.stepsForPlayer[currentStepIndex.value - 1]?.title ?? tutorialStore.manifest?.title ?? '当前教程',
)
const stepSummary = computed(() => {
    if (totalSteps.value <= 0) return '跟随视频阅读教程内容'
    return `当前第 ${String(currentStepIndex.value)} / ${String(totalSteps.value)} 步`
})

function openComments(): void {
    activeTab.value = 'comments'
}

function handleCommentsEvent(): void {
    openComments()
}

watch(
    () => props.initialTab,
    (next) => {
        if (next) {
            activeTab.value = next
        }
    },
)

onMounted(() => {
    window.addEventListener('meow:canvas-open-comments', handleCommentsEvent)
    window.addEventListener('meow:canvas-toggle-comments', handleCommentsEvent)
})

onBeforeUnmount(() => {
    window.removeEventListener('meow:canvas-open-comments', handleCommentsEvent)
    window.removeEventListener('meow:canvas-toggle-comments', handleCommentsEvent)
})
</script>

<template>
    <main class="canvas-mobile">
        <section class="canvas-mobile__player-card">
            <div class="canvas-mobile__player-shell">
                <CanvasPaneRenderer
                    pane="player"
                    :mode="mode"
                    :readonly="readonly"
                    :disable-progress="disableProgress"
                    :disable-interactions="disableInteractions"
                    :active-page="activePage"
                    active-pane="player"
                    :comments-open="commentsOpen"
                    :tldr-mode="tldrMode"
                    :tutorial-hint="tutorialHint"
                    @update:active-page="emit('updateActivePage', $event)"
                    @update:tldr-mode="emit('updateTldrMode', $event)"
                    @seek-step="emit('seekStep', $event)"
                    @back-to-current-step="emit('backToCurrentStep')"
                />
            </div>
        </section>

        <section class="canvas-mobile__hero">
            <p class="canvas-mobile__eyebrow">{{ stepSummary }}</p>
            <h1 class="canvas-mobile__title">{{ currentStepTitle }}</h1>
            <p class="canvas-mobile__helper">先看视频，再切到步骤、笔记或评论继续学习。</p>
        </section>

        <nav class="canvas-mobile__tabs" aria-label="教程工作区导航">
            <button
                v-for="tab in tabs"
                :key="tab.key"
                class="canvas-mobile__tab"
                :class="{ 'canvas-mobile__tab--active': activeTab === tab.key }"
                type="button"
                @click="activeTab = tab.key"
            >
                <v-icon :icon="tab.icon" size="18" />
                <span>{{ tab.shortLabel }}</span>
            </button>
        </nav>

        <section class="canvas-mobile__panel">
            <header class="canvas-mobile__panel-header">
                <div>
                    <p class="canvas-mobile__panel-kicker">Workspace</p>
                    <h2>{{ tabs.find((tab) => tab.key === activeTab)?.label }}</h2>
                </div>
                <span v-if="activeTab === 'tutorial' && totalSteps > 0" class="canvas-mobile__badge">
                    {{ currentStepIndex }} / {{ totalSteps }}
                </span>
            </header>

            <div class="canvas-mobile__panel-body">
                <CanvasPaneRenderer
                    :pane="activeTab"
                    :mode="mode"
                    :readonly="readonly"
                    :disable-progress="disableProgress"
                    :disable-interactions="disableInteractions"
                    :active-page="activePage"
                    :active-pane="activeTab"
                    :comments-open="commentsOpen"
                    :tldr-mode="tldrMode"
                    :tutorial-hint="tutorialHint"
                    @update:active-page="emit('updateActivePage', $event)"
                    @update:tldr-mode="emit('updateTldrMode', $event)"
                    @seek-step="emit('seekStep', $event)"
                    @back-to-current-step="emit('backToCurrentStep')"
                />
            </div>
        </section>
    </main>
</template>

<style scoped>
.canvas-mobile {
    display: flex;
    min-height: 100%;
    flex-direction: column;
    gap: 14px;
    padding: 10px 10px 18px;
    overflow-y: auto;
    background:
        linear-gradient(180deg, rgba(var(--v-theme-primary), 0.04), transparent 180px),
        rgb(var(--v-theme-background));
    scrollbar-width: none;
}

.canvas-mobile::-webkit-scrollbar {
    display: none;
}

.canvas-mobile__player-card,
.canvas-mobile__hero,
.canvas-mobile__panel {
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 20px;
    background: rgb(var(--v-theme-surface));
    box-shadow: none;
}

.canvas-mobile__player-card {
    overflow: hidden;
}

.canvas-mobile__player-shell {
    min-height: 220px;
    aspect-ratio: 16 / 10;
    background: #000;
}

.canvas-mobile__player-shell :deep(.video-player-pane),
.canvas-mobile__player-shell :deep(.video-player-pane__player),
.canvas-mobile__player-shell :deep(.plyr-player) {
    height: 100%;
}

.canvas-mobile__hero {
    padding: 16px 16px 14px;
}

.canvas-mobile__eyebrow,
.canvas-mobile__panel-kicker {
    margin: 0 0 6px;
    color: rgba(var(--v-theme-on-surface), 0.54);
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
}

.canvas-mobile__title {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 1.25rem;
    font-weight: 700;
    line-height: 1.35;
}

.canvas-mobile__helper {
    margin: 10px 0 0;
    color: rgba(var(--v-theme-on-surface), 0.7);
    font-size: 0.92rem;
    line-height: 1.5;
}

.canvas-mobile__tabs {
    position: sticky;
    top: 8px;
    z-index: 4;
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 8px;
    padding: 8px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 18px;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 92%, rgb(var(--v-theme-background)));
    backdrop-filter: blur(12px);
}

.canvas-mobile__tab {
    display: inline-flex;
    min-width: 0;
    min-height: 44px;
    align-items: center;
    justify-content: center;
    gap: 6px;
    border: 0;
    border-radius: 14px;
    background: transparent;
    color: rgba(var(--v-theme-on-surface), 0.7);
    cursor: pointer;
    font-size: 0.84rem;
    font-weight: 600;
    padding: 0 8px;
    transition: background-color 0.18s ease, color 0.18s ease;
}

.canvas-mobile__tab--active {
    background: rgb(var(--v-theme-secondary-container));
    color: rgb(var(--v-theme-on-secondary-container));
}

.canvas-mobile__panel {
    display: flex;
    min-height: 0;
    flex: 1;
    flex-direction: column;
    overflow: hidden;
}

.canvas-mobile__panel-header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
    padding: 14px 16px 12px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.08);
}

.canvas-mobile__panel-header h2 {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 1rem;
    font-weight: 700;
    line-height: 1.35;
}

.canvas-mobile__badge {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-width: 58px;
    height: 30px;
    border-radius: 999px;
    background: rgba(var(--v-theme-primary), 0.12);
    color: rgb(var(--v-theme-primary));
    font-size: 0.82rem;
    font-weight: 700;
    padding: 0 10px;
}

.canvas-mobile__panel-body {
    min-height: 0;
    flex: 1;
}

.canvas-mobile__panel-body :deep(.canvas-pane-tutorial),
.canvas-mobile__panel-body :deep(.canvas-info),
.canvas-mobile__panel-body :deep(.canvas-comments),
.canvas-mobile__panel-body :deep(.canvas-notes) {
    height: 100%;
}

.canvas-mobile__panel-body :deep(.canvas-tutorial) {
    padding: 18px 18px 14px;
}

.canvas-mobile__panel-body :deep(.canvas-tutorial__header) {
    gap: 12px;
    margin-bottom: 16px;
}

.canvas-mobile__panel-body :deep(.canvas-tutorial__header h3) {
    font-size: 1rem;
    line-height: 1.45;
}

.canvas-mobile__panel-body :deep(.canvas-tutorial__body) {
    padding: 10px 2px 6px;
    font-size: 0.98rem;
    line-height: 1.8;
}

.canvas-mobile__panel-body :deep(.canvas-tutorial__footer) {
    margin-top: 12px;
    padding-top: 12px;
}

.canvas-mobile__panel-body :deep(.canvas-info),
.canvas-mobile__panel-body :deep(.canvas-comments),
.canvas-mobile__panel-body :deep(.canvas-notes) {
    padding: 16px;
}

.canvas-mobile__panel-body :deep(.canvas-comments__input-row) {
    position: sticky;
    bottom: 0;
    background: rgb(var(--v-theme-surface));
}

@media (max-width: 420px) {
    .canvas-mobile {
        gap: 12px;
        padding-inline: 8px;
    }

    .canvas-mobile__tab span {
        font-size: 0.78rem;
    }

    .canvas-mobile__title {
        font-size: 1.12rem;
    }
}
</style>
