<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useCopyCode } from 'markdown-it-copy-code'
import AppPagination from '@/components/common/AppPagination.vue'
import { parseDSL, TutorialCompileError } from '@/utils/compiler'
import { parseTimestampToMs } from '@/utils/time'

interface RenderedStep {
    order: number
    title: string
    htmlContent: string
    briefHtmlContent: string | null
    metaRaw: string
    timeStartMs: number
    timeEndMs: number
}

type HighlightMode = 'none' | 'page' | 'paragraph'

const props = defineProps<{
    source: string
    currentTime: number
    activePage: number
    tldrMode: boolean
    paginationMode?: 'dots' | 'pages'
}>()

const emit = defineEmits<{
    'update:activePage': [page: number]
    'update:tldrMode': [value: boolean]
    'seek-step': [step: RenderedStep]
    'back-to-current-step': []
}>()

const rootRef = ref<HTMLElement | null>(null)
const steps = ref<RenderedStep[]>([])
const compileError = ref<TutorialCompileError | null>(null)
const activePara = ref<number | null>(null)
const highlightMode = ref<HighlightMode>('none')
const stepHint = ref<string | null>(null)

function metaTimes(metaRaw: string): {
    timeStartMs: number
    timeEndMs: number
    paraRanges: { startMs: number; endMs: number }[]
} {
    const paraRanges: { startMs: number; endMs: number }[] = []
    let timeStartMs = 0
    let timeEndMs = 0

    for (const line of metaRaw.split(/\r?\n/)) {
        const range = /^(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})$/.exec(line.trim())
        if (range?.[1] && range[2]) {
            timeStartMs = parseTimestampToMs(range[1])
            timeEndMs = parseTimestampToMs(range[2])
        }

        const para = /\[\[(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})\]\]/.exec(line)
        if (para?.[1] && para[2]) {
            paraRanges.push({
                startMs: parseTimestampToMs(para[1]),
                endMs: parseTimestampToMs(para[2]),
            })
        }
    }

    return { timeStartMs, timeEndMs, paraRanges }
}

const currentStep = computed(() => {
    return steps.value.find((step) => step.order === props.activePage) ?? steps.value[0] ?? null
})

const usePagePagination = computed(() => props.paginationMode === 'pages')
const pageDots = computed(() => steps.value.map((step) => step.order))

function applyHighlight(): void {
    const body = rootRef.value?.querySelector<HTMLElement>('.canvas-tutorial__body')
    if (!body) return
    body.classList.remove('canvas-tutorial__body--page-highlight')
    body.querySelectorAll('[data-para]').forEach((node) => {
        node.classList.remove('canvas-tutorial__para--active')
    })
    if (highlightMode.value === 'page') {
        body.classList.add('canvas-tutorial__body--page-highlight')
        return
    }
    if (highlightMode.value !== 'paragraph' || activePara.value === null) return
    body.querySelector(`[data-para="${String(activePara.value)}"]`)?.classList.add('canvas-tutorial__para--active')
}

function scrollToActiveHighlight(): void {
    const body = rootRef.value?.querySelector<HTMLElement>('.canvas-tutorial__body')
    if (!body) return

    if (highlightMode.value === 'paragraph' && activePara.value !== null) {
        body.querySelector<HTMLElement>(`[data-para="${String(activePara.value)}"]`)?.scrollIntoView({
            behavior: 'smooth',
            block: 'center',
        })
        return
    }

    body.scrollTo({ top: 0, behavior: 'smooth' })
}

function scrollToCurrentStep(): void {
    const body = rootRef.value?.querySelector<HTMLElement>('.canvas-tutorial__body')
    if (!body || !currentStep.value) return

    const stepEl = body.querySelector<HTMLElement>(`[data-step-index="${String(currentStep.value.order - 1)}"]`)
    if (!stepEl) return

    stepEl.scrollIntoView({
        behavior: 'smooth',
        block: 'start',
    })
}

