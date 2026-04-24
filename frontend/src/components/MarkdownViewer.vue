<template>
  <div ref="rootRef" class="markdown-viewer" @click="onDelegatedClick">
    <v-alert v-if="compileError" type="error" variant="tonal" border="start" density="comfortable" class="mb-4">
      第 {{ compileError.lineNumber }} 行：{{ compileError.message }}
    </v-alert>

    <v-alert v-else-if="renderedSteps.length === 0" type="info" variant="tonal" density="comfortable">
      暂无可渲染步骤，请输入教程内容。
    </v-alert>

    <v-sheet v-else class="d-flex flex-column ga-4" color="transparent">
      <v-card v-for="step in renderedSteps" :key="step.order" :data-step="step.order" variant="outlined"
        :elevation="activeStep === step.order ? 10 : 2" :class="{ 'step-card--active': activeStep === step.order }">
        <v-card-title class="d-flex align-center ga-3 text-subtitle-1">
          <v-chip size="small" color="primary" variant="tonal">
            Step {{ step.order }}
          </v-chip>
          <span :class="{ 'my-active-title': activeStep === step.order }">
            {{ step.title }}
          </span>
        </v-card-title>

        <v-divider />

        <v-card-text>
          <div class="markdown-body" :class="{ 'active-markdown': activeStep === step.order }"
            v-html="step.htmlContent" />
        </v-card-text>
      </v-card>
    </v-sheet>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref, watch, onMounted } from 'vue'
import { useCopyCode } from 'markdown-it-copy-code'
import { parseDSL, renderToHtml, TutorialCompileError } from '@/utils/compiler'
import 'katex/dist/katex.min.css';
import 'highlight.js/styles/atom-one-dark.css';
import 'markdown-it-copy-code/styles/base.css';
import 'markdown-it-copy-code/styles/medium.css';

interface RenderedStep {
  order: number
  title: string
  htmlContent: string
}

const props = defineProps<{
  source: string
}>()

const rootRef = ref<HTMLElement | null>(null)
const activeStep = ref<number | null>(null)
const renderedSteps = ref<RenderedStep[]>([])
const compileError = ref<TutorialCompileError | null>(null)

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

      if (activeStep.value && activeStep.value > renderedSteps.value.length) {
        activeStep.value = null
      }
    } catch (error: unknown) {
      renderedSteps.value = []
      activeStep.value = null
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

function highlightStep(stepNumber: number): void {
  if (stepNumber < 1 || stepNumber > renderedSteps.value.length) {
    return
  }

  activeStep.value = stepNumber
  nextTick(() => {
    const target = rootRef.value?.querySelector<HTMLElement>(`[data-step="${stepNumber}"]`)
    target?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })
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

  if (url.hostname !== 'highlight') {
    return
  }

  const stepRaw = url.searchParams.get('step')
  const stepNumber = stepRaw ? Number.parseInt(stepRaw, 10) : Number.NaN
  if (Number.isNaN(stepNumber)) {
    return
  }

  event.preventDefault()
  highlightStep(stepNumber)
}

onMounted(() => {
  useCopyCode()
})
</script>

<style scoped>
@import '@/styles/markdown-theme.css';

.markdown-viewer {
  min-height: 100%;
}

.my-active-title {
  color: rgb(255, 34, 229) !important;
  font-weight: bold;
}

.step-card--active {
  border-color: rgb(255, 34, 229) !important;
  box-shadow: 0 0 0 1px rgb(255, 34, 229);
}

/* 1. 基础容器只负责过渡效果，不要设置 color */
.active-markdown {
  transition: all 0.3s ease;
}

/* 2. 精确打击：只给段落、列表、标题等文本标签上色 */
.active-markdown :deep(p),
.active-markdown :deep(li),
.active-markdown :deep(h1),
.active-markdown :deep(h2),
.active-markdown :deep(h3),
.active-markdown :deep(h4),
.active-markdown :deep(mark),
/* .active-markdown :deep(td),
.active-markdown :deep(th), */
.active-markdown :deep(a),
.active-markdown :deep(strong) {
  color: rgb(255, 34, 229) !important;
  transition: color 0.3s ease;
}

/* 3. 彻底放开代码块：直接删除之前的 inherit 代码 */
/* 因为我们没有在 .active-markdown 容器上设颜色，
   所以代码块内部的 <span> 标签会自动寻找 highlight.js 定义的颜色，
   不会被干扰。 */
.active-markdown :deep(pre.hljs) {
  /* 确保背景色和边框依然保持正常，不被颜色过滤影响 */
  filter: none !important;
}

.active-markdown :deep(code:not(pre code)) {
  color: rgb(var(--v-theme-on-surface)) !important;
  /* 恢复为普通文本颜色 */
}

/* 4. 如果你觉得高亮时代码块太暗，可以给它一点点亮度提升（可选） */
.active-markdown :deep(pre.hljs) {
  border-color: rgba(var(--v-theme-primary), 0.4) !important;
}

/* 5. 保持链接颜色 */
/* .active-markdown :deep(a) {
  color: rgb(var(--v-theme-primary)) !important;
  font-weight: bold;
} */

.active-markdown :deep(.katex) {
  color: initial !important;
}
</style>
