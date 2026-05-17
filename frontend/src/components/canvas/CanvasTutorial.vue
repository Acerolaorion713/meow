<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { parseDSL, TutorialCompileError } from '@/utils/compiler'
import { timestampToMilliseconds } from '@/utils/compiler/parser'
import { useCopyCode } from 'markdown-it-copy-code'

interface RenderedStep {
    order: number
    title: string
    htmlContent: string
    briefHtmlContent: string | null
    metaRaw: string
    timeStartMs: number
    timeEndMs: number
}

const props = defineProps<{
    source: string
    currentTime: number
    isPlaying: boolean
    activePage: number
    tldrMode: boolean
}>()

const emit = defineEmits<{
    'update:activePage': [page: number]
    'update:tldrMode': [val: boolean]
    seek: [time: number]
    play: []
}>()

const rootRef = ref<HTMLElement | null>(null)
const renderedSteps = ref<RenderedStep[]>([])
const compileError = ref<TutorialCompileError | null>(null)
const activePara = ref<number | null>(null)
const pendingScrollPara = ref<number | undefined>(undefined)
let manualHighlightTimer: ReturnType<typeof setTimeout> | null = null
const manualHighlight = ref(false)

function setManualHighlight(): void {
    manualHighlight.value = true
    if (manualHighlightTimer) clearTimeout(manualHighlightTimer)
    manualHighlightTimer = setTimeout(() => {
        manualHighlight.value = false
        pendingScrollPara.value = undefined
    }, 5000)
}

function goToPage(page: number): void {
    emit('update:activePage', page)
    emit('update:tldrMode', false)
}

function goToPreviousPage(): void {
    goToPage(props.activePage - 1)
}

function goToNextPage(): void {
    goToPage(props.activePage + 1)
}

function parseTimeFromMetaRaw(metaRaw: string): {
    timeStartMs: number
    timeEndMs: number
    paraTimeRanges: { startMs: number; endMs: number }[]
} {
    const lines = metaRaw.split(/\r?\n/)
    let timeStartMs = 0
    let timeEndMs = 0
    const paraTimeRanges: { startMs: number; endMs: number }[] = []

    for (const line of lines) {
        const trimmed = line.trim()
        // Overall time range: 00:00:00.000 - 00:00:18.000
        const rangeMatch = /^(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})$/.exec(
            trimmed,
        )
        if (rangeMatch) {
            const start = rangeMatch[1]
            const end = rangeMatch[2]
            if (!start || !end) continue
            timeStartMs = timestampToMilliseconds(start)
            timeEndMs = timestampToMilliseconds(end)
            continue
        }
        // Paragraph time range: [[00:00:03.000 - 00:00:06.000]]
        const bracketMatch =
            /\[\[(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})\]\](?:\s*\([^)]*\))?/.exec(
                trimmed,
            )
        if (bracketMatch) {
            const start = bracketMatch[1]
            const end = bracketMatch[2]
            if (!start || !end) continue
            paraTimeRanges.push({
                startMs: timestampToMilliseconds(start),
                endMs: timestampToMilliseconds(end),
            })
        }
    }

    return { timeStartMs, timeEndMs, paraTimeRanges }
}

const currentStepData = computed<RenderedStep | null>(() => {
    if (renderedSteps.value.length === 0) return null
    return renderedSteps.value.find((s) => s.order === props.activePage) ?? renderedSteps.value[0] ?? null
})

const currentStepParaRanges = computed(() => {
    if (!currentStepData.value) return []
    const { paraTimeRanges } = parseTimeFromMetaRaw(currentStepData.value.metaRaw)
    return paraTimeRanges
})

// Compute paragraphs with time ranges from HTML - match data-para attributes to time ranges
const paraTimeMap = computed(() => {
    const ranges = currentStepParaRanges.value
    const map = new Map<number, { startMs: number; endMs: number }>()
    ranges.forEach((r, i) => {
        map.set(i + 1, r)
    })
    return map
})

function findActiveParagraph(timeMs: number): number | null {
    const map = paraTimeMap.value
    for (const [paraIndex, range] of map) {
        if (timeMs >= range.startMs && timeMs < range.endMs) {
            return paraIndex
        }
    }
    return null
}

function applyHighlight(scrollToPara?: number): void {
    const container = rootRef.value?.querySelector<HTMLElement>('.tutorial-body')
    if (!container) return

    container.querySelectorAll('[data-para]').forEach((el) => {
        el.classList.remove('tutorial-para--active')
    })

    if (activePara.value === null) return

    if (activePara.value === -1) {
        // Highlight ALL paragraphs
        container.querySelectorAll('[data-para]').forEach((el) => {
            el.classList.add('tutorial-para--active')
        })
        return
    }

    const target = container.querySelector<HTMLElement>(`[data-para="${String(activePara.value)}"]`)
    if (target) {
        target.classList.add('tutorial-para--active')
        // Scroll target paragraph into view
        const scrollPara = scrollToPara ?? activePara.value
        const scrollEl = container.querySelector<HTMLElement>(`[data-para="${String(scrollPara)}"]`)
        if (scrollEl) {
            scrollEl.scrollIntoView({ behavior: 'smooth', block: 'center' })
        }
    }
}

