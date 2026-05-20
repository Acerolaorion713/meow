<template>
    <div ref="rootRef" class="markdown-viewer" @click="onDelegatedClick">
        <v-alert
            v-if="compileError"
            type="error"
            variant="tonal"
            border="start"
            density="comfortable"
            class="mb-4"
        >
            第 {{ compileError.lineNumber }} 行：{{ compileError.message }}
        </v-alert>

        <v-alert
            v-else-if="renderedSteps.length === 0"
            type="info"
            variant="tonal"
            density="comfortable"
        >
            暂无可渲染步骤，请输入教程内容。
        </v-alert>

        <section v-else-if="currentStepData" class="step-content">
            <header class="step-header">
                <div class="step-meta-row">
                    <v-chip size="small" color="primary" variant="tonal">
                        Step {{ currentStepData.order }} / {{ renderedSteps.length }}
                    </v-chip>
                    <v-btn
                        v-if="currentStepData.briefHtmlContent"
                        class="soft-nav-btn"
                        variant="outlined"
                        size="small"
                        prepend-icon="mdi-flash-outline"
                        @click="toggleBriefMode"
                    >
                        {{ isBriefMode ? '返回全文' : '极速省流' }}
                    </v-btn>
                    <v-btn class="soft-nav-btn" variant="tonal" size="small" @click="seekCurrentStep">
                        跳转到本步骤视频
                    </v-btn>
                    <v-pagination
                        v-model="currentPage"
                        :length="renderedSteps.length"
                        :total-visible="6"
                        density="comfortable"
                        rounded="lg"
                        class="step-pagination"
                        @update:model-value="onPageChange"
                    />
                </div>

                <h2
                    class="text-h5 step-title"
                    :class="{ 'active-step-title': highlightMode !== 'none' }"
                >
                    {{ currentStepData.title }}
                </h2>
            </header>

            <transition name="fade" mode="out-in">
                <!-- eslint-disable vue/no-v-html -->
                <div
                    :key="`${currentPage}-${isBriefMode ? 'brief' : 'full'}`"
                    class="markdown-body no-border"
                    :class="{ 'is-brief-view': isBriefMode }"
                    v-html="
                        isBriefMode && currentStepData.briefHtmlContent
                            ? currentStepData.briefHtmlContent
                            : currentStepData.htmlContent
                    "
                />
                <!-- eslint-enable vue/no-v-html -->
            </transition>

            <footer class="step-footer">
                <div class="step-nav-row">
                    <v-btn
                        class="soft-nav-btn"
                        variant="outlined"
                        size="small"
                        :disabled="currentPage <= 1"
                        @click="goPrevPage"
                        >上一页</v-btn
                    >
                    <v-btn
                        class="soft-nav-btn"
                        variant="outlined"
                        size="small"
                        :disabled="currentPage >= renderedSteps.length"
                        @click="goNextPage"
                        >下一页</v-btn
                    >
                </div>
            </footer>
        </section>
    </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useCopyCode } from 'markdown-it-copy-code'
import { parseDSL, TutorialCompileError } from '@/utils/compiler'
import { parseTimestampToMs } from '@/utils/time'

interface RenderedStep {
    order: number
    title: string
    htmlContent: string
    briefHtmlContent: string | null
    metaRaw: string
    timeStartMs: number | null
    timeEndMs: number | null
}

type HighlightMode = 'none' | 'page' | 'paragraph'

const props = defineProps<{
    source: string
    currentStepIndex?: number
}>()

const emit = defineEmits<{
    'page-change': [stepIndex: number]
    'seek-step': [step: RenderedStep]
}>()

const rootRef = ref<HTMLElement | null>(null)
const currentPage = ref<number>(1)
const activePara = ref<number | null>(null)
const highlightMode = ref<HighlightMode>('none')
const isBriefMode = ref<boolean>(false)
const renderedSteps = ref<RenderedStep[]>([])
const compileError = ref<TutorialCompileError | null>(null)

function extractStepTimes(metaRaw: string): { timeStartMs: number | null; timeEndMs: number | null } {
    const matched = /^\s*(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})\s*$/m.exec(metaRaw)
    if (!matched?.[1] || !matched[2]) {
        return { timeStartMs: null, timeEndMs: null }
    }

    try {
        return {
            timeStartMs: parseTimestampToMs(matched[1]),
            timeEndMs: parseTimestampToMs(matched[2]),
        }
    } catch {
        return { timeStartMs: null, timeEndMs: null }
    }
}

