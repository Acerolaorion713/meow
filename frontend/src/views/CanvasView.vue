<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import tutorialSource from '@/assets/testMd.md?raw'
import { videos, type Video } from '@/data/videos'
import CanvasTileNode from '@/components/canvas/CanvasTileNode.vue'
import CanvasVideoPlayer from '@/components/canvas/CanvasVideoPlayer.vue'
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import CanvasInfoPane from '@/components/canvas/CanvasInfoPane.vue'
import CanvasNotesPane from '@/components/canvas/CanvasNotesPane.vue'
import CanvasCommentsPane from '@/components/canvas/CanvasCommentsPane.vue'
import type { CanvasDropEdge, CanvasLayoutNode, CanvasWidgetKey } from '@/components/canvas/canvasTypes'

const route = useRoute()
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

const layout = ref<CanvasLayoutNode | null>(initialLayout)
const activePane = ref<CanvasWidgetKey>('player')
const draggingNodeId = ref<string | null>(null)
const currentTime = ref(0)
const isPlaying = ref(false)
const duration = ref(180)
const activePage = ref(1)
const tldrMode = ref(false)
let playbackTimer: ReturnType<typeof setInterval> | null = null

const dockButtons: Array<{ key: CanvasWidgetKey; label: string; icon: string; notify?: boolean }> = [
    { key: 'player', label: 'Video', icon: 'mdi-video' },
    { key: 'tutorial', label: 'Tutorial', icon: 'mdi-file-document-outline' },
    { key: 'info', label: 'Info', icon: 'mdi-information-outline' },
    { key: 'notes', label: 'Notes', icon: 'mdi-notebook-edit-outline' },
    { key: 'comments', label: 'Comments', icon: 'mdi-message-text-outline', notify: true },
]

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
const hasWorkspace = computed(() => layout.value !== null)

function isOpen(key: CanvasWidgetKey): boolean {
    return openWidgets.value.has(key)
}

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
    if (children.length === 1) return children[0]!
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

    if (children.length === 1) return children[0]!
    return { ...node, children }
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
        return { ...node, children: nextChildren }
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
    if (!source || source.type !== 'window') return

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

function stopPlaybackTimer(): void {
    if (!playbackTimer) return
    clearInterval(playbackTimer)
    playbackTimer = null
}

watch(
    isPlaying,
    (playing) => {
        stopPlaybackTimer()
        if (!playing) return

        playbackTimer = setInterval(() => {
            const end = duration.value || 180
            if (currentTime.value >= end) {
                currentTime.value = end
                isPlaying.value = false
                return
            }
            currentTime.value += 1
        }, 1000)
    },
    { immediate: true },
)

onBeforeUnmount(stopPlaybackTimer)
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
                >
                    <template #player>
                        <CanvasVideoPlayer
                            :video="video"
                            :current-time="currentTime"
                            :is-playing="isPlaying"
                            :duration="duration"
                            @update:current-time="currentTime = $event"
                            @update:is-playing="isPlaying = $event"
                            @update:duration="duration = $event"
                        />
                    </template>

                    <template #tutorial>
                        <CanvasTutorialPane
                            :source="tutorialSource"
                            :current-time="currentTime"
                            :active-page="activePage"
                            :tldr-mode="tldrMode"
                            @update:active-page="activePage = $event"
                            @update:tldr-mode="tldrMode = $event"
                            @seek="currentTime = $event"
                            @play="isPlaying = true"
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
                Workspace is empty. Open a widget from the dock.
            </div>
        </main>

        <footer class="canvas-dock">
            <div class="canvas-dock__label">Workspace</div>
            <v-btn
                v-for="button in dockButtons"
                :key="button.key"
                class="canvas-dock__button"
                :class="{ 'canvas-dock__button--active': isOpen(button.key) }"
                variant="text"
                rounded="pill"
                size="small"
                @click="toggleWidget(button.key)"
            >
                <span v-if="button.notify && !isOpen(button.key)" class="canvas-dock__notify" />
                <v-icon
                    :icon="button.icon"
                    size="16"
                    :class="{ 'canvas-dock__icon--active': isOpen(button.key) }"
                />
                <span>{{ button.label }}</span>
            </v-btn>
        </footer>
    </div>
</template>

<style scoped>
.canvas-workspace {
    display: flex;
    flex-direction: column;
    height: calc(100vh - var(--v-layout-top));
    overflow: hidden;
    background: #f3f4f6;
    color: #111827;
}

.canvas-stage {
    position: relative;
    flex: 1;
    min-height: 0;
    padding: 12px;
    overflow: hidden;
    background-image: radial-gradient(#e5e7eb 1.5px, transparent 1.5px);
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
    color: #9ca3af;
    font-size: 14px;
    font-weight: 800;
}

.canvas-empty::before {
    content: '';
    position: absolute;
    z-index: -1;
    width: 360px;
    height: 88px;
    border: 1px solid #e5e7eb;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.55);
    box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
}

.canvas-dock {
    position: relative;
    z-index: 2;
    display: flex;
    height: 56px;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 0 16px;
    flex-shrink: 0;
    border-top: 1px solid #e5e7eb;
    background: #fff;
    box-shadow: 0 -4px 20px rgba(0, 0, 0, 0.02);
}

.canvas-dock__label {
    position: absolute;
    left: 16px;
    color: #9ca3af;
    font-size: 12px;
    font-weight: 800;
    letter-spacing: 0.08em;
    text-transform: uppercase;
}

.canvas-dock__button {
    position: relative;
    height: 32px;
    border: 2px solid transparent;
    color: #6b7280;
    font-size: 12px;
    font-weight: 800;
}

.canvas-dock__button:hover {
    background: #f9fafb;
    color: #111827;
}

.canvas-dock__button :deep(.v-btn__content) {
    gap: 8px;
}

.canvas-dock__button--active {
    border-color: rgb(var(--v-theme-primary));
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 9%, white);
    color: rgb(var(--v-theme-primary));
    box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
}

.canvas-dock__icon--active {
    color: rgb(var(--v-theme-primary));
}

.canvas-dock__notify {
    position: absolute;
    top: -3px;
    right: -2px;
    width: 10px;
    height: 10px;
    border: 2px solid #fff;
    border-radius: 50%;
    background: #ef4444;
}

@media (max-width: 960px) {
    .canvas-dock {
        justify-content: flex-start;
        overflow-x: auto;
    }

    .canvas-dock__label {
        display: none;
    }

    .canvas-dock__button {
        flex: 0 0 auto;
    }
}
</style>
