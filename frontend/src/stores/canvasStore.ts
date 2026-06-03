import { defineStore } from 'pinia'
import {
    createCanvasComment,
    getCanvasComments,
    getCanvasMyNote,
    getCanvasWorkspace,
    reportCanvasProgress,
    saveCanvasMyNote,
    toggleCanvasFavorite,
    toggleCanvasLike,
    toggleCanvasSubscribe,
} from '@/api/canvas/canvasRepository'
import type { CanvasCommentPage, CanvasNote, CanvasWorkspaceData } from '@/types/canvas'

export const useCanvasStore = defineStore('canvas', {
    state: () => ({
        tutorialId: 'rag-course-intro' as string | number,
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
        async loadWorkspace(tutorialId: string | number) {
            this.tutorialId = tutorialId
            this.loading = true
            this.error = null
            try {
                this.workspace = await getCanvasWorkspace(tutorialId)
            } catch (error) {
                this.workspace = null
                this.error = error instanceof Error ? error.message : '播放页数据加载失败'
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
            this.reportingProgress = true
            try {
                const progress = await reportCanvasProgress(this.tutorialId, input)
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
            } catch (error) {
                this.commentsError = error instanceof Error ? error.message : '评论加载失败'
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
            } catch (error) {
                this.myNote = null
                this.noteError = error instanceof Error ? error.message : '笔记加载失败'
            } finally {
                this.noteLoading = false
            }
        },
        async saveMyNote(content: string) {
            this.savingNote = true
            this.noteError = null
            try {
                this.myNote = await saveCanvasMyNote(this.tutorialId, {
                    content,
                    contentType: 'MARKDOWN',
                })
            } catch (error) {
                this.noteError = error instanceof Error ? error.message : '笔记保存失败'
                throw error
            } finally {
                this.savingNote = false
            }
        },
        async createComment(content: string, parentId?: string | number | null, rootId?: string | number | null) {
            this.postingComment = true
            this.commentsError = null
            try {
                await createCanvasComment(this.tutorialId, { content, parentId, rootId })
                await this.loadCanvasComments(this.tutorialId, this.comments?.page ?? 1, this.comments?.size ?? 20)
            } catch (error) {
                this.commentsError = error instanceof Error ? error.message : '评论发布失败'
                throw error
            } finally {
                this.postingComment = false
            }
        },
        async toggleLike() {
            if (!this.workspace?.viewerState) return
            const nextLiked = !this.workspace.viewerState.liked
            const result = await toggleCanvasLike(this.tutorialId, nextLiked)
            this.workspace.viewerState.liked = result.liked
            this.workspace.tutorial.stats.likeCount = result.likeCount
        },
        async toggleFavorite() {
            if (!this.workspace?.viewerState) return
            const nextFavorited = !this.workspace.viewerState.favorited
            const result = await toggleCanvasFavorite(this.tutorialId, nextFavorited)
            this.workspace.viewerState.favorited = result.favorited
            this.workspace.viewerState.saved = result.favorited
            this.workspace.tutorial.stats.favoriteCount = result.favoriteCount
            this.workspace.tutorial.stats.saveCount = result.favoriteCount
        },
        async toggleSubscribe() {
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
