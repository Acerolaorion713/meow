import { defineStore } from 'pinia'
import { clampMs, normalizeMs } from '@/utils/time'

export type SeekSource = 'timeline' | 'plyr' | 'tutorial' | 'restore' | null

export const usePlayerStore = defineStore('player', {
    state: () => ({
        currentTimeMs: 0,
        durationMs: 0,
        playing: false,
        loading: false,
        pendingSeekMs: null as number | null,
        lastSeekSource: null as SeekSource,
        playerError: null as string | null,
    }),
    actions: {
        setCurrentTimeMs(ms: number) {
            this.currentTimeMs = this.durationMs > 0 ? clampMs(ms, 0, this.durationMs) : normalizeMs(ms)
        },
        setDurationMs(ms: number) {
            this.durationMs = normalizeMs(ms)
            if (this.durationMs > 0) {
                this.currentTimeMs = clampMs(this.currentTimeMs, 0, this.durationMs)
            }
        },
        requestSeek(ms: number, source: SeekSource = null) {
            this.pendingSeekMs = this.durationMs > 0 ? clampMs(ms, 0, this.durationMs) : normalizeMs(ms)
            this.lastSeekSource = source
        },
        markNativeSeek() {
            this.lastSeekSource = 'plyr'
        },
        clearPendingSeek() {
            this.pendingSeekMs = null
        },
        setPlaying(playing: boolean) {
            this.playing = playing
        },
        setLoading(loading: boolean) {
            this.loading = loading
        },
        setError(error: string | null) {
            this.playerError = error
        },
    },
})