// Parse source and compile
watch(
    () => props.source,
    (source) => {
        try {
            const nodes = parseDSL(source)
            renderedSteps.value = nodes.map((node, index) => {
                const { timeStartMs, timeEndMs } = parseTimeFromMetaRaw(
                    node.metaRaw,
                )
                return {
                    order: index + 1,
                    title: node.title,
                    htmlContent: node.htmlContent,
                    briefHtmlContent: node.briefHtmlContent,
                    metaRaw: node.metaRaw,
                    timeStartMs,
                    timeEndMs,
                }
            })
            compileError.value = null
            activePara.value = null

            if (renderedSteps.value.length === 0) {
                emit('update:activePage', 1)
            }
        } catch (error: unknown) {
            renderedSteps.value = []
            if (error instanceof TutorialCompileError) {
                compileError.value = error
            } else {
                compileError.value = new TutorialCompileError(
                    error instanceof Error ? error.message : 'Unknown compile error.',
                    0,
                )
            }
        }
    },
    { immediate: true },
)

// Auto-highlight paragraph based on video time
watch(
    () => props.currentTime,
    (timeSec) => {
        const timeMs = timeSec * 1000
        // Check if we need to switch pages
        for (const step of renderedSteps.value) {
            if (timeMs >= step.timeStartMs && timeMs < step.timeEndMs) {
                if (step.order !== props.activePage) {
                    emit('update:activePage', step.order)
                    emit('update:tldrMode', false)
                }
                break
            }
        }

        // Find active paragraph (skip if manual highlight active)
        if (!manualHighlight.value) {
            const para = findActiveParagraph(timeMs)
            if (para !== activePara.value) {
                activePara.value = para
                void nextTick(() => {
                    applyHighlight()
                })
            }
        }
    },
)

// When step content DOM changes (cross-page nav), apply pending highlight
watch(currentStepData, () => {
    if (manualHighlight.value && activePara.value !== null) {
        void nextTick(() => {
            applyHighlight(pendingScrollPara.value)
        })
        pendingScrollPara.value = undefined
    }
})

function onDelegatedClick(event: MouseEvent): void {
    const target = event.target as HTMLElement | null
    const anchor = target?.closest('a[href]') as HTMLAnchorElement | null
    if (!anchor) return

    const href = anchor.getAttribute('href') ?? ''
    if (!href.startsWith('action://')) return

    let url: URL
    try {
        url = new URL(href)
    } catch {
        return
    }

    if (!['highlight', 'highlight-page', 'highlight-para'].includes(url.hostname)) return

    const stepRaw = url.searchParams.get('step')
    const stepNumber = stepRaw ? Number.parseInt(stepRaw, 10) : Number.NaN
    if (Number.isNaN(stepNumber)) return

    const paraRaw = url.searchParams.get('para')
    const paraNumber = paraRaw ? Number.parseInt(paraRaw, 10) : Number.NaN

    event.preventDefault()

    if (url.hostname === 'highlight-page' || url.hostname === 'highlight') {
        if (stepNumber >= 1 && stepNumber <= renderedSteps.value.length) {
            const samePage = stepNumber === props.activePage
            setManualHighlight()
            if (!Number.isNaN(paraNumber) && paraNumber > 0) {
                activePara.value = paraNumber
            } else {
                activePara.value = -1
            }
            if (samePage) {
                // Already on correct page — apply immediately
                void nextTick(() => {
                    applyHighlight(Number.isNaN(paraNumber) ? undefined : paraNumber)
                })
            } else {
                // Cross-page — the currentStepData watcher will apply after DOM updates
                pendingScrollPara.value = Number.isNaN(paraNumber) ? undefined : paraNumber
                emit('update:activePage', stepNumber)
            }
        }
        return
    }

    if (url.hostname === 'highlight-para') {
        if (Number.isNaN(paraNumber) || paraNumber <= 0) return
        if (stepNumber >= 1 && stepNumber <= renderedSteps.value.length) {
            const samePage = stepNumber === props.activePage
            setManualHighlight()
            activePara.value = paraNumber
            if (samePage) {
                void nextTick(() => {
                    applyHighlight(paraNumber)
                })
            } else {
                pendingScrollPara.value = paraNumber
                emit('update:activePage', stepNumber)
            }
        }
    }
}

onMounted(() => {
    useCopyCode()
})
</script>

<template>
    <div ref="rootRef" class="tutorial-panel" @click="onDelegatedClick">
        <!-- Error state -->
        <div v-if="compileError" class="tutorial-error">
            <v-icon icon="mdi-alert-circle" size="20" color="error" />
            <span>Line {{ compileError.lineNumber }}: {{ compileError.message }}</span>
        </div>

        <!-- Empty state -->
        <div v-else-if="renderedSteps.length === 0" class="tutorial-empty">
            <v-icon icon="mdi-book-open-variant" size="24" class="mb-2" />
            <span>No tutorial content available</span>
        </div>

        <!-- Tutorial content -->
        <template v-else>
            <!-- Header -->
            <div class="tutorial-header">
                <h3 class="tutorial-title">{{ currentStepData?.title ?? '' }}</h3>
                <button