watch(
    () => props.source,
    (source) => {
        try {
            steps.value = parseDSL(source).map((step, index) => {
                const times = metaTimes(step.metaRaw)
                return {
                    order: index + 1,
                    title: step.title,
                    htmlContent: step.htmlContent,
                    briefHtmlContent: step.briefHtmlContent,
                    metaRaw: step.metaRaw,
                    timeStartMs: times.timeStartMs,
                    timeEndMs: times.timeEndMs,
                }
            })
            compileError.value = null
            highlightMode.value = 'none'
            activePara.value = null
        } catch (error) {
            steps.value = []
            compileError.value =
                error instanceof TutorialCompileError
                    ? new TutorialCompileError('教程内容解析失败，请稍后重试', error.lineNumber)
                    : new TutorialCompileError('教程内容解析失败，请稍后重试', 0)
        }
    },
    { immediate: true },
)

watch(currentStep, () => {
    void nextTick(() => {
        applyHighlight()
        scrollToCurrentStep()
    })
})

function setPage(page: number): void {
    emit('update:activePage', page)
    emit('update:tldrMode', false)
    highlightMode.value = 'none'
    activePara.value = null
    stepHint.value = null
}

function go(delta: number): void {
    setPage(Math.min(Math.max(props.activePage + delta, 1), steps.value.length))
}

function seekCurrentStep(): void {
    if (!currentStep.value || currentStep.value.timeEndMs < currentStep.value.timeStartMs) {
        stepHint.value = '当前步骤没有绑定视频时间'
        return
    }

    stepHint.value = null
    emit('seek-step', currentStep.value)
}

function requestBackToCurrentStep(): void {
    highlightMode.value = 'none'
    activePara.value = null
    emit('back-to-current-step')
    window.setTimeout(() => {
        applyHighlight()
        scrollToCurrentStep()
    }, 0)
}

function onActionClick(event: MouseEvent): void {
    const anchor = (event.target as HTMLElement | null)?.closest('a[href]') as HTMLAnchorElement | null
    const href = anchor?.getAttribute('href') ?? ''
    if (!href.startsWith('action://')) return

    event.preventDefault()
    const url = new URL(href)
    const step = Number.parseInt(url.searchParams.get('step') ?? '', 10)
    const para = Number.parseInt(url.searchParams.get('para') ?? '', 10)
    if (Number.isNaN(step)) return

    emit('update:activePage', step)
    emit('update:tldrMode', false)
    activePara.value = Number.isNaN(para) || para <= 0 ? null : para
    highlightMode.value = activePara.value === null ? 'page' : 'paragraph'
    void nextTick(() => {
        applyHighlight()
        scrollToActiveHighlight()
    })
}

onMounted(() => {
    useCopyCode()
})
</script>

