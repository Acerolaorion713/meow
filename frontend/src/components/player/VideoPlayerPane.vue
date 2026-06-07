<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import PlyrPlayer, { type PlayerStepMarker } from '@/components/player/PlyrPlayer.vue'
import { useLocalPlaybackProgress } from '@/composables/canvas'
import { useCanvasStore } from '@/stores/canvasStore'
import { usePlayerStore } from '@/stores/player'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import { formatMs } from '@/utils/time'

const props = defineProps<{
    mode?: 'learning' | 'preview'
    readonly?: boolean
    disableProgress?: boolean
}>()

const canvasStore = useCanvasStore()
const playerStore = usePlayerStore()
const tutorialStore = useTutorialPlayerStore()
const playerRef = ref<{ play: () => void } | null>(null)
const restoredMessage = ref<string | null>(null)
const hasRestored = ref(false)
let restoredMessageTimer: ReturnType<typeof window.setTimeout> | null = null
let restoreAutoPlayTimer: ReturnType<typeof window.setTimeout> | null = null
let lastProgressReportAt = 0

const manifest = computed(() => tutorialStore.manifest)
const playerReady = computed(() => Boolean(manifest.value?.video.src) && tutorialStore.tutorialReady)
const shouldReportProgress = computed(() => !props.readonly && !props.disableProgress && props.mode !== 'preview')
const videoStatusMessage = computed(() => {
    if (playerReady.value) return null
    if (canvasStore.loading) return '正在加载播放器资源'
    const workspace = canvasStore.workspace
    if (!workspace) return '暂无可播放视频'
    if (!workspace.video.playbackUrl) return '视频尚未就绪，请稍后再试'
    return '暂无可播放视频'
})
const playerStepMarkers = computed<PlayerStepMarker[]>(() =>
    tutorialStore.stepsForPlayer.map((step) => ({
        id: step.id,
        index: step.index,
        startMs: step.startMs,
        label: step.title,
    })),
)
const progress = useLocalPlaybackProgress(() => manifest.value?.id ?? '')

progress.bindBeforeUnload(() => playerStore.currentTimeMs)

function clearRestoreAutoPlayTimer(): void {
    if (!restoreAutoPlayTimer) {
        return
    }

    window.clearTimeout(restoreAutoPlayTimer)
    restoreAutoPlayTimer = null
}

watch(
    () => manifest.value?.id ?? '',
    () => {
        clearRestoreAutoPlayTimer()
        hasRestored.value = false
        restoredMessage.value = null
        lastProgressReportAt = 0
        playerStore.clearPendingSeek()
        playerStore.lastSeekSource = null
        playerStore.setError(null)
        playerStore.setPlaying(false)
        playerStore.setDurationMs(0)
        playerStore.setCurrentTimeMs(0)
    },
)

function handleMarkerSelect(marker: PlayerStepMarker): void {
    playerStore.requestSeek(marker.startMs, 'timeline')
    tutorialStore.goToStepIndex(marker.index)
}

function handleSeeked(currentTimeMs: number): void {
    playerStore.setCurrentTimeMs(currentTimeMs)
    progress.save(currentTimeMs)

    if (playerStore.lastSeekSource) {
        tutorialStore.goToStepByTime(currentTimeMs)
        playerStore.lastSeekSource = null
    }
}

function handleSeeking(): void {
    if (!playerStore.lastSeekSource) {
        playerStore.markNativeSeek()
    }
}

function handleLoadedMetadata(): void {
    const tutorialId = manifest.value?.id ?? ''
    const snapshot = tutorialId ? playerStore.getPlaybackSnapshot(tutorialId) : null
    if (snapshot && snapshot.currentTimeMs > 0) {
        playerStore.clearPlaybackSnapshot(snapshot.tutorialId)
        hasRestored.value = true
        playerStore.requestSeek(snapshot.currentTimeMs, 'restore')
        if (snapshot.playing) {
            clearRestoreAutoPlayTimer()
            restoreAutoPlayTimer = window.setTimeout(() => {
                playerRef.value?.play()
                restoreAutoPlayTimer = null
            }, 0)
        }
        return
    }

    if (hasRestored.value) {
        return
    }

    const apiProgress = canvasStore.workspace?.viewerState
    if (apiProgress && apiProgress.lastPositionMs > 0) {
        hasRestored.value = true
        restoredMessage.value = `Restored playback position ${formatMs(apiProgress.lastPositionMs)}`
        playerStore.requestSeek(apiProgress.lastPositionMs, 'restore')
        return
    }

    const saved = progress.load(playerStore.durationMs)
    if (!saved || saved.currentTimeMs <= 0) {
        hasRestored.value = true
        return
    }

    hasRestored.value = true
    restoredMessage.value = `Restored playback position ${formatMs(saved.currentTimeMs)}`
    playerStore.requestSeek(saved.currentTimeMs, 'restore')
}