v-if="currentStepData?.briefHtmlContent" class="tutorial-tldr-btn"
                    :class="{ 'tutorial-tldr-btn--active': tldrMode }" @click="emit('update:tldrMode', !tldrMode)">
                    TL;DR
                </button>
            </div>

            <!-- Body -->
            <div class="tutorial-body markdown-body no-border">
                <!-- eslint-disable vue/no-v-html -->
                <div
v-if="tldrMode && currentStepData?.briefHtmlContent" :key="`${String(activePage)}-brief`"
                    class="tutorial-html-content" v-html="currentStepData.briefHtmlContent" />
                <div
v-else-if="currentStepData" :key="`${String(activePage)}-full`" class="tutorial-html-content"
                    v-html="currentStepData.htmlContent" />
                <!-- eslint-enable vue/no-v-html -->
            </div>

            <!-- Pagination -->
            <div class="tutorial-pagination">
                <button class="tutorial-page-btn" :disabled="activePage <= 1" @click="goToPreviousPage">
                    <v-icon icon="mdi-chevron-left" size="16" />
                </button>

                <div class="tutorial-dots">
                    <button
v-for="(step, i) in renderedSteps" :key="step.order" class="tutorial-dot"
                        :class="{ 'tutorial-dot--active': i + 1 === activePage }" @click="goToPage(i + 1)" />
                </div>

                <button class="tutorial-page-btn" :disabled="activePage >= renderedSteps.length" @click="goToNextPage">
                    <v-icon icon="mdi-chevron-right" size="16" />
                </button>
            </div>
        </template>
    </div>
</template>

<style scoped>
@import '@/styles/markdown-theme.scss';

.tutorial-panel {
    display: flex;
    flex-direction: column;
    height: 100%;
    padding: 20px;
    background: rgb(var(--v-theme-surface));
}

.tutorial-error {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 16px;
    background: rgba(var(--v-theme-error), 0.08);
    border-radius: 12px;
    font-size: 13px;
    color: rgb(var(--v-theme-error));
}

.tutorial-empty {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    color: rgba(var(--v-theme-on-surface), 0.35);
    font-size: 14px;
}

.tutorial-header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
    margin-bottom: 16px;
    flex-shrink: 0;
}

.tutorial-title {
    font-size: 14px;
    font-weight: 700;
    color: rgb(var(--v-theme-on-surface));
    line-height: 1.4;
    flex: 1;
    min-width: 0;
}

.tutorial-tldr-btn {
    font-size: 12px;
    padding: 6px 12px;
    border-radius: 100px;
    font-weight: 700;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.12);
    background: rgb(var(--v-theme-surface));
    color: rgba(var(--v-theme-on-surface), 0.7);
    cursor: pointer;
    transition: all 0.15s;
    white-space: nowrap;
    flex-shrink: 0;
}

.tutorial-tldr-btn:hover {
    background: rgba(var(--v-theme-on-surface), 0.04);
}

.tutorial-tldr-btn--active {
    background: rgb(var(--v-theme-primary));
    color: #fff;
    border-color: rgb(var(--v-theme-primary));
}

.tutorial-body {
    flex: 1;
    overflow-y: auto;
    scrollbar-width: none;
    -ms-overflow-style: none;
    padding-right: 4px;
}

.tutorial-body::-webkit-scrollbar {
    display: none;
}

.tutorial-html-content {
    font-size: 14px;
    line-height: 1.65;
}

/* Paragraph highlighting — applied via JS to data-para elements */
.tutorial-body :deep([data-para].tutorial-para--active) {
    background: rgba(var(--v-theme-primary), 0.08);
    border-radius: 8px;
    padding: 8px 12px;
    margin: -8px -12px;
    color: rgb(var(--v-theme-on-surface)) !important;
    transition: background 0.3s ease;
}

.tutorial-pagination {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-top: 12px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    flex-shrink: 0;
    margin-top: 8px;
}

.tutorial-page-btn {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    border: none;
    background: rgba(var(--v-theme-on-surface), 0.06);
    color: rgba(var(--v-theme-on-surface), 0.7);
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: background 0.15s;
}

.tutorial-page-btn:hover:not(:disabled) {
    background: rgba(var(--v-theme-on-surface), 0.1);
}

.tutorial-page-btn:disabled {
    opacity: 0.3;
    cursor: default;
}

.tutorial-dots {
    display: flex;
    align-items: center;
    gap: 6px;
}

.tutorial-dot {
    height: 6px;
    width: 6px;
    border-radius: 100px;
    border: none;
    background: rgba(var(--v-theme-on-surface), 0.2);
    cursor: pointer;
    padding: 0;
    transition: all 0.2s;
}

.tutorial-dot:hover {
    background: rgba(var(--v-theme-on-surface), 0.35);
}

.tutorial-dot--active {
    width: 20px;
    background: rgb(var(--v-theme-primary));
}
</style>
