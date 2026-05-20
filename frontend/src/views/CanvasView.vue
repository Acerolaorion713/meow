<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { videos, type Video } from '@/data/videos'
import CanvasTileNode from '@/components/canvas/CanvasTileNode.vue'
import VideoPlayerPane from '@/components/player/VideoPlayerPane.vue'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import CanvasInfoPane from '@/components/canvas/CanvasInfoPane.vue'
import CanvasNotesPane from '@/components/canvas/CanvasNotesPane.vue'
import CanvasCommentsPane from '@/components/canvas/CanvasCommentsPane.vue'
import CanvasFloatingHub from '@/components/canvas/CanvasFloatingHub.vue'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import { findStepByTimeMs } from '@/utils/time'
import type {
    CanvasDropEdge,
    CanvasLayoutNode,
    CanvasPresetKey,
    CanvasWidgetKey,
} from '@/components/canvas/canvasTypes'

const route = useRoute()
const playerStore = usePlayerStore()
const tutorialStore = useTutorialPlayerStore()
const videoId = computed(() => (route.params.id as string | undefined) ?? 'v1')
const fallbackVideo: Video = videos[0] ?? {
    id: '',
    title: '',
    thumbnail: '',
    channel: { name: '', avatar: '' },
    views: '',
    publishedAt: '',
    duration: '',
    description: '',
    steps: [],
}
const video = computed(() => videos.find((item) => item.id === videoId.value) ?? fallbackVideo)

const generateId = (): string => Math.random().toString(36).slice(2, 9)
const CANVAS_LAYOUT_STORAGE_KEY = 'meow-canvas-layout'
const CANVAS_HUB_STORAGE_KEY = 'meow-canvas-hub-position'

function canvasWindow(key: CanvasWidgetKey): CanvasLayoutNode {
    return { type: 'window', id: generateId(), windowId: key }
}

const initialLayout: CanvasLayoutNode = {
    type: 'split',
    id: 'root-h',
    direction: 'horizontal',
    children: [
        {
            type: 'split',
            id: 'left-col-v',
            direction: 'vertical',
            children: [
                { type: 'window', id: 'player-win', windowId: 'player' },
                {
                    type: 'split',
                    id: 'bottom-row-h',
                    direction: 'horizontal',
                    children: [
                        { type: 'window', id: 'info-win', windowId: 'info' },
                        { type: 'window', id: 'notes-win', windowId: 'notes' },
                        { type: 'window', id: 'comments-win', windowId: 'comments' },
                    ],
                },
            ],
        },
        { type: 'window', id: 'tutorial-win', windowId: 'tutorial' },
    ],
}

function createPresetLayout(preset: CanvasPresetKey): CanvasLayoutNode {
    if (preset === 'immersive') return canvasWindow('player')

    if (preset === 'follow') {
        return {
            type: 'split',
            id: generateId(),
            direction: 'horizontal',
            sizes: [58, 42],
            children: [
                {
                    type: 'split',
                    id: generateId(),
                    direction: 'vertical',
                    sizes: [68, 32],
                    children: [canvasWindow('player'), canvasWindow('info')],
                },
                canvasWindow('tutorial'),
            ],
        }
    }

    if (preset === 'doing') {
        return {
            type: 'split',
            id: generateId(),
            direction: 'horizontal',
            sizes: [52, 48],
            children: [
                {
                    type: 'split',
                    id: generateId(),
                    direction: 'vertical',
                    sizes: [58, 42],
                    children: [canvasWindow('player'), canvasWindow('info')],
                },
                {
                    type: 'split',
                    id: generateId(),
                    direction: 'vertical',
                    sizes: [50, 50],
                    children: [canvasWindow('tutorial'), canvasWindow('notes')],
                },
            ],
        }
    }

    return {
        type: 'split',
        id: generateId(),
        direction: 'horizontal',
        sizes: [52, 48],
        children: [
            canvasWindow('tutorial'),
            {
                type: 'split',
                id: generateId(),
                direction: 'vertical',
                sizes: [62, 38],
                children: [canvasWindow('notes'), canvasWindow('player')],
            },
        ],
    }
}

function cloneLayout(node: CanvasLayoutNode): CanvasLayoutNode {
    return node.type === 'window'
        ? { ...node }
        : {
              ...node,
              sizes: node.sizes ? [...node.sizes] : undefined,
              children: node.children.map(cloneLayout),
          }
}

function isWidgetKey(value: unknown): value is CanvasWidgetKey {
    return ['player', 'tutorial', 'info', 'notes', 'comments'].includes(String(value))
}

