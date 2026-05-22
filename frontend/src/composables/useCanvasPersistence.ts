import { watch, type Ref } from 'vue'
import type {
    CanvasFloatingRect,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasWidgetKey,
} from '@/types/canvasLayout'
import { canvasWidgetKeys } from '@/types/canvasLayout'

export const CANVAS_LAYOUT_STORAGE_KEY = 'meow-canvas-layout'
export const CANVAS_PANES_STORAGE_KEY = 'meow-canvas-pane-states'
export const CANVAS_HUB_STORAGE_KEY = 'meow-canvas-hub-position'
export const FLOATING_BASE_Z_INDEX = 1000

export const initialLayout: CanvasLayoutNode = {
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

export const defaultFloatingRects: Record<CanvasWidgetKey, CanvasFloatingRect> = {
    player: {
        x: 96,
        y: 96,
        width: 640,
        height: 360,
        zIndex: FLOATING_BASE_Z_INDEX + 1,
        isMaximized: false,
        restoreRect: null,
        restoreMode: null,
    },
    tutorial: {
        x: 132,
        y: 88,
        width: 520,
        height: 640,
        zIndex: FLOATING_BASE_Z_INDEX + 2,
        isMaximized: false,
        restoreRect: null,
        restoreMode: null,
    },
    notes: {
        x: 180,
        y: 124,
        width: 420,
        height: 520,
        zIndex: FLOATING_BASE_Z_INDEX + 3,
        isMaximized: false,
        restoreRect: null,
        restoreMode: null,
    },
    comments: {
        x: 228,
        y: 156,
        width: 420,
        height: 520,
        zIndex: FLOATING_BASE_Z_INDEX + 4,
        isMaximized: false,
        restoreRect: null,
        restoreMode: null,
    },
    info: {
        x: 260,
        y: 108,
        width: 420,
        height: 280,
        zIndex: FLOATING_BASE_Z_INDEX + 5,
        isMaximized: false,
        restoreRect: null,
        restoreMode: null,
    },
}

export function cloneLayout(node: CanvasLayoutNode): CanvasLayoutNode {
    return node.type === 'window'
        ? { ...node }
        : {
              ...node,
              sizes: node.sizes ? [...node.sizes] : undefined,
              children: node.children.map(cloneLayout),
          }
}

function isWidgetKey(value: unknown): value is CanvasWidgetKey {
    return canvasWidgetKeys.includes(value as CanvasWidgetKey)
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

export function loadStoredLayout(): CanvasLayoutNode | null {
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

export function defaultPaneStates(): Record<CanvasWidgetKey, CanvasPaneState> {
    return Object.fromEntries(
        canvasWidgetKeys.map((key) => [
            key,
            {
                id: key,
                visible: true,
                mode: 'pinned',
                floating: { ...defaultFloatingRects[key] },
            },
        ]),
    ) as Record<CanvasWidgetKey, CanvasPaneState>
}

type StoredFloatingRect = Pick<CanvasFloatingRect, 'x' | 'y' | 'width' | 'height' | 'zIndex'> &
    Partial<Omit<CanvasFloatingRect, 'x' | 'y' | 'width' | 'height' | 'zIndex'>>

function isFloatingRect(value: unknown): value is StoredFloatingRect {
    if (!value || typeof value !== 'object') return false
    const rect = value as Partial<CanvasFloatingRect>
    return ['x', 'y', 'width', 'height', 'zIndex'].every(
        (key) => typeof rect[key as keyof CanvasFloatingRect] === 'number',
    )
}

function mergeFloatingRect(key: CanvasWidgetKey, value: unknown): CanvasFloatingRect {
    const fallback = defaultFloatingRects[key]
    if (!isFloatingRect(value)) return { ...fallback }
    const rect = value
    const restore = rect.restoreRect
    const hasRestore =
        restore &&
        typeof restore === 'object' &&
        typeof restore.x === 'number' &&
        typeof restore.y === 'number' &&
        typeof restore.width === 'number' &&
        typeof restore.height === 'number'

    return {
        x: rect.x,
        y: rect.y,
        width: rect.width,
        height: rect.height,
        zIndex: rect.zIndex,
        isMaximized: rect.isMaximized === true,
        restoreRect: hasRestore
            ? {
                  x: restore.x,
                  y: restore.y,
                  width: restore.width,
                  height: restore.height,
              }
            : null,
        restoreMode: rect.restoreMode === 'pinned' || rect.restoreMode === 'floating' ? rect.restoreMode : null,
    }
}

export function loadPaneStates(): Record<CanvasWidgetKey, CanvasPaneState> {
    const fallback = defaultPaneStates()
    const raw = localStorage.getItem(CANVAS_PANES_STORAGE_KEY)
    if (!raw) return fallback

    try {
        const parsed: unknown = JSON.parse(raw)
        if (!parsed || typeof parsed !== 'object') return fallback
        const source = parsed as Record<string, Partial<CanvasPaneState>>
        for (const key of canvasWidgetKeys) {
            const stored = source[key]
            if (!stored) continue
            fallback[key] = {
                id: key,
                visible: typeof stored.visible === 'boolean' ? stored.visible : fallback[key].visible,
                mode: stored.mode === 'floating' ? 'floating' : 'pinned',
                floating: mergeFloatingRect(key, stored.floating),
            }
        }
    } catch {
        return fallback
    }

    return fallback
}

export function loadHubPosition(): { x: number; y: number } {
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

export function useCanvasPersistence(input: {
    layout: Ref<CanvasLayoutNode | null>
    paneStates: Ref<Record<CanvasWidgetKey, CanvasPaneState>>
    hubPosition: Ref<{ x: number; y: number }>
}) {
    watch(
        input.layout,
        (next) => {
            localStorage.setItem(CANVAS_LAYOUT_STORAGE_KEY, JSON.stringify(next))
        },
        { deep: true },
    )

    watch(
        input.paneStates,
        (next) => {
            localStorage.setItem(CANVAS_PANES_STORAGE_KEY, JSON.stringify(next))
        },
        { deep: true },
    )

    watch(input.hubPosition, (position) => {
        localStorage.setItem(CANVAS_HUB_STORAGE_KEY, JSON.stringify(position))
    })
}
