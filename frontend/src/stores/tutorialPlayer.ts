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
                            this.stepTimeWarnings.push(`Step ${String(index + 1)} is missing a video time range.`)
                            return []
                        }
                        if (times.endMs <= times.startMs) {
                            this.stepTimeWarnings.push(
                                `Step ${String(index + 1)} end time must be after start time.`,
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
                    } catch (error) {
                        this.stepTimeWarnings.push(
                            `Step ${String(index + 1)} has an invalid time range: ${
                                error instanceof Error ? error.message : 'Unknown error'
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
                    this.loadError = error instanceof Error ? error.message : 'tutorial.md compile failed'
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
