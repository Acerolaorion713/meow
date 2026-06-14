import { computed, onBeforeUnmount, onMounted, ref, type Ref } from 'vue'
import { collectWidgets, findWidgetNode, removeNode } from '@/composables/canvas'
import {
    defaultFloatingRects,
    FLOATING_BASE_Z_INDEX,
    loadHubPosition,
} from '@/composables/canvas'
import type {
    CanvasFloatingRect,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasWidgetKey,
} from '@/types/canvasLayout'
import { canvasPaneMeta, canvasWidgetKeys } from '@/types/canvasLayout'

const FLOATING_MIN_VISIBLE_WIDTH = 72
const FLOATING_HEADER_HEIGHT = 38

function clamp(value: number, min: number, max: number): number {
    return Math.min(Math.max(value, min), Math.max(min, max))
}

export function useFloatingPanes(input: {
    layout: Ref<CanvasLayoutNode | null>
    activePane: Ref<CanvasWidgetKey>
    paneStates: Ref<Record<CanvasWidgetKey, CanvasPaneState>>
    insertPaneToDefaultArea: (key: CanvasWidgetKey) => boolean
    rememberPanePlacement?: (key: CanvasWidgetKey) => void
}) {
    const floatingBounds = ref({
        left: 8,
        top: 80,
        right: window.innerWidth - 8,
        bottom: window.innerHeight - 8,
    })
    const floatingZIndexCounter = ref(
        Math.max(
            FLOATING_BASE_Z_INDEX,
            ...canvasWidgetKeys.map((key) => input.paneStates.value[key].floating.zIndex),
        ),
    )
    const hubPosition = ref(loadHubPosition())

    const openWidgetList = computed(() => canvasWidgetKeys.filter((key) => input.paneStates.value[key].visible))
    const floatingPanes = computed(() =>
        canvasWidgetKeys
            .map((key) => input.paneStates.value[key])
            .filter((pane) => pane.visible && pane.mode === 'floating'),
    )

    function bringToFront(key: CanvasWidgetKey): void {
        floatingZIndexCounter.value += 1
        input.paneStates.value[key].floating.zIndex = floatingZIndexCounter.value
    }

    function clampFloatingRect(key: CanvasWidgetKey, rect: CanvasFloatingRect): CanvasFloatingRect {
        const meta = canvasPaneMeta[key]
        const availableWidth = Math.max(meta.minWidth, floatingBounds.value.right - floatingBounds.value.left)
        const availableHeight = Math.max(meta.minHeight, floatingBounds.value.bottom - floatingBounds.value.top)
        const width = clamp(rect.width, Math.min(meta.minWidth, availableWidth), availableWidth)
        const height = clamp(rect.height, Math.min(meta.minHeight, availableHeight), availableHeight)
        const x = clamp(
            rect.x,
            floatingBounds.value.left - width + FLOATING_MIN_VISIBLE_WIDTH,
            floatingBounds.value.right - FLOATING_MIN_VISIBLE_WIDTH,
        )
        const y = clamp(rect.y, floatingBounds.value.top, floatingBounds.value.bottom - FLOATING_HEADER_HEIGHT)
        return { ...rect, x, y, width, height }
    }

    function updateFloatingRect(key: CanvasWidgetKey, rect: Partial<CanvasFloatingRect>): void {
        input.paneStates.value[key].floating = clampFloatingRect(key, {
            ...input.paneStates.value[key].floating,
            ...rect,
            isMaximized: false,
            restoreRect: null,
            restoreMode: null,
        })
    }

    function openPane(key: CanvasWidgetKey): void {
        input.paneStates.value[key].visible = true
        if (input.paneStates.value[key].mode === 'floating') {
            bringToFront(key)
            return
        }
        const inserted = input.insertPaneToDefaultArea(key)
        if (!inserted) {
            input.paneStates.value[key].mode = 'floating'
            input.paneStates.value[key].floating = clampFloatingRect(key, input.paneStates.value[key].floating)
            bringToFront(key)
        }
    }

    function closePane(key: CanvasWidgetKey): void {
        input.rememberPanePlacement?.(key)
        input.paneStates.value[key].visible = false
        const existing = findWidgetNode(input.layout.value, key)
        if (existing && input.layout.value) {
            input.layout.value = removeNode(input.layout.value, existing.id)
        }
        const nextActive = [...collectWidgets(input.layout.value)][0]
        if (input.activePane.value === key && nextActive) input.activePane.value = nextActive
    }

    function toggleWidget(key: CanvasWidgetKey): void {
        if (input.paneStates.value[key].visible) {
            closePane(key)
            return
        }

        openPane(key)
    }

    function unpinPane(key: CanvasWidgetKey): void {
        input.rememberPanePlacement?.(key)
        const existing = findWidgetNode(input.layout.value, key)
        if (existing && input.layout.value) {
            input.layout.value = removeNode(input.layout.value, existing.id)
        }
        input.paneStates.value[key].visible = true
        input.paneStates.value[key].mode = 'floating'
        input.paneStates.value[key].floating = clampFloatingRect(key, input.paneStates.value[key].floating)
        bringToFront(key)
    }

    function pinPane(key: CanvasWidgetKey): void {
        input.paneStates.value[key].visible = true
        input.paneStates.value[key].mode = 'pinned'
        const inserted = input.insertPaneToDefaultArea(key)
        if (!inserted) {
            input.paneStates.value[key].mode = 'floating'
            bringToFront(key)
        }
    }

    function maximizePane(key: CanvasWidgetKey): void {
        const pane = input.paneStates.value[key]
        if (pane.floating.isMaximized) {
            const restoreRect = pane.floating.restoreRect
            const restoreMode = pane.floating.restoreMode
            pane.floating = clampFloatingRect(key, {
                ...pane.floating,
                ...(restoreRect ?? defaultFloatingRects[key]),
                isMaximized: false,
                restoreRect: null,
                restoreMode: null,
            })
            if (restoreMode === 'pinned') {
                pane.mode = 'pinned'
                pane.visible = true
                input.insertPaneToDefaultArea(key)
                return
            }
            pane.mode = 'floating'
            pane.visible = true
            bringToFront(key)
            return
        }

        const existing = findWidgetNode(input.layout.value, key)
        if (existing && input.layout.value) {
            input.rememberPanePlacement?.(key)
            input.layout.value = removeNode(input.layout.value, existing.id)
        }

        pane.visible = true
        pane.mode = 'floating'
        pane.floating = {
            ...pane.floating,
            x: floatingBounds.value.left,
            y: floatingBounds.value.top,
            width: floatingBounds.value.right - floatingBounds.value.left,
            height: floatingBounds.value.bottom - floatingBounds.value.top,
            isMaximized: true,
            restoreRect: {
                x: pane.floating.x,
                y: pane.floating.y,
                width: pane.floating.width,
                height: pane.floating.height,
            },
            restoreMode: existing ? 'pinned' : 'floating',
        }
        bringToFront(key)
    }

    function updateFloatingBounds(): void {
        const appBarBottom = document.querySelector<HTMLElement>('.app-topbar')?.getBoundingClientRect().bottom
        const topVar = getComputedStyle(document.documentElement).getPropertyValue('--v-layout-top')
        const fallbackTop = Number.parseFloat(topVar) || 72
        const top = typeof appBarBottom === 'number' && appBarBottom > 0 ? appBarBottom : fallbackTop
        floatingBounds.value = {
            left: 8,
            top,
            right: window.innerWidth - 8,
            bottom: window.innerHeight - 8,
        }

        for (const key of canvasWidgetKeys) {
            input.paneStates.value[key].floating = clampFloatingRect(key, input.paneStates.value[key].floating)
        }
    }

    onMounted(() => {
        updateFloatingBounds()
        window.addEventListener('resize', updateFloatingBounds)
    })

    onBeforeUnmount(() => {
        window.removeEventListener('resize', updateFloatingBounds)
    })

    return {
        floatingBounds,
        hubPosition,
        openWidgetList,
        floatingPanes,
        openPane,
        toggleWidget,
        closePane,
        bringToFront,
        updateFloatingRect,
        unpinPane,
        pinPane,
        maximizePane,
    }
}