const currentStepData = computed<RenderedStep | null>(() => {
    if (renderedSteps.value.length === 0) {
        return null
    }
    return renderedSteps.value.find((step) => step.order === currentPage.value) ?? null
})

function applyActiveParagraphClass(): void {
    const container = rootRef.value?.querySelector<HTMLElement>('.markdown-body')
    if (!container) {
        return
    }

    container.classList.remove('page-highlight')

    container.querySelectorAll<HTMLElement>('[data-para]').forEach((el) => {
        el.classList.remove('active-paragraph')
    })

    if (highlightMode.value === 'page') {
        container.classList.add('page-highlight')
        return
    }

    if (highlightMode.value !== 'paragraph' || activePara.value === null) {
        return
    }

    const current = container.querySelector<HTMLElement>(
        `[data-para="${String(activePara.value)}"]`,
    )
    current?.classList.add('active-paragraph')
}

function resetHighlight(): void {
    activePara.value = null
    highlightMode.value = 'none'
}

watch(
    () => props.source,
    (source) => {
        try {
            const nodes = parseDSL(source)
            renderedSteps.value = nodes.map((node, index) => {
                const times = extractStepTimes(node.metaRaw)
                return {
                    order: index + 1,
                    title: node.title,
                    htmlContent: node.htmlContent,
                    briefHtmlContent: node.briefHtmlContent,
                    metaRaw: node.metaRaw,
                    timeStartMs: typeof node.startMs === 'number' ? node.startMs : times.timeStartMs,
                    timeEndMs: typeof node.endMs === 'number' ? node.endMs : times.timeEndMs,
                }
            })
            compileError.value = null
            resetHighlight()
            isBriefMode.value = false

            if (renderedSteps.value.length === 0) {
                currentPage.value = 1
                return
            }

            if (currentPage.value < 1 || currentPage.value > renderedSteps.value.length) {
                currentPage.value = 1
            }

            void nextTick(() => {
                applyActiveParagraphClass()
            })
        } catch (error: unknown) {
            renderedSteps.value = []
            currentPage.value = 1
            resetHighlight()
            if (error instanceof TutorialCompileError) {
                compileError.value = error
                return
            }

            compileError.value = new TutorialCompileError(
                error instanceof Error ? error.message : 'Unknown compile error.',
                0,
            )
        }
    },
    { immediate: true },
)

watch(currentPage, () => {
    if (!currentStepData.value?.briefHtmlContent) {
        isBriefMode.value = false
    }

    void nextTick(() => {
        applyActiveParagraphClass()
    })
})

watch(
    () => props.currentStepIndex,
    (index) => {
        if (typeof index !== 'number') {
            return
        }
        goToStep(index)
    },
)

function toggleBriefMode(): void {
    if (!currentStepData.value?.briefHtmlContent) {
        isBriefMode.value = false
        return
    }

    isBriefMode.value = !isBriefMode.value
    void nextTick(() => {
        applyActiveParagraphClass()
    })
}

function onPageChange(page: number): void {
    currentPage.value = page
    resetHighlight()
    emit('page-change', page - 1)
}

function goPrevPage(): void {
    if (currentPage.value <= 1) {
        return
    }
    currentPage.value -= 1
    resetHighlight()
    emit('page-change', currentPage.value - 1)
}

function goNextPage(): void {
    if (currentPage.value >= renderedSteps.value.length) {
        return
    }
    currentPage.value += 1
    resetHighlight()
    emit('page-change', currentPage.value - 1)
}

function goToStep(stepIndex: number): void {
    const nextPage = stepIndex + 1
    if (nextPage < 1 || nextPage > renderedSteps.value.length) {
        return
    }
    currentPage.value = nextPage
    resetHighlight()
}

function getCurrentStep(): RenderedStep | null {
    return currentStepData.value
}

function seekCurrentStep(): void {
    if (!currentStepData.value) {
        return
    }
    emit('seek-step', currentStepData.value)
}

