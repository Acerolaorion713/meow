import { timestampToMilliseconds } from '@/utils/compiler/parser'

export interface TimedStepLike {
    startMs: number
    endMs: number
}

const HH_MM_SS_MS_RE = /^\d{2}:\d{2}:\d{2}\.\d{3}$/
const FLEX_TIMESTAMP_RE = /^(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)(?:\.(\d{1,3}))?$/

export function parseTimestampToMs(input: string): number {
    const value = input.trim()

    if (HH_MM_SS_MS_RE.test(value)) {
        return timestampToMilliseconds(value)
    }

    const matched = FLEX_TIMESTAMP_RE.exec(value)
    if (!matched) {
        throw new Error(`Invalid timestamp format: ${input}`)
    }

    const hours = matched[1] ? Number.parseInt(matched[1], 10) : 0
    const minutes = Number.parseInt(matched[2] ?? '0', 10)
    const seconds = Number.parseInt(matched[3] ?? '0', 10)
    const milliseconds = Number.parseInt((matched[4] ?? '0').padEnd(3, '0'), 10)

    return ((hours * 60 + minutes) * 60 + seconds) * 1000 + milliseconds
}

export function normalizeMs(value: unknown): number {
    const numberValue = typeof value === 'number' ? value : Number(value)
    if (!Number.isFinite(numberValue) || numberValue < 0) {
        return 0
    }

    return Math.floor(numberValue)
}

export function clampMs(ms: number, min: number, max: number): number {
    const safeMin = normalizeMs(min)
    const safeMax = Math.max(safeMin, normalizeMs(max))
    return Math.min(Math.max(normalizeMs(ms), safeMin), safeMax)
}

export function formatMs(ms: number): string {
    const totalSeconds = Math.floor(normalizeMs(ms) / 1000)
    const hours = Math.floor(totalSeconds / 3600)
    const minutes = Math.floor((totalSeconds % 3600) / 60)
    const seconds = totalSeconds % 60

    if (hours > 0) {
        return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
    }

    return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

export function findStepByTimeMs<T extends TimedStepLike>(
    steps: T[],
    currentTimeMs: number,
): T | null {
    const time = normalizeMs(currentTimeMs)
    const matched = steps.find((step) => time >= step.startMs && time < step.endMs)
    if (matched) {
        return matched
    }

    const lastStep = steps[steps.length - 1]
    if (lastStep && Math.abs(time - lastStep.endMs) <= 1000) {
        return lastStep
    }

    return null
}