function isLayoutNode(value: unknown): value is CanvasLayoutNode {
    if (!value || typeof value !== 'object') return false
    const node = value as Partial<CanvasLayoutNode>
    if (typeof node.id !== 'string') return false
    if (node.type === 'window') return isWidgetKey(node.windowId)
    if (node.type !== 'split') return false
    return (
        (node.direction === 'horizontal' || node.direction === 'vertical') &&
        Array.isArray(node.children) &&
        node.children.length > 0 &&
        node.children.every(isLayoutNode) &&
        (node.sizes === undefined ||
            (Array.isArray(node.sizes) && node.sizes.every((size) => typeof size === 'number')))
    )
}

function loadStoredLayout(): CanvasLayoutNode | null {
    const raw = localStorage.getItem(CANVAS_LAYOUT_STORAGE_KEY)
    if (!raw) return cloneLayout(initialLayout)
    try {
        const parsed: unknown = JSON.parse(raw)
        if (parsed === null) {
            return cloneLayout(initialLayout)
        }
        return isLayoutNode(parsed) ? parsed : cloneLayout(initialLayout)
    } catch {
        return cloneLayout(initialLayout)
    }
}

function loadHubPosition(): { x: number; y: number } {
    const fallback = { x: Math.max(24, window.innerWidth - 112), y: Math.max(24, window.innerHeight - 160) }
    const raw = localStorage.getItem(CANVAS_HUB_STORAGE_KEY)
    if (!raw) return fallback
    try {
        const parsed: unknown = JSON.parse(raw)
        if (
            parsed &&
            typeof parsed === 'object' &&
            typeof (parsed as { x?: unknown }).x === 'number' &&
            typeof (parsed as { y?: unknown }).y === 'number'
        ) {
            return parsed as { x: number; y: number }
        }
    } catch {
        return fallback
    }
    return fallback
}

const layout = ref<CanvasLayoutNode | null>(loadStoredLayout())
const activePane = ref<CanvasWidgetKey>('player')
const draggingNodeId = ref<string | null>(null)
const hubPosition = ref(loadHubPosition())
const activePage = ref(1)
const tldrMode = ref(false)
const tutorialHint = ref<string | null>(null)

function collectWidgets(node: CanvasLayoutNode | null, result = new Set<CanvasWidgetKey>()): Set<CanvasWidgetKey> {
    if (!node) return result
    if (node.type === 'window') {
        result.add(node.windowId)
        return result
    }
    node.children.forEach((child) => collectWidgets(child, result))
    return result
}

const openWidgets = computed(() => collectWidgets(layout.value))
const openWidgetList = computed(() => [...openWidgets.value])
const hasWorkspace = computed(() => layout.value !== null)

function findNode(node: CanvasLayoutNode | null, nodeId: string): CanvasLayoutNode | null {
    if (!node) return null
    if (node.id === nodeId) return node
    if (node.type === 'window') return null
    for (const child of node.children) {
        const found = findNode(child, nodeId)
        if (found) return found
    }
    return null
}

function findWidgetNode(node: CanvasLayoutNode | null, key: CanvasWidgetKey): CanvasLayoutNode | null {
    if (!node) return null
    if (node.type === 'window') return node.windowId === key ? node : null
    for (const child of node.children) {
        const found = findWidgetNode(child, key)
        if (found) return found
    }
    return null
}

function cloneWithId(node: CanvasLayoutNode, id: string): CanvasLayoutNode {
    return node.type === 'window' ? { ...node, id } : { ...node, id }
}

function removeNode(node: CanvasLayoutNode, nodeId: string): CanvasLayoutNode | null {
    if (node.id === nodeId) return null
    if (node.type === 'window') return node

    const children = node.children
        .map((child) => removeNode(child, nodeId))
        .filter((child): child is CanvasLayoutNode => Boolean(child))

    if (children.length === 0) return null
    if (children.length === 1) {
        const onlyChild = children[0]
        return onlyChild ?? null
    }
    return { ...node, children }
}

function splitDirectionForEdge(edge: CanvasDropEdge): 'horizontal' | 'vertical' {
    return edge === 'left' || edge === 'right' ? 'horizontal' : 'vertical'
}

function normalizeLayout(node: CanvasLayoutNode): CanvasLayoutNode {
    if (node.type === 'window') return node

    const children = node.children.map(normalizeLayout).flatMap((child) => {
        if (child.type === 'split' && child.direction === node.direction) {
            return child.children
        }
        return [child]
    })

    if (children.length === 1) {
        const onlyChild = children[0]
        return onlyChild ?? node
    }
    const sizes =
        node.sizes?.length === children.length
            ? node.sizes
            : Array.from({ length: children.length }, () => 100 / children.length)
    return { ...node, sizes, children }
}

