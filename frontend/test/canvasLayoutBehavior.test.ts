import { mount } from '@vue/test-utils'
import { defineComponent, ref } from 'vue'
import { beforeEach, describe, expect, it } from 'vitest'

import { CANVAS_LAYOUT_STORAGE_KEY, defaultPaneStates } from '../src/composables/canvas/useCanvasPersistence'
import { useCanvasLayout } from '../src/composables/canvas/useCanvasLayout'
import { useFloatingPanes } from '../src/composables/canvas/useFloatingPanes'
import type { CanvasLayoutNode } from '../src/types/canvasLayout'

type PaneStates = ReturnType<typeof defaultPaneStates>

function windowNode(id: string, windowId: 'player' | 'tutorial' | 'info' | 'notes' | 'comments'): CanvasLayoutNode {
    return { type: 'window', id, windowId }
}

function splitNode(
    id: string,
    direction: 'horizontal' | 'vertical',
    sizes: number[],
    children: CanvasLayoutNode[],
): CanvasLayoutNode {
    return { type: 'split', id, direction, sizes, children }
}

function expectSizesClose(actual: number[] | undefined, expected: number[]): void {
    expect(actual).toBeDefined()
    if (!actual) throw new Error('Expected sizes to be defined')
    expect(actual).toHaveLength(expected.length)
    actual.forEach((size, index) => {
        expect(size).toBeCloseTo(expected[index] ?? 0, 5)
    })
}

describe('canvas layout local resizing behavior', () => {
    beforeEach(() => {
        localStorage.removeItem(CANVAS_LAYOUT_STORAGE_KEY)
    })

    it('preserves unrelated root column sizes when a drop changes only one branch', () => {
        const paneStates = ref(defaultPaneStates())
        const { layout, handleDrop } = useCanvasLayout(paneStates)

        layout.value = splitNode('root', 'horizontal', [30, 70], [
            windowNode('tutorial-win', 'tutorial'),
            splitNode('workspace-col', 'vertical', [60, 40], [
                windowNode('player-win', 'player'),
                windowNode('notes-win', 'notes'),
            ]),
        ])

        handleDrop({
            sourceNodeId: 'player-win',
            targetNodeId: 'notes-win',
            edge: 'left',
        })

        expect(layout.value.type).toBe('split')
        if (layout.value.type !== 'split') return

        expect(layout.value.children[0]).toMatchObject({ type: 'window', windowId: 'tutorial' })
        expect(layout.value.children[1].type).toBe('split')
        expectSizesClose(layout.value.sizes, [30, 70])

        const rightBranch = layout.value.children[1]
        expect(rightBranch.type).toBe('split')
        if (rightBranch.type !== 'split') return

        expect(rightBranch.direction).toBe('horizontal')
        expect(rightBranch.children.map((child) => (child.type === 'window' ? child.windowId : child.id))).toEqual([
            'player',
            'notes',
        ])
        expectSizesClose(rightBranch.sizes, [50, 50])
    })

    it('pins a floating pane without redistributing unrelated outer splits', () => {
        const Harness = defineComponent({
            setup(_, { expose }) {
                const paneStates = ref(defaultPaneStates())
                const layoutApi = useCanvasLayout(paneStates)
                const floatingApi = useFloatingPanes({
                    layout: layoutApi.layout,
                    activePane: layoutApi.activePane,
                    paneStates,
                    insertPaneToDefaultArea: layoutApi.insertPaneToDefaultArea,
                })

                expose({
                    paneStates,
                    layout: layoutApi.layout,
                    pinPane: floatingApi.pinPane,
                })

                return () => null
            },
        })

        const wrapper = mount(Harness)
        const exposed = wrapper.vm.$.exposed as {
            paneStates: { value: PaneStates }
            layout: ReturnType<typeof ref<CanvasLayoutNode | null>>
            pinPane: (key: 'notes') => void
        }

        exposed.layout.value = splitNode('root', 'horizontal', [25, 75], [
            windowNode('tutorial-win', 'tutorial'),
            splitNode('workspace-col', 'vertical', [60, 40], [
                windowNode('player-win', 'player'),
                windowNode('info-win', 'info'),
            ]),
        ])
        exposed.paneStates.value.notes.mode = 'floating'
        exposed.paneStates.value.notes.visible = true

        exposed.pinPane('notes')

        expect(exposed.layout.value.type).toBe('split')
        if (exposed.layout.value.type !== 'split') return

        expectSizesClose(exposed.layout.value.sizes, [25, 75])
        const leftBranch = exposed.layout.value.children[0]
        expect(leftBranch.type).toBe('split')
        if (leftBranch.type !== 'split') return

        expect(leftBranch.direction).toBe('horizontal')
        expect(leftBranch.children.map((child) => (child.type === 'window' ? child.windowId : child.id))).toEqual([
            'tutorial',
            'notes',
        ])
        expectSizesClose(leftBranch.sizes, [50, 50])
        expect(exposed.layout.value.children[1]).toMatchObject({ id: 'workspace-col' })
        expect(exposed.paneStates.value.notes.mode).toBe('pinned')
    })
})
