/* eslint-disable vue/one-component-per-file */
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { computed, defineComponent } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { CanvasWorkspaceData } from '../src/types/canvas'

const mocks = vi.hoisted(() => ({
    getCanvasWorkspace: vi.fn(),
    getCanvasComments: vi.fn(),
    getCanvasMyNote: vi.fn(),
}))

vi.mock('@/api/canvas', () => ({
    getCanvasWorkspace: mocks.getCanvasWorkspace,
    getCanvasComments: mocks.getCanvasComments,
    getCanvasMyNote: mocks.getCanvasMyNote,
    createCanvasComment: vi.fn(),
    reportCanvasProgress: vi.fn(),
    saveCanvasMyNote: vi.fn(),
    toggleCanvasLike: vi.fn(),
    toggleCanvasSave: vi.fn(),
    toggleCanvasSubscribe: vi.fn(),
}))

function workspace(id: string | number): CanvasWorkspaceData {
    return {
        tutorial: {
            id,
            title: '公开教程',
            summary: 'summary',
            stats: { viewCount: 0, likeCount: 0, commentCount: 0, saveCount: 0, shareCount: 0 },
        },
        author: { id: 1, nickname: 'Author', followerCount: 0, followed: false },
        video: { id: 2, playbackType: 'HLS', playbackUrl: '/video.m3u8', durationMs: 1000 },
        source: {
            resourceId: 3,
            url: '/source.md',
            contentType: 'text/markdown',
            updatedAt: '2026-06-10T00:00:00Z',
        },
        tutorialSource: '---\n00:00:00.000 - 00:00:01.000\n---\n## Step 1\nHello',
        playerTracks: [],
        viewerState: { liked: false, saved: false, subscribed: false, lastPositionMs: 0, progressPercent: 0, currentStepIndex: null },
        progress: null,
    }
}

describe('canvas workspace failure state', () => {
    beforeEach(() => {
        setActivePinia(createPinia())
        vi.clearAllMocks()
    })

    it('clears workspace data and uses the unified error when loadWorkspace fails', async () => {
        const { useCanvasStore } = await import('../src/stores/canvasStore')
        const store = useCanvasStore()
        store.workspace = workspace(1)
        store.comments = { items: [], page: 1, size: 20, total: 0, hasNext: false, hasMore: false }
        store.myNote = { id: 1, tutorialId: 1, content: 'note', contentType: 'MARKDOWN', updatedAt: '2026-06-10T00:00:00Z' }
        mocks.getCanvasWorkspace.mockRejectedValueOnce(new Error('not found'))

        await store.loadWorkspace(1)

        expect(store.workspace).toBeNull()
        expect(store.comments).toBeNull()
        expect(store.myNote).toBeNull()
        expect(store.error).toBe('教程不存在、已下架或暂不可访问')
    })

    it('does not load comments or notes and resets player when workspace loading fails', async () => {
        const { useCanvasWorkspace } = await import('../src/composables/canvas/useCanvasWorkspace')
        const { useTutorialPlayerStore } = await import('../src/stores/tutorialPlayer')
        const tutorialStore = useTutorialPlayerStore()
        const resetSpy = vi.spyOn(tutorialStore, 'reset')
        mocks.getCanvasWorkspace.mockRejectedValueOnce(new Error('not found'))

        const Harness = defineComponent({
            props: { id: { type: String, required: true } },
            setup(props) {
                useCanvasWorkspace(computed(() => props.id))
                return () => null
            },
        })

        mount(Harness, { props: { id: '404' } })
        await flushPromises()

        expect(mocks.getCanvasWorkspace).toHaveBeenCalledWith('404')
        expect(mocks.getCanvasComments).not.toHaveBeenCalled()
        expect(mocks.getCanvasMyNote).not.toHaveBeenCalled()
        expect(resetSpy).toHaveBeenCalled()
    })

    it('loads comments and notes after a public workspace loads successfully', async () => {
        const { useCanvasWorkspace } = await import('../src/composables/canvas/useCanvasWorkspace')
        mocks.getCanvasWorkspace.mockResolvedValueOnce(workspace('100'))
        mocks.getCanvasComments.mockResolvedValueOnce({ items: [], page: 1, size: 20, total: 0, hasNext: false, hasMore: false })
        mocks.getCanvasMyNote.mockResolvedValueOnce(null)

        const Harness = defineComponent({
            props: { id: { type: String, required: true } },
            setup(props) {
                useCanvasWorkspace(computed(() => props.id))
                return () => null
            },
        })

        mount(Harness, { props: { id: '100' } })
        await flushPromises()

        expect(mocks.getCanvasWorkspace).toHaveBeenCalledWith('100')
        expect(mocks.getCanvasComments).toHaveBeenCalledWith('100', 1, 20)
        expect(mocks.getCanvasMyNote).toHaveBeenCalledWith('100')
    })
})