function insertNode(
    node: CanvasLayoutNode,
    targetId: string,
    newNode: CanvasLayoutNode,
    edge: CanvasDropEdge,
): CanvasLayoutNode {
    if (node.id === targetId) {
        const direction = splitDirectionForEdge(edge)
        const newFirst = edge === 'top' || edge === 'left'
        const source = cloneWithId(newNode, generateId())
        const target = cloneWithId(node, generateId())
        return {
            type: 'split',
            id: generateId(),
            direction,
            sizes: [50, 50],
            children: newFirst ? [source, target] : [target, source],
        }
    }

    if (node.type === 'window') return node

    const directIndex = node.children.findIndex((child) => child.id === targetId)
    if (directIndex >= 0 && node.direction === splitDirectionForEdge(edge)) {
        const nextChildren = [...node.children]
        const source = cloneWithId(newNode, generateId())
        const insertIndex = edge === 'top' || edge === 'left' ? directIndex : directIndex + 1
        nextChildren.splice(insertIndex, 0, source)
        return {
            ...node,
            sizes: Array.from({ length: nextChildren.length }, () => 100 / nextChildren.length),
            children: nextChildren,
        }
    }

    return {
        ...node,
        children: node.children.map((child) => insertNode(child, targetId, newNode, edge)),
    }
}

function toggleWidget(key: CanvasWidgetKey): void {
    const existing = findWidgetNode(layout.value, key)
    if (existing && layout.value) {
        layout.value = removeNode(layout.value, existing.id)
        const nextActive = [...collectWidgets(layout.value)][0]
        if (activePane.value === key && nextActive) activePane.value = nextActive
        return
    }

    const newNode: CanvasLayoutNode = { type: 'window', id: generateId(), windowId: key }
    layout.value = layout.value
        ? {
              type: 'split',
              id: generateId(),
              direction: 'horizontal',
              sizes: [75, 25],
              children: [layout.value, newNode],
          }
        : newNode
    activePane.value = key
}

function handleDrop(payload: {
    sourceNodeId: string
    targetNodeId: string
    edge: CanvasDropEdge
}): void {
    if (!layout.value || payload.sourceNodeId === payload.targetNodeId) return

    const source = findNode(layout.value, payload.sourceNodeId)
    if (source?.type !== 'window') return

    const withoutSource = removeNode(layout.value, payload.sourceNodeId)
    if (!withoutSource) {
        layout.value = source
        return
    }

    if (!findNode(withoutSource, payload.targetNodeId)) return
    layout.value = normalizeLayout(insertNode(withoutSource, payload.targetNodeId, source, payload.edge))
    activePane.value = source.windowId
    draggingNodeId.value = null
}

function applyNodeSizes(
    node: CanvasLayoutNode,
    nodeId: string,
    sizes: number[],
): CanvasLayoutNode {
    if (node.type === 'window') return node
    if (node.id === nodeId) return { ...node, sizes: [...sizes] }
    return {
        ...node,
        children: node.children.map((child) => applyNodeSizes(child, nodeId, sizes)),
    }
}

function handleResize(payload: { nodeId: string; sizes: number[] }): void {
    if (!layout.value) return
    layout.value = applyNodeSizes(layout.value, payload.nodeId, payload.sizes)
}

function existingWindowIds(node: CanvasLayoutNode | null, result = new Map<CanvasWidgetKey, string>()): Map<CanvasWidgetKey, string> {
    if (!node) return result
    if (node.type === 'window') {
        result.set(node.windowId, node.id)
        return result
    }
    node.children.forEach((child) => existingWindowIds(child, result))
    return result
}

function injectExistingWindowIds(node: CanvasLayoutNode, ids: Map<CanvasWidgetKey, string>): CanvasLayoutNode {
    if (node.type === 'window') {
        return { ...node, id: ids.get(node.windowId) ?? node.id }
    }
    return { ...node, children: node.children.map((child) => injectExistingWindowIds(child, ids)) }
}

function applyPreset(key: CanvasPresetKey): void {
    const ids = existingWindowIds(layout.value)
    layout.value = injectExistingWindowIds(createPresetLayout(key), ids)
    const first = [...collectWidgets(layout.value)][0]
    if (first) activePane.value = first
}

watch(
    layout,
    (next) => {
        localStorage.setItem(CANVAS_LAYOUT_STORAGE_KEY, JSON.stringify(next))
    },
    { deep: true },
)

watch(hubPosition, (position) => {
    localStorage.setItem(CANVAS_HUB_STORAGE_KEY, JSON.stringify(position))
})

