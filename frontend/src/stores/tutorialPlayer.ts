import { defineStore } from 'pinia'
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
        kind?: 'subtitles' | 'captions'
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

function formatStepLabel(step: { title?: string }, index: number): string {
    return `第 ${String(index + 1)} 步${step.title ? `《${step.title}》` : ''}`
}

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
        reset() {
            this.manifest = null
            this.rawMarkdown = ''
            this.stepsForPlayer = []
            this.currentStepIndex = 0
            this.loadError = null
            this.compileError = null
            this.stepTimeWarnings = []
            this.tutorialReady = false
        },
        loadWorkspace(workspace: CanvasWorkspaceData) {
            this.manifest = {
                id: String(workspace.tutorial.id),
                title: workspace.tutorial.title,
                video: {
                    src: workspace.video.playbackUrl,
                    type: workspace.video.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4',
                    poster: workspace.video.posterUrl ?? undefined,
                },
                subtitles: workspace.video.subtitles?.map((subtitle) => ({
                    kind: subtitle.kind,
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
                            this.stepTimeWarnings.push(`${formatStepLabel(step, index)}缺少视频时间范围。请在对应元信息块中添加 HH:mm:ss.SSS - HH:mm:ss.SSS。`)
                            return []
                        }
                        if (times.endMs < times.startMs) {
                            this.stepTimeWarnings.push(
                                `${formatStepLabel(step, index)}的时间戳不合法：结束时间早于开始时间。请将结束时间调整为大于或等于开始时间。`,
                            )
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
                    } catch {
                        this.stepTimeWarnings.push(`${formatStepLabel(step, index)}的时间戳无法解析。请使用 HH:mm:ss.SSS - HH:mm:ss.SSS 格式。`)
                        return []
                    }
                })
            } catch (error) {
                this.rawMarkdown = ''
                if (error instanceof TutorialCompileError) {
                    this.compileError = new TutorialCompileError(error.message, error.lineNumber)
                } else {
                    this.loadError = '教程内容解析失败，请检查 Markdown 格式。'
                }
            } finally {
                this.tutorialReady = true
            }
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
