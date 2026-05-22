import { defineStore } from 'pinia'
import { getCanvasWorkspace } from '@/api/canvas/canvasRepository'
import { parseDSL, TutorialCompileError } from '@/utils/compiler'
import { findStepByTimeMs, parseTimestampToMs } from '@/utils/time'
import type { CanvasWorkspaceData } from '@/types/canvas'

export interface TutorialManifest {
    id: string
    title: string
    video: {
        src: string
        type: string
        poster?: string
    }
    subtitles?: {
        label: string
        srclang: string
        src: string
        default?: boolean
    }[]
    tutorial: {
        src: string
    }
}

export interface PlayerTutorialStep {
    id: string
    index: number
    title: string
    startMs: number
    endMs: number
}

const STEP_TIME_RANGE_RE = /^\s*(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})\s*$/m

function extractStepTimes(step: { metaRaw: string; startMs?: number; endMs?: number }) {
    if (typeof step.startMs === 'number' && typeof step.endMs === 'number') {
        return { startMs: step.startMs, endMs: step.endMs }
    }

    const matched = STEP_TIME_RANGE_RE.exec(step.metaRaw)
    if (!matched?.[1] || !matched[2]) {
        return null
    }

    return {
        startMs: parseTimestampToMs(matched[1]),
        endMs: parseTimestampToMs(matched[2]),
    }
}

export const useTutorialPlayerStore = defineStore('tutorialPlayer', {
    state: () => ({
        manifest: null as TutorialManifest | null,
        rawMarkdown: '',
        stepsForPlayer: [] as PlayerTutorialStep[],
        currentStepIndex: 0,
        loadError: null as string | null,
        compileError: null as TutorialCompileError | null,
        stepTimeWarnings: [] as string[],
        tutorialReady: false,
    }),
    actions: {
        loadWorkspace(workspace: CanvasWorkspaceData) {
            this.manifest = {
                id: String(workspace.tutorial.id),
                title: workspace.tutorial.title,
                video: {
                    src: workspace.video.playbackUrl,
                    type: workspace.video.playbackType === 'HLS' ? 'application/x-mpegURL' : 'video/mp4',
                    poster: workspace.video.posterUrl ?? undefined,
                },
                subtitles: workspace.video.subtitles?.map((subtitle) => ({
                    label: subtitle.label,
                    srclang: subtitle.srclang,
                    src: subtitle.src,
                    default: subtitle.default,
                })),
                tutorial: {
                    src: '',
                },
            }
            this.compileError = null
            this.stepTimeWarnings = []
            this.stepsForPlayer = []
            this.tutorialReady = false
            this.loadError = null

            try {
                this.rawMarkdown = workspace.tutorialSource
                const steps = parseDSL(this.rawMarkdown)

                this.stepsForPlayer = steps.flatMap((step, index) => {
                    try {
                        const times = extractStepTimes(step)
                        if (!times) {
                            this.stepTimeWarnings.push(`Step ${String(index + 1)} 缺少视频时间段`)
                            return []
                        }
                        if (times.endMs <= times.startMs) {
                            this.stepTimeWarnings.push(`Step ${String(index + 1)} 的结束时间不晚于开始时间`)
                            return []
                        }

                        return [
                            {
                                id: step.id ?? `step-${String(index + 1)}`,
                                index,
                                title: step.title,
                                startMs: times.startMs,
                                endMs: times.endMs,
                            },
                        ]
                    } catch (error) {
                        this.stepTimeWarnings.push(
                            `Step ${String(index + 1)} 时间戳格式无效：${
                                error instanceof Error ? error.message : '未知错误'
                            }`,
                        )
                        return []
                    }
                })
            } catch (error) {
                this.rawMarkdown = ''
                if (error instanceof TutorialCompileError) {
                    this.compileError = error
                } else {
                    this.loadError = error instanceof Error ? error.message : 'tutorial.md 编译失败'
                }
            } finally {
                this.tutorialReady = true
            }
        },
        async loadMockManifest(src: string) {
            this.loadError = null
            try {
                const response = await fetch(src)
                if (!response.ok) {
                    throw new Error(`manifest.json 加载失败 (${String(response.status)})`)
                }
                this.manifest = (await response.json()) as TutorialManifest
            } catch (error) {
                this.manifest = null
                this.loadError = error instanceof Error ? error.message : 'manifest.json 加载失败'
            }
        },
        async loadMockTutorial() {
            this.compileError = null
            this.stepTimeWarnings = []
            this.stepsForPlayer = []
            this.tutorialReady = false

            if (!this.manifest) {
                return
            }

            try {
                const response = await fetch(this.manifest.tutorial.src)
                if (!response.ok) {
                    throw new Error(`tutorial.md 加载失败 (${String(response.status)})`)
                }
                this.rawMarkdown = await response.text()
                const steps = parseDSL(this.rawMarkdown)

                this.stepsForPlayer = steps.flatMap((step, index) => {
                    try {
                        const times = extractStepTimes(step)
                        if (!times) {
                            this.stepTimeWarnings.push(`Step ${String(index + 1)} 缺少视频时间段`)
                            return []
                        }
                        if (times.endMs <= times.startMs) {
                            this.stepTimeWarnings.push(`Step ${String(index + 1)} 的结束时间不晚于开始时间`)
                            return []
                        }

                        return [
                            {
                                id: step.id ?? `step-${String(index + 1)}`,
                                index,
                                title: step.title,
                                startMs: times.startMs,
                                endMs: times.endMs,
                            },
                        ]
                    } catch (error) {
                        this.stepTimeWarnings.push(
                            `Step ${String(index + 1)} 时间戳格式无效：${error instanceof Error ? error.message : '未知错误'
                            }`,
                        )
                        return []
                    }
                })
            } catch (error) {
                this.rawMarkdown = ''
                if (error instanceof TutorialCompileError) {
                    this.compileError = error
                } else {
                    this.loadError = error instanceof Error ? error.message : 'tutorial.md 加载失败'
                }
            } finally {
                this.tutorialReady = true
            }
        },
        async loadMock(src?: string) {
            if (src) {
                await this.loadMockManifest(src)
                await this.loadMockTutorial()
                return
            }
            const workspace = await getCanvasWorkspace(101)
            this.loadWorkspace(workspace)
        },
        goToStepIndex(index: number) {
            if (index < 0 || index >= this.stepsForPlayer.length) {
                return
            }
            this.currentStepIndex = index
        },
        goToStepByTime(currentTimeMs: number): PlayerTutorialStep | null {
            const step = findStepByTimeMs(this.stepsForPlayer, currentTimeMs)
            if (step) {
                this.currentStepIndex = step.index
            }
            return step
        },
    },
})