watch(
    () => tutorialStore.currentStepIndex,
    (index) => {
        activePage.value = index + 1
        tldrMode.value = false
    },
)

function setActivePage(page: number): void {
    activePage.value = page
    tutorialStore.currentStepIndex = page - 1
}

function seekTutorialStep(step: { order: number; timeStartMs: number | null }): void {
    if (typeof step.timeStartMs !== 'number') {
        tutorialHint.value = '当前步骤没有绑定视频时间'
        return
    }

    tutorialHint.value = null
    playerStore.requestSeek(step.timeStartMs, 'tutorial')
    tutorialStore.goToStepIndex(step.order - 1)
}

function backToCurrentPlaybackStep(): void {
    const step = findStepByTimeMs(tutorialStore.stepsForPlayer, playerStore.currentTimeMs)
    if (!step) {
        tutorialHint.value = '当前播放时间未匹配到步骤'
        return
    }

    tutorialHint.value = null
    tutorialStore.goToStepIndex(step.index)
}

onMounted(() => {
    void tutorialStore.loadMock()
})
</script>

<template>
    <div class="canvas-workspace">
        <main class="canvas-stage">
            <div v-if="hasWorkspace && layout" class="canvas-layout">
                <CanvasTileNode
                    :node="layout"
                    :active-pane="activePane"
                    :dragging-node-id="draggingNodeId"
                    @focus="activePane = $event"
                    @close="toggleWidget"
                    @drag-start="draggingNodeId = $event"
                    @drag-end="draggingNodeId = null"
                    @drop="handleDrop"
                    @resize="handleResize"
                >
                    <template #player>
                        <VideoPlayerPane />
                    </template>

                    <template #tutorial>
                        <v-alert
                            v-if="tutorialStore.compileError"
                            type="error"
                            variant="tonal"
                            density="compact"
                            class="canvas-tutorial-alert"
                        >
                            Line {{ tutorialStore.compileError.lineNumber }}:
                            {{ tutorialStore.compileError.message }}
                        </v-alert>
                        <v-alert
                            v-else-if="tutorialStore.stepTimeWarnings.length > 0"
                            type="warning"
                            variant="tonal"
                            density="compact"
                            class="canvas-tutorial-alert"
                        >
                            {{ tutorialStore.stepTimeWarnings[0] }}
                        </v-alert>
                        <v-alert
                            v-if="tutorialHint"
                            type="info"
                            variant="tonal"
                            density="compact"
                            class="canvas-tutorial-alert"
                        >
                            {{ tutorialHint }}
                        </v-alert>
                        <CanvasTutorialPane
                            :source="tutorialStore.rawMarkdown"
                            :current-time="playerStore.currentTimeMs / 1000"
                            :active-page="activePage"
                            :tldr-mode="tldrMode"
                            @update:active-page="setActivePage"
                            @update:tldr-mode="tldrMode = $event"
                            @seek-step="seekTutorialStep"
                            @back-to-current-step="backToCurrentPlaybackStep"
                        />
                    </template>

                    <template #info>
                        <CanvasInfoPane :video="video" />
                    </template>

                    <template #notes>
                        <CanvasNotesPane />
                    </template>

                    <template #comments>
                        <CanvasCommentsPane />
                    </template>
                </CanvasTileNode>
            </div>

            <div v-else class="canvas-empty">
                Workspace is empty. Open a widget from the floating hub.
            </div>
        </main>

        <CanvasFloatingHub
            v-model:position="hubPosition"
            :open-widgets="openWidgetList"
            @toggle="toggleWidget"
            @preset="applyPreset"
        />
    </div>
</template>

<style scoped>
.canvas-workspace {
    position: relative;
    display: flex;
    flex-direction: column;
    height: calc(100vh - var(--v-layout-top));
    overflow: hidden;
    background: rgb(var(--v-theme-background));
    color: rgb(var(--v-theme-on-background));
}

.canvas-stage {
    position: relative;
    flex: 1;
    min-height: 0;
    padding: 12px;
    overflow: hidden;
    background-image: radial-gradient(
        rgba(var(--v-theme-on-surface), 0.12) 1.5px,
        transparent 1.5px
    );
    background-size: 24px 24px;
}

.canvas-layout {
    width: 100%;
    height: 100%;
}

.canvas-empty {
    position: absolute;
    inset: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 14px;
    font-weight: 800;
}

.canvas-empty::before {
    content: '';
    position: absolute;
    z-index: -1;
    width: 360px;
    height: 88px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    border-radius: 999px;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 72%, transparent);
    box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
}

.canvas-tutorial-alert {
    margin: 10px 10px 0;
}

</style>