<template>
    <div ref="rootRef" class="canvas-tutorial" @click="onActionClick">
        <div v-if="compileError" class="canvas-tutorial__state">
            <v-icon icon="mdi-alert-circle-outline" color="error" />
            <span>当前教程内容暂不可用。</span>
        </div>

        <div v-else-if="steps.length === 0" class="canvas-tutorial__state">
            <v-icon icon="mdi-book-open-page-variant-outline" />
            <span>该教程暂无文本步骤，仅包含视频内容。</span>
        </div>

        <template v-else-if="currentStep">
            <div class="canvas-tutorial__header">
                <h3>{{ currentStep.title }}</h3>
                <div class="canvas-tutorial__actions">
                    <v-tooltip v-if="currentStep.briefHtmlContent" text="省流模式" location="top">
                        <template #activator="{ props: tooltipProps }">
                            <v-btn
                                v-bind="tooltipProps"
                                class="canvas-tutorial__tldr"
                                :class="{ 'canvas-tutorial__tldr--active': tldrMode }"
                                variant="outlined"
                                size="small"
                                icon="mdi-lightbulb-on-outline"
                                aria-label="省流模式"
                                @click="emit('update:tldrMode', !tldrMode)"
                            />
                        </template>
                    </v-tooltip>
                    <v-tooltip text="跳转到本步骤视频" location="top">
                        <template #activator="{ props: tooltipProps }">
                            <v-btn
                                v-bind="tooltipProps"
                                class="canvas-tutorial__action"
                                variant="text"
                                size="small"
                                icon="mdi-play-outline"
                                aria-label="跳转到本步骤视频"
                                @click="seekCurrentStep"
                            />
                        </template>
                    </v-tooltip>
                    <v-tooltip text="回到当前播放步骤" location="top">
                        <template #activator="{ props: tooltipProps }">
                            <v-btn
                                v-bind="tooltipProps"
                                class="canvas-tutorial__action"
                                variant="text"
                                size="small"
                                icon="mdi-refresh"
                                aria-label="回到当前播放步骤"
                                @click="requestBackToCurrentStep"
                            />
                        </template>
                    </v-tooltip>
                </div>
            </div>
            <v-alert
                v-if="stepHint"
                class="canvas-tutorial__hint"
                type="warning"
                variant="tonal"
                density="compact"
            >
                {{ stepHint }}
            </v-alert>

            <div class="canvas-tutorial__body markdown-body no-border">
                <div
                    v-if="tldrMode && currentStep.briefHtmlContent"
                    class="canvas-tutorial__summary"
                    :data-step-index="currentStep.order - 1"
                >
                    <span>Summary</span>
                    <!-- eslint-disable-next-line vue/no-v-html -->
                    <div v-html="currentStep.briefHtmlContent" />
                </div>

                <!-- eslint-disable-next-line vue/no-v-html -->
                <div v-else :data-step-index="currentStep.order - 1" v-html="currentStep.htmlContent" />
            </div>

            <div class="canvas-tutorial__footer" :class="{ 'canvas-tutorial__footer--pages': usePagePagination }">
                <template v-if="usePagePagination">
                    <AppPagination
                        :page="activePage"
                        :total="steps.length"
                        :size="1"
                        aria-label="教程步骤分页"
                        @update:page="setPage"
                    />
                </template>
                <template v-else>
                    <v-btn
                        icon="mdi-chevron-left"
                        variant="outlined"
                        density="compact"
                        size="small"
                        :disabled="activePage <= 1"
                        @click="go(-1)"
                    />
                    <div class="canvas-tutorial__dots">
                        <button
                            v-for="page in pageDots"
                            :key="page"
                            :class="{ 'canvas-tutorial__dot--active': page === activePage }"
                            @click="setPage(page)"
                        />
                    </div>
                    <v-btn
                        icon="mdi-chevron-right"
                        variant="outlined"
                        density="compact"
                        size="small"
                        :disabled="activePage >= steps.length"
                        @click="go(1)"
                    />
                </template>
            </div>
        </template>
    </div>
</template>

<style scoped>
@import '@/styles/markdown-theme.scss';

.canvas-tutorial {
    display: flex;
    flex-direction: column;
    height: 100%;
    padding: 28px 32px 18px;
    background: rgb(var(--v-theme-surface));
}

.canvas-tutorial__state {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
    gap: 8px;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 14px;
    font-weight: 700;
}

.canvas-tutorial__header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 18px;
    margin-bottom: 22px;
    flex-shrink: 0;
}

.canvas-tutorial__header h3 {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 17px;
    font-weight: 600;
    line-height: 1.5;
}

.canvas-tutorial__actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 8px;
    flex-wrap: wrap;
}

.canvas-tutorial__tldr {
    width: 36px !important;
    height: 36px !important;
    padding: 0 !important;
    border-color: transparent !important;
    border-radius: 14px !important;
    background: rgba(var(--v-theme-on-surface), 0.045) !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    letter-spacing: 0;
    text-transform: none;
}

.canvas-tutorial__tldr--active {
    background: rgba(var(--v-theme-primary), 0.12) !important;
    color: rgb(var(--v-theme-primary)) !important;
}

.canvas-tutorial__action {
    width: 36px !important;
    height: 36px !important;
    border-radius: 14px !important;
    background: rgba(var(--v-theme-on-surface), 0.045) !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    transition:
        background 0.18s ease,
        color 0.18s ease;
}

