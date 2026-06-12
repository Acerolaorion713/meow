import { computed, ref, type Ref } from 'vue'
import { cloneLayout, initialLayout, loadStoredLayout } from '@/composables/canvas'
import type {
    CanvasDropEdge,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasPresetKey,
    CanvasWidgetKey,
} from '@/types/canvasLayout'
import { canvasWidgetKeys } from '@/types/canvasLayout'

const generateId = (): string => Math.random().toString(36).slice(2, 9)

function canvasWindow(key: CanvasWidgetKey): CanvasLayoutNode {
    return { type: 'window', id: generateId(), windowId: key }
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

export function collectWidgets(node: CanvasLayoutNode | null, result = new Set<CanvasWidgetKey>()): Set<CanvasWidgetKey> {
    if (!node) return result
    if (node.type === 'window') {
        result.add(node.windowId)
        return result
    }
    node.children.forEach((child) => collectWidgets(child, result))
    return result
}

export function findNode(node: CanvasLayoutNode | null, nodeId: string): CanvasLayoutNode | null {
    if (!node) return null
    if (node.id === nodeId) return node
    if (node.type === 'window') return null
    for (const child of node.children) {
        const found = findNode(child, nodeId)
        if (found) return found
    }
    return null
}

export function findWidgetNode(node: CanvasLayoutNode | null, key: CanvasWidgetKey): CanvasLayoutNode | null {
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

function equalSizes(count: number): number[] {
    return Array.from({ length: count }, () => 100 / count)
}

function normalizeSizes(sizes: number[] | undefined, count: number): number[] {
    if (count <= 0) return []
    if (!sizes || sizes.length !== count || sizes.some((size) => !Number.isFinite(size) || size < 0)) {
        return equalSizes(count)
    }

    const total = sizes.reduce((sum, size) => sum + size, 0)
    if (total <= 0) return equalSizes(count)
    return sizes.map((size) => (size / total) * 100)
}

export function removeNode(node: CanvasLayoutNode, nodeId: string): CanvasLayoutNode | null {
    if (node.id === nodeId) return null
    if (node.type === 'window') return node

    const currentSizes = normalizeSizes(node.sizes, node.children.length)
    const nextEntries = node.children
        .map((child, index) => ({ child: removeNode(child, nodeId), size: currentSizes[index] ?? 0 }))
        .filter((entry): entry is { child: CanvasLayoutNode; size: number } => Boolean(entry.child))
    const children = nextEntries.map((entry) => entry.child)

    if (children.length === 0) return null
    if (children.length === 1) {
        const onlyChild = children[0]
        return onlyChild ?? null
    }
    return {
        ...node,
        sizes: normalizeSizes(
            nextEntries.map((entry) => entry.size),
            nextEntries.length,
        ),
        children,
    }
}

function splitDirectionForEdge(edge: CanvasDropEdge): 'horizontal' | 'vertical' {
    return edge === 'left' || edge === 'right' ? 'horizontal' : 'vertical'
}

function normalizeLayout(node: CanvasLayoutNode): CanvasLayoutNode {
    if (node.type === 'window') return node

    const children = node.children.map(normalizeLayout)

    if (children.length === 1) {
        const onlyChild = children[0]
        return onlyChild ?? node
    }
    const sizes = normalizeSizes(node.sizes, children.length)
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
        const nextSizes = normalizeSizes(node.sizes, node.children.length)
        const source = cloneWithId(newNode, generateId())
        const insertIndex = edge === 'top' || edge === 'left' ? directIndex : directIndex + 1
        const targetSize = nextSizes[directIndex] ?? 100 / Math.max(node.children.length, 1)
        nextChildren.splice(insertIndex, 0, source)
        nextSizes.splice(directIndex, 1, targetSize / 2, targetSize / 2)
        return {
            ...node,
            sizes: nextSizes,
            children: nextChildren,
        }
    }

    return {
        ...node,
        children: node.children.map((child) => insertNode(child, targetId, newNode, edge)),
    }
}

function appendToRightmostColumn(node: CanvasLayoutNode, newNode: CanvasLayoutNode): CanvasLayoutNode {
    if (node.type === 'split' && node.direction === 'horizontal' && node.children.length > 0) {
        const lastIndex = node.children.length - 1
        return {
            ...node,
            children: node.children.map((child, index) =>
                index === lastIndex ? appendToRightmostColumn(child, newNode) : child,
            ),
        }
    }

    return {
        type: 'split',
        id: generateId(),
        direction: 'horizontal',
        sizes: [50, 50],
        children: [node, newNode],
    }
}

function applyNodeSizes(node: CanvasLayoutNode, nodeId: string, sizes: number[]): CanvasLayoutNode {
    if (node.type === 'window') return node
    if (node.id === nodeId) return { ...node, sizes: [...sizes] }
    return {
        ...node,
        children: node.children.map((child) => applyNodeSizes(child, nodeId, sizes)),
    }
}

function existingWindowIds(
    node: CanvasLayoutNode | null,
    result = new Map<CanvasWidgetKey, string>(),
): Map<CanvasWidgetKey, string> {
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

export function useCanvasLayout(paneStates: Ref<Record<CanvasWidgetKey, CanvasPaneState>>) {
    const layout = ref<CanvasLayoutNode | null>(loadStoredLayout())
    const activePane = ref<CanvasWidgetKey>('player')
    const draggingNodeId = ref<string | null>(null)
    const hasWorkspace = computed(() => layout.value !== null)

    function insertPaneToDefaultArea(key: CanvasWidgetKey): void {
        if (findWidgetNode(layout.value, key)) return
        const newNode: CanvasLayoutNode = { type: 'window', id: generateId(), windowId: key }
        layout.value = layout.value ? appendToRightmostColumn(layout.value, newNode) : newNode
        activePane.value = key
    }

    function closePane(key: CanvasWidgetKey): void {
        paneStates.value[key].visible = false
        const existing = findWidgetNode(layout.value, key)
        if (existing && layout.value) {
            layout.value = removeNode(layout.value, existing.id)
        }
        const nextActive = [...collectWidgets(layout.value)][0]
        if (activePane.value === key && nextActive) activePane.value = nextActive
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

    function handleResize(payload: { nodeId: string; sizes: number[] }): void {
        if (!layout.value) return
        layout.value = applyNodeSizes(layout.value, payload.nodeId, payload.sizes)
    }

    function applyPreset(key: CanvasPresetKey): void {
        const ids = existingWindowIds(layout.value)
        layout.value = injectExistingWindowIds(createPresetLayout(key), ids)
        const presetWidgets = collectWidgets(layout.value)
        for (const widgetKey of canvasWidgetKeys) {
            const pane = paneStates.value[widgetKey]
            pane.visible = presetWidgets.has(widgetKey)
            pane.mode = 'pinned'
            pane.floating.isMaximized = false
            pane.floating.restoreRect = null
            pane.floating.restoreMode = null
        }
        const first = [...presetWidgets][0]
        if (first) activePane.value = first
    }

    function resetLayout(): void {
        layout.value = cloneLayout(initialLayout)
    }

    return {
        layout,
        activePane,
        draggingNodeId,
        hasWorkspace,
        insertPaneToDefaultArea,
        closePane,
        handleDrop,
        handleResize,
        applyPreset,
        resetLayout,
    }
}
