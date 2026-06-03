import { watch, type Ref } from 'vue'
import type {
    CanvasFloatingRect,
    CanvasHubPosition,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasWidgetKey,
} from '@/types/canvasLayout'
import { canvasWidgetKeys } from '@/types/canvasLayout'

export const CANVAS_LAYOUT_STORAGE_KEY = 'meow-canvas-layout'
export const CANVAS_PANES_STORAGE_KEY = 'meow-canvas-pane-states'
export const CANVAS_HUB_STORAGE_KEY = 'meow-canvas-hub-position'
export const FLOATING_BASE_Z_INDEX = 1000
const HUB_SIZE = 56
const HUB_MIN_Y = 80
const HUB_BOTTOM_GAP = 24
const HUB_SIDE_GAP = 24

function clamp(value: number, min: number, max: number): number {
    return Math.min(Math.max(value, min), Math.max(min, max))
}

function clampVerticalOffset(offset: number): number {
    const maxY = Math.max(HUB_MIN_Y, window.innerHeight - HUB_SIZE - HUB_BOTTOM_GAP)
    return clamp(offset, HUB_MIN_Y, maxY)
}

function clampHorizontalOffset(offset: number): number {
    const maxX = Math.max(HUB_SIDE_GAP, window.innerWidth - HUB_SIZE - HUB_SIDE_GAP)
    return clamp(offset, HUB_SIDE_GAP, maxX)
}

function clampHubPosition(position: CanvasHubPosition): CanvasHubPosition {
    if (position.edge === 'top' || position.edge === 'bottom') {
        return { edge: position.edge, offset: clampHorizontalOffset(position.offset) }
    }
    return { edge: position.edge, offset: clampVerticalOffset(position.offset) }
}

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

export function loadHubPosition(): CanvasHubPosition {
    const fallback: CanvasHubPosition = { edge: 'right', offset: clampVerticalOffset(window.innerHeight - 160) }
    const raw = localStorage.getItem(CANVAS_HUB_STORAGE_KEY)
    if (!raw) return fallback
    try {
        const parsed: unknown = JSON.parse(raw)
        if (parsed && typeof parsed === 'object') {
            const position = parsed as { edge?: unknown; side?: unknown; x?: unknown; y?: unknown; offset?: unknown }
            if (
                (position.edge === 'left' || position.edge === 'right' || position.edge === 'top' || position.edge === 'bottom') &&
                typeof position.offset === 'number'
            ) {
                return clampHubPosition({ edge: position.edge, offset: position.offset })
            }
            if ((position.side === 'left' || position.side === 'right') && typeof position.y === 'number') {
                return clampHubPosition({ edge: position.side, offset: position.y })
            }
            if (typeof position.x === 'number' && typeof position.y === 'number') {
                return clampHubPosition({
                    edge: position.x > window.innerWidth / 2 ? 'right' : 'left',
                    offset: position.y,
                })
            }
        }
    } catch {
        return fallback
    }
    return fallback
}

export function useCanvasPersistence(input: {
    layout: Ref<CanvasLayoutNode | null>
    paneStates: Ref<Record<CanvasWidgetKey, CanvasPaneState>>
    hubPosition: Ref<CanvasHubPosition>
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