.canvas-tutorial__action:hover,
.canvas-tutorial__tldr:hover {
    background: rgba(var(--v-theme-primary), 0.09) !important;
    color: rgb(var(--v-theme-primary)) !important;
}

.canvas-tutorial__hint {
    margin-bottom: 12px;
}

.canvas-tutorial__body {
    min-height: 0;
    flex: 1;
    overflow-y: auto;
    padding: 20px 6px 8px;
    color: rgba(var(--v-theme-on-surface), 0.76);
    font-size: 15px;
    line-height: 1.85;
    scrollbar-width: none;
}

.canvas-tutorial__body::-webkit-scrollbar {
    display: none;
}

.canvas-tutorial__summary {
    border: 1px solid rgba(var(--v-theme-primary), 0.28);
    border-radius: 18px;
    background: rgba(var(--v-theme-primary), 0.08);
    padding: 18px 20px;
    color: rgb(var(--v-theme-on-surface));
}

.canvas-tutorial__summary > span {
    display: block;
    margin-bottom: 8px;
    color: rgb(var(--v-theme-primary));
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.02em;
    text-transform: none;
}

.canvas-tutorial__body :deep([data-para].canvas-tutorial__para--active) {
    position: relative;
    display: block;
    border: 1px solid rgba(var(--v-theme-primary), 0.28);
    border-radius: 16px;
    background: rgba(var(--v-theme-primary), 0.08);
    color: rgb(var(--v-theme-primary)) !important;
    padding: 12px 14px 12px 18px;
}

.canvas-tutorial__body--page-highlight :deep(p),
.canvas-tutorial__body--page-highlight :deep(li),
.canvas-tutorial__body--page-highlight :deep(h1),
.canvas-tutorial__body--page-highlight :deep(h2),
.canvas-tutorial__body--page-highlight :deep(h3),
.canvas-tutorial__body--page-highlight :deep(h4),
.canvas-tutorial__body--page-highlight :deep(h5),
.canvas-tutorial__body--page-highlight :deep(h6),
.canvas-tutorial__body--page-highlight :deep(blockquote),
.canvas-tutorial__body--page-highlight :deep(a),
.canvas-tutorial__body--page-highlight :deep(strong),
.canvas-tutorial__body--page-highlight :deep(em),
.canvas-tutorial__body--page-highlight :deep(mark),
.canvas-tutorial__body--page-highlight :deep(pre),
.canvas-tutorial__body--page-highlight :deep(code),
.canvas-tutorial__body--page-highlight :deep(table),
.canvas-tutorial__body--page-highlight :deep(.katex) {
    color: rgb(var(--v-theme-primary)) !important;
}

.canvas-tutorial__body :deep([data-para].canvas-tutorial__para--active::before) {
    content: '';
    position: absolute;
    top: 0;
    bottom: 0;
    left: 0;
    width: 5px;
    border-radius: 12px 0 0 12px;
    background: rgb(var(--v-theme-primary));
}

.canvas-tutorial__footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin-top: 16px;
    padding-top: 16px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    flex-shrink: 0;
}

.canvas-tutorial__footer--pages {
    justify-content: center;
}

.canvas-tutorial__footer :deep(.v-btn) {
    width: 36px !important;
    height: 36px !important;
    border-color: rgba(var(--v-theme-on-surface), 0.09) !important;
    border-radius: 14px !important;
    background: rgb(var(--v-theme-surface-container-low)) !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    box-shadow: none;
}

.canvas-tutorial__footer :deep(.v-btn:hover) {
    border-color: rgba(var(--v-theme-primary), 0.28) !important;
    color: rgb(var(--v-theme-primary)) !important;
    background: rgba(var(--v-theme-primary), 0.065) !important;
}

.canvas-tutorial__dots {
    display: flex;
    align-items: center;
    gap: 6px;
}

.canvas-tutorial__dots button {
    width: 10px;
    height: 7px;
    border: 0;
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.14);
    cursor: pointer;
    transition: width 0.2s ease, background-color 0.2s ease;
}

.canvas-tutorial__dots .canvas-tutorial__dot--active {
    width: 26px;
    background: rgb(var(--v-theme-primary));
}
</style>