watch(
    () => playerStore.currentTimeMs,
    (currentTimeMs) => {
        if (playerStore.playing) {
            progress.saveThrottled(currentTimeMs)
            const now = Date.now()
            if (now - lastProgressReportAt >= 10000) {
                lastProgressReportAt = now
                if (!shouldReportProgress.value) return
                void canvasStore.reportProgress({
                    lastPositionMs: currentTimeMs,
                    progressPercent: playerStore.durationMs > 0 ? currentTimeMs / playerStore.durationMs : 0,
                    currentStepIndex: tutorialStore.currentStepIndex,
                })
            }
        }
    },
)

watch(restoredMessage, (message) => {
    if (restoredMessageTimer) {
        window.clearTimeout(restoredMessageTimer)
        restoredMessageTimer = null
    }

    if (!message) {
        return
    }

    restoredMessageTimer = window.setTimeout(() => {
        restoredMessage.value = null
        restoredMessageTimer = null
    }, 3200)
})

onBeforeUnmount(() => {
    clearRestoreAutoPlayTimer()
    if (manifest.value?.id) {
        playerStore.setPlaybackSnapshot({
            tutorialId: manifest.value.id,
            currentTimeMs: playerStore.currentTimeMs,
            durationMs: playerStore.durationMs,
            playing: playerStore.playing,
        })
    }
    if (restoredMessageTimer) {
        window.clearTimeout(restoredMessageTimer)
    }
    if (!shouldReportProgress.value) return
    void canvasStore.reportProgress({
        lastPositionMs: playerStore.currentTimeMs,
        progressPercent: playerStore.durationMs > 0 ? playerStore.currentTimeMs / playerStore.durationMs : 0,
        currentStepIndex: tutorialStore.currentStepIndex,
    })
})
</script>

<template>
    <section class="video-player-pane">
        <v-alert
            v-if="tutorialStore.loadError"
            type="error"
            variant="tonal"
            density="compact"
            class="video-player-pane__alert"
        >
            当前视频内容暂不可用。
        </v-alert>

        <v-alert
            v-if="playerStore.playerError"
            type="warning"
            variant="tonal"
            density="compact"
            class="video-player-pane__alert"
        >
            当前播放器暂不可用。
        </v-alert>

        <div class="video-player-pane__player">
            <PlyrPlayer
                v-if="playerReady"
                ref="playerRef"
                :src="manifest?.video.src ?? ''"
                :type="manifest?.video.type ?? ''"
                :poster="manifest?.video.poster"
                :tracks="manifest?.subtitles ?? []"
                :pending-seek-ms="playerStore.pendingSeekMs"
                :step-markers="playerStepMarkers"
                :duration-ms="playerStore.durationMs"
                @duration-change="playerStore.setDurationMs"
                @time-update="playerStore.setCurrentTimeMs"
                @seeked="handleSeeked"
                @seeking="handleSeeking"
                @play="playerStore.setPlaying(true)"
                @pause="() => {
                    playerStore.setPlaying(false)
                    progress.save(playerStore.currentTimeMs)
                    if (!shouldReportProgress) return
                    void canvasStore.reportProgress({
                        lastPositionMs: playerStore.currentTimeMs,
                        progressPercent: playerStore.durationMs > 0 ? playerStore.currentTimeMs / playerStore.durationMs : 0,
                        currentStepIndex: tutorialStore.currentStepIndex,
                    })
                }"
                @error="playerStore.setError"
                @loaded-metadata="handleLoadedMetadata"
                @pending-seek-handled="playerStore.clearPendingSeek"
                @marker-select="handleMarkerSelect"
            />
            <transition name="restore-toast">
                <div v-if="restoredMessage" class="video-player-pane__restore-toast">
                    {{ restoredMessage }}
                </div>
            </transition>
            <div v-if="!playerReady" class="video-player-pane__empty">
                {{ videoStatusMessage }}
            </div>
        </div>
    </section>
</template>

<style scoped>
.video-player-pane {
    display: flex;
    height: 100%;
    min-height: 0;
    flex-direction: column;
    overflow: hidden;
    background: rgb(var(--v-theme-surface));
}

.video-player-pane__alert {
    margin: 10px 10px 0;
}

.video-player-pane__player {
    position: relative;
    display: flex;
    min-height: 0;
    flex: 1;
    overflow: hidden;
    background: #000;
}

.video-player-pane__player :deep(.plyr-player) {
    min-width: 0;
    flex: 1;
}

.video-player-pane__restore-toast {
    position: absolute;
    top: 12px;
    right: 12px;
    z-index: 7;
    max-width: min(320px, calc(100% - 24px));
    border: 1px solid rgba(255, 255, 255, 0.18);
    border-radius: 8px;
    background: rgba(15, 23, 42, 0.78);
    box-shadow: 0 12px 28px rgba(0, 0, 0, 0.22);
    color: #fff;
    font-size: 12px;
    font-weight: 700;
    line-height: 1.4;
    padding: 8px 10px;
    pointer-events: none;
}

.restore-toast-enter-active,
.restore-toast-leave-active {
    transition:
        opacity 0.18s ease,
        transform 0.18s ease;
}

.restore-toast-enter-from,
.restore-toast-leave-to {
    opacity: 0;
    transform: translateY(-4px);
}

.video-player-pane__empty {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
    color: rgba(255, 255, 255, 0.72);
    font-size: 13px;
    font-weight: 700;
}
</style>