async function highlightStep(stepNumber: number, paraNumber?: number): Promise<void> {
    if (stepNumber < 1 || stepNumber > renderedSteps.value.length) {
        return
    }

    currentPage.value = stepNumber
    if (typeof paraNumber === 'number' && paraNumber > 0) {
        activePara.value = paraNumber
        highlightMode.value = 'paragraph'
    } else {
        activePara.value = null
        highlightMode.value = 'page'
    }

    await nextTick()
    applyActiveParagraphClass()

    if (highlightMode.value === 'paragraph' && activePara.value !== null) {
        const target = rootRef.value?.querySelector<HTMLElement>(
            `[data-para="${String(activePara.value)}"]`,
        )
        target?.scrollIntoView({ behavior: 'smooth', block: 'center' })
        return
    }

    rootRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function onDelegatedClick(event: MouseEvent): void {
    const target = event.target as HTMLElement | null
    const anchor = target?.closest('a[href]') as HTMLAnchorElement | null
    if (!anchor) {
        return
    }

    const href = anchor.getAttribute('href') ?? ''
    if (!href.startsWith('action://')) {
        return
    }

    let url: URL
    try {
        url = new URL(href)
    } catch {
        return
    }

    if (!['highlight', 'highlight-page', 'highlight-para'].includes(url.hostname)) {
        return
    }

    const stepRaw = url.searchParams.get('step')
    const stepNumber = stepRaw ? Number.parseInt(stepRaw, 10) : Number.NaN
    if (Number.isNaN(stepNumber)) {
        return
    }

    const paraRaw = url.searchParams.get('para')
    const paraNumber = paraRaw ? Number.parseInt(paraRaw, 10) : Number.NaN

    if (url.hostname === 'highlight-page') {
        event.preventDefault()
        void highlightStep(stepNumber)
        return
    }

    if (url.hostname === 'highlight-para') {
        if (Number.isNaN(paraNumber) || paraNumber <= 0) {
            return
        }
        event.preventDefault()
        void highlightStep(stepNumber, paraNumber)
        return
    }

    event.preventDefault()
    void highlightStep(stepNumber, Number.isNaN(paraNumber) ? undefined : paraNumber)
}

onMounted(() => {
    useCopyCode()
    applyActiveParagraphClass()
})

defineExpose({
    goToStep,
    getCurrentStep,
})
</script>

<style scoped>
@import '@/styles/markdown-theme.scss';

.markdown-viewer {
    min-height: 100%;
}

.step-content {
    padding: 0;
    background: transparent;
    min-height: 100%;
    display: flex;
    flex-direction: column;
}

.step-header {
    display: flex;
    flex-direction: column;
    gap: 0.75rem;
    margin-bottom: 1.25rem;
}

.step-meta-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 1rem;
    flex-wrap: wrap;
}

.step-pagination {
    margin-left: auto;
}

.step-nav-row {
    display: flex;
    gap: 0.5rem;
}

.step-footer {
    margin-top: auto;
    padding-top: 1.25rem;
    display: flex;
    justify-content: flex-end;
}

.step-title {
    margin: 0;
}

.active-step-title {
    color: rgb(var(--v-theme-primary));
}

.no-border {
    border: none !important;
    background: transparent !important;
}

:deep([data-para]) {
    transition: color 0.3s ease;
    margin-bottom: 1.5rem;
}

:deep(.active-paragraph:is(p, h3, h4, h5, h6, li)) {
    color: rgb(var(--v-theme-primary)) !important;
    transition: color 0.4s ease;
}

:deep(.active-paragraph:is(ul, ol) li) {
    color: rgb(var(--v-theme-primary)) !important;
}

:deep(.active-paragraph a),
:deep(.active-paragraph strong),
:deep(.active-paragraph em),
:deep(.active-paragraph mark),
:deep(.active-paragraph blockquote),
:deep(.active-paragraph pre),
:deep(.active-paragraph code),
:deep(.active-paragraph table),
:deep(.active-paragraph .katex) {
    color: rgb(var(--v-theme-primary)) !important;
}

/* :deep(.active-paragraph pre),
:deep(.active-paragraph code),
:deep(.active-paragraph table),
:deep(.active-paragraph .katex) {
  color: initial !important;
} */

:deep(.markdown-body.page-highlight p),
:deep(.markdown-body.page-highlight li),
:deep(.markdown-body.page-highlight h3),
:deep(.markdown-body.page-highlight h4),
:deep(.markdown-body.page-highlight h5),
:deep(.markdown-body.page-highlight h6),
:deep(.markdown-body.page-highlight blockquote),
:deep(.markdown-body.page-highlight a),
:deep(.markdown-body.page-highlight strong),
:deep(.markdown-body.page-highlight em),
:deep(.markdown-body.page-highlight mark),
:deep(.markdown-body.page-highlight pre),
:deep(.markdown-body.page-highlight code),
:deep(.markdown-body.page-highlight table),
:deep(.markdown-body.page-highlight .katex) {
    color: rgb(var(--v-theme-primary)) !important;
}

/* :deep(.markdown-body.page-highlight pre),
:deep(.markdown-body.page-highlight code),
:deep(.markdown-body.page-highlight table),
:deep(.markdown-body.page-highlight .katex) {
  color: initial !important;
} */
</style>
