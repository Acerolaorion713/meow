import { defineStore } from 'pinia'
import {
    createCanvasComment,
    getCanvasComments,
    getCanvasMyNote,
    getCanvasWorkspace,
    reportCanvasProgress,
    saveCanvasMyNote,
    toggleCanvasLike,
    toggleCanvasSave,
    toggleCanvasSubscribe,
} from '@/api/canvas'
import type { CanvasCommentPage, CanvasNote, CanvasWorkspaceData } from '@/types/canvas'

export const useCanvasStore = defineStore('canvas', {
    state: () => ({
        tutorialId: '' as string | number,
        mode: 'learning' as 'learning' | 'preview',
        readonly: false,
        disableProgress: false,
        disableInteractions: false,
        loading: false,
        commentsLoading: false,
        noteLoading: false,
        savingNote: false,
        postingComment: false,
        reportingProgress: false,
        error: null as string | null,
        commentsError: null as string | null,
        noteError: null as string | null,
        workspace: null as CanvasWorkspaceData | null,
        comments: null as CanvasCommentPage | null,
        myNote: null as CanvasNote | null,
    }),
    actions: {
        setContext(input: {
            tutorialId?: string | number
            mode?: 'learning' | 'preview'
            readonly?: boolean
            disableProgress?: boolean
            disableInteractions?: boolean
        }) {
            if (typeof input.tutorialId !== 'undefined') {
                this.tutorialId = input.tutorialId
            }
            this.mode = input.mode ?? 'learning'
            this.readonly = input.readonly ?? false
            this.disableProgress = input.disableProgress ?? false
            this.disableInteractions = input.disableInteractions ?? false
        },
        resetPreviewContext() {
            if (this.mode !== 'preview') return
            this.tutorialId = ''
            this.mode = 'learning'
            this.readonly = false
            this.disableProgress = false
            this.disableInteractions = false
            this.workspace = null
            this.comments = null
            this.myNote = null
            this.error = null
            this.commentsError = null
            this.noteError = null
        },
        async loadWorkspace(tutorialId: string | number) {
            this.setContext({ tutorialId, mode: 'learning' })
            this.loading = true
            this.error = null
            this.workspace = null
            this.comments = null
            this.myNote = null
            this.commentsError = null
            this.noteError = null
            try {
                this.workspace = await getCanvasWorkspace(tutorialId)
            } catch {
                this.workspace = null
                this.comments = null
                this.myNote = null
                this.error = '教程不存在、已下架或暂不可访问'
            } finally {
                this.loading = false
            }
        },
        async loadCanvasWorkspace(tutorialId: string | number) {
            await this.loadWorkspace(tutorialId)
        },
        async reportProgress(input: {
            lastPositionMs: number
            progressPercent: number
            currentStepIndex?: number | null
        }) {
            if (!this.tutorialId || String(this.tutorialId).trim() === '') return
            if (this.mode === 'preview' || this.readonly || this.disableProgress) return
            this.reportingProgress = true
            try {
                const progress = await reportCanvasProgress(this.tutorialId, input)
                if (!progress) return
                if (this.workspace?.viewerState) {
                    this.workspace.viewerState.lastPositionMs = progress.lastPositionMs
                    this.workspace.viewerState.progressPercent = progress.progressPercent
                    this.workspace.viewerState.currentStepIndex = progress.currentStepIndex
                }
                if (this.workspace) {
                    this.workspace.progress = {
                        lastPositionMs: progress.lastPositionMs,
                        progressPercent: progress.progressPercent,
                        currentStepIndex: progress.currentStepIndex,
                        currentTimeMs: progress.lastPositionMs,
                        lastStepIndex: progress.currentStepIndex ?? undefined,
                        updatedAt: progress.updatedAt ?? null,
                    }
                }
            } catch (error) {
                console.warn('Canvas progress report failed', error)
            } finally {
                this.reportingProgress = false
            }
        },
        async loadCanvasComments(tutorialId?: string | number, page = 1, size = 20) {
            const targetTutorialId = tutorialId ?? this.tutorialId
            this.commentsLoading = true
            this.commentsError = null
            try {
                this.comments = await getCanvasComments(targetTutorialId, page, size)
            } catch {
                this.commentsError = '评论加载失败，请稍后重试'
            } finally {
                this.commentsLoading = false
            }
        },
        async loadCanvasMyNote(tutorialId?: string | number) {
            const targetTutorialId = tutorialId ?? this.tutorialId
            this.noteLoading = true
            this.noteError = null
            try {
                this.myNote = await getCanvasMyNote(targetTutorialId)
            } catch {
                this.myNote = null
                this.noteError = '笔记加载失败，请稍后重试'
            } finally {
                this.noteLoading = false
            }
        },
        async saveMyNote(content: string) {
            if (this.readonly || this.disableInteractions || !this.tutorialId || String(this.tutorialId).trim() === '') {
                this.noteError = '预览模式不可操作'
                return
            }
            this.savingNote = true
            this.noteError = null
            try {
                this.myNote = await saveCanvasMyNote(this.tutorialId, {
                    content,
                    contentType: 'MARKDOWN',
                })
            } catch (error) {
                this.noteError = '笔记保存失败，请稍后重试'
                throw error
            } finally {
                this.savingNote = false
            }
        },
        async createComment(content: string, parentId?: string | number | null, rootId?: string | number | null) {
            if (this.readonly || this.disableInteractions || !this.tutorialId || String(this.tutorialId).trim() === '') {
                this.commentsError = '预览模式不可操作'
                return
            }
            this.postingComment = true
            this.commentsError = null
            try {
                await createCanvasComment(this.tutorialId, { content, parentId, rootId })
                await this.loadCanvasComments(this.tutorialId, this.comments?.page ?? 1, this.comments?.size ?? 20)
            } catch (error) {
                this.commentsError = '评论发布失败，请稍后重试'
                throw error
            } finally {
                this.postingComment = false
            }
        },
        async toggleLike() {
            if (this.readonly || this.disableInteractions || !this.tutorialId || String(this.tutorialId).trim() === '') return
            if (!this.workspace?.viewerState) return
            const nextLiked = !this.workspace.viewerState.liked
            const result = await toggleCanvasLike(this.tutorialId, nextLiked)
            this.workspace.viewerState.liked = result.liked
            this.workspace.tutorial.stats.likeCount = result.likeCount
        },
        async toggleSave() {
            if (this.readonly || this.disableInteractions || !this.tutorialId || String(this.tutorialId).trim() === '') return
            if (!this.workspace?.viewerState) return
            const nextSaved = !this.workspace.viewerState.saved
            const result = await toggleCanvasSave(this.tutorialId, nextSaved)
            this.workspace.viewerState.saved = result.saved
            this.workspace.tutorial.stats.saveCount = result.saveCount
        },
        async toggleSubscribe() {
            if (this.readonly || this.disableInteractions) return
            if (!this.workspace) return
            const current = this.workspace.author.subscribed ?? this.workspace.viewerState?.subscribed ?? false
            const next = !current
            const previousCount = this.workspace.author.subscriberCount ?? this.workspace.author.followerCount ?? 0
            this.workspace.author.subscribed = next
            this.workspace.author.followed = next
            this.workspace.author.subscriberCount = Math.max(0, previousCount + (next ? 1 : -1))
            this.workspace.author.followerCount = this.workspace.author.subscriberCount
            if (this.workspace.viewerState) this.workspace.viewerState.subscribed = next
            try {
                const result = await toggleCanvasSubscribe(this.workspace.author.id, next)
                this.workspace.author.subscribed = result.subscribed
                this.workspace.author.followed = result.subscribed
                this.workspace.author.subscriberCount = result.subscriberCount
                this.workspace.author.followerCount = result.subscriberCount
                if (this.workspace.viewerState) this.workspace.viewerState.subscribed = result.subscribed
            } catch (error) {
                this.workspace.author.subscribed = current
                this.workspace.author.followed = current
                this.workspace.author.subscriberCount = previousCount
                this.workspace.author.followerCount = previousCount
                if (this.workspace.viewerState) this.workspace.viewerState.subscribed = current
                throw error
            }
        },
    },
})
