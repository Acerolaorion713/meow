import { onBeforeUnmount } from 'vue'
import { clampMs, normalizeMs } from '@/utils/time'

export interface LocalPlaybackProgress {
    tutorialId: string
    currentTimeMs: number
    updatedAt: number
}

type TutorialIdSource = string | (() => string)

function resolveTutorialId(tutorialId: TutorialIdSource): string {
    return typeof tutorialId === 'function' ? tutorialId() : tutorialId
}

function storageKey(tutorialId: TutorialIdSource): string {
    return `meow:canvas:progress:${resolveTutorialId(tutorialId)}`
}

export function useLocalPlaybackProgress(tutorialId: TutorialIdSource) {
    let lastSavedAt = 0

    function load(durationMs?: number): LocalPlaybackProgress | null {
        const resolvedTutorialId = resolveTutorialId(tutorialId)
        if (!resolvedTutorialId) {
            return null
        }
        try {
            const raw = localStorage.getItem(storageKey(tutorialId))
            if (!raw) {
                return null
            }

            const parsed = JSON.parse(raw) as Partial<LocalPlaybackProgress>
            if (parsed.tutorialId !== resolvedTutorialId || typeof parsed.currentTimeMs !== 'number') {
                return null
            }

            const currentTimeMs =
                typeof durationMs === 'number' && durationMs > 0
                    ? clampMs(parsed.currentTimeMs, 0, durationMs)
                    : normalizeMs(parsed.currentTimeMs)

            return {
                tutorialId: resolvedTutorialId,
                currentTimeMs,
                updatedAt: typeof parsed.updatedAt === 'number' ? parsed.updatedAt : 0,
            }
        } catch {
            return null
        }
    }

    function save(currentTimeMs: number): void {
        const resolvedTutorialId = resolveTutorialId(tutorialId)
        if (!resolvedTutorialId) {
            return
        }
        const payload: LocalPlaybackProgress = {
            tutorialId: resolvedTutorialId,
            currentTimeMs: normalizeMs(currentTimeMs),
            updatedAt: Date.now(),
        }
        localStorage.setItem(storageKey(tutorialId), JSON.stringify(payload))
        lastSavedAt = payload.updatedAt
    }

    function saveThrottled(currentTimeMs: number, intervalMs = 5000): void {
        if (Date.now() - lastSavedAt < intervalMs) {
            return
        }
        save(currentTimeMs)
    }

    function bindBeforeUnload(getCurrentTimeMs: () => number): void {
        const handler = (): void => {
            save(getCurrentTimeMs())
        }
        window.addEventListener('beforeunload', handler)
        onBeforeUnmount(() => {
            window.removeEventListener('beforeunload', handler)
        })
    }

    return {
        load,
        save,
        saveThrottled,
        bindBeforeUnload,
    }
}
