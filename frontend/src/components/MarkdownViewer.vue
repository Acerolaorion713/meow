<template>
    <div ref="rootRef" class="markdown-viewer" @click="onDelegatedClick">
        <v-alert v-if="compileError" type="error" variant="tonal" border="start" density="comfortable" class="mb-4">
            第 {{ compileError.lineNumber }} 行：{{ compileError.message }}
        </v-alert>

        <v-alert v-else-if="renderedSteps.length === 0" type="info" variant="tonal" density="comfortable">
            暂无可渲染步骤，请输入教程内容。
        </v-alert>

        <section v-else-if="currentStepData" class="step-content">
            <header class="step-header">
                <div class="step-meta-row">
                    <v-chip size="small" color="primary" variant="tonal">
                        Step {{ currentStepData.order }} / {{ renderedSteps.length }}
                    </v-chip>
                    <v-pagination v-model="currentPage" :length="renderedSteps.length" :total-visible="6"
                        density="comfortable" rounded="circle" class="step-pagination"
                        @update:model-value="onPageChange" />
                </div>

                <h2 class="text-h5 step-title" :class="{ 'active-step-title': highlightMode !== 'none' }">
                    {{ currentStepData.title }}
                </h2>
            </header>

            <div class="markdown-body no-border" v-html="currentStepData.htmlContent" />

            <footer class="step-footer">
                <div class="step-nav-row">
                    <v-btn class="soft-nav-btn" variant="outlined" size="small" :disabled="currentPage <= 1"
                        @click="goPrevPage">上一页</v-btn>
                    <v-btn class="soft-nav-btn" variant="outlined" size="small"
                        :disabled="currentPage >= renderedSteps.length" @click="goNextPage">下一页</v-btn>
                </div>
            </footer>
        </section>
    </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useCopyCode } from 'markdown-it-copy-code'
import { parseDSL, renderToHtml, TutorialCompileError } from '@/utils/compiler'
import 'katex/dist/katex.min.css'
import 'highlight.js/styles/atom-one-dark.css'
import 'markdown-it-copy-code/styles/base.css'
import 'markdown-it-copy-code/styles/medium.css'

interface RenderedStep {
    order: number
    title: string
    htmlContent: string
}

type HighlightMode = 'none' | 'page' | 'paragraph'

const props = defineProps<{
    source: string
}>()

const rootRef = ref<HTMLElement | null>(null)
const currentPage = ref<number>(1)
const activePara = ref<number | null>(null)
const highlightMode = ref<HighlightMode>('none')
const renderedSteps = ref<RenderedStep[]>([])
const compileError = ref<TutorialCompileError | null>(null)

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

    const current = container.querySelector<HTMLElement>(`[data-para="${activePara.value}"]`)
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
            renderedSteps.value = nodes.map((node, index) => ({
                order: index + 1,
                title: node.title,
                htmlContent: renderToHtml(node.content),
            }))
            compileError.value = null
            resetHighlight()

            if (renderedSteps.value.length === 0) {
                currentPage.value = 1
                return
            }

            if (currentPage.value < 1 || currentPage.value > renderedSteps.value.length) {
                currentPage.value = 1
            }

            nextTick(() => {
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
    nextTick(() => {
        applyActiveParagraphClass()
    })
})

function onPageChange(page: number): void {
    currentPage.value = page
    resetHighlight()
}

function goPrevPage(): void {
    if (currentPage.value <= 1) {
        return
    }
    currentPage.value -= 1
    resetHighlight()
}

function goNextPage(): void {
    if (currentPage.value >= renderedSteps.value.length) {
        return
    }
    currentPage.value += 1
    resetHighlight()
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
        const target = rootRef.value?.querySelector<HTMLElement>(`[data-para="${activePara.value}"]`)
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

/* 1. 彻底移除所有按钮的默认遮罩层（防止变黑/变灰） */
:deep(.v-btn__overlay) {
    display: none !important;
}

/* 2. 统一基础样式：透明背景，极淡边框 */
:deep(.soft-nav-btn),
:deep(.v-pagination .v-btn) {
    background-color: transparent !important;
    border: 1px solid rgba(39, 85, 236, 0.08) !important;
    transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1) !important;
    color: rgba(0, 0, 0, 0.7) !important;
    /* 默认文字颜色 */
    box-shadow: none !important;
}

/* 3. 悬停状态 (Hover)：极浅蓝色边框 + 文字变蓝 */
:deep(.soft-nav-btn:hover),
:deep(.v-pagination .v-btn:not(.v-pagination__item--active):hover) {
    /* 背景保持几乎透明（0.03 仅作为微弱感知） */
    background-color: rgba(33, 150, 243, 0.03) !important;
    /* 边框变为浅蓝色 */
    border-color: rgba(33, 150, 243, 0.3) !important;
    /* 只有文字变蓝，不加背景遮挡 */
    color: #2196f3 !important;
    /* 使用外发光（阴影）替代色块反馈 */
    box-shadow: 0 0 10px rgba(33, 150, 243, 0.1) !important;
}

/* 4. 修改那个“深色实心”的激活项样式 */
:deep(.v-pagination__item--active .v-btn) {
    /* 移除实心蓝色，改为浅蓝色边框和背景 */
    background-color: rgba(33, 150, 243, 0.1) !important;
    color: #1976d2 !important;
    border: 1px solid rgba(33, 150, 243, 0.5) !important;
    font-weight: bold;
}

/* 5. 点击状态 (Active)：物理反馈 */
:deep(.soft-nav-btn:active),
:deep(.v-pagination .v-btn:active) {
    background-color: rgba(33, 150, 243, 0.1) !important;
    transform: scale(0.95);
    /* 按钮轻微缩小，这是最好的点击反馈 */
}

/* 6. 禁用波纹效果（它在点击时会产生扩散的色块，干扰文字） */
:deep(.v-ripple__container) {
    display: none !important;
}
</style>
