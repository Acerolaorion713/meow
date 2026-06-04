<script setup lang="ts">
import { ref } from 'vue'
import 'plyr/dist/plyr.css'
import { usePlyrPlayer } from '@/composables/player'

export interface PlayerTrack {
    kind?: 'subtitles' | 'captions'
    label: string
    srclang: string
    src: string
    default?: boolean
}

export interface PlayerStepMarker {
    id: string
    index: number
    startMs: number
    label: string
}

const props = defineProps<{
    src: string
    type: string
    poster?: string
    tracks?: PlayerTrack[]
    pendingSeekMs?: number | null
    stepMarkers?: PlayerStepMarker[]
    durationMs?: number
}>()

const emit = defineEmits<{
    durationChange: [durationMs: number]
    timeUpdate: [currentTimeMs: number]
    seeked: [currentTimeMs: number]
    seeking: [currentTimeMs: number]
    play: []
    pause: []
    error: [message: string]
    loadedMetadata: []
    pendingSeekHandled: []
    markerSelect: [marker: PlayerStepMarker]
}>()

const rootRef = ref<HTMLElement | null>(null)
const videoRef = ref<HTMLVideoElement | null>(null)
const { isHlsSource, plyrReady, seekToMs, play } = usePlyrPlayer(props, emit, rootRef, videoRef)

defineExpose({
    seekToMs,
    play,
})
</script>

<template>
    <div ref="rootRef" class="plyr-player">
        <video ref="videoRef" class="plyr-player__video" playsinline controls preload="metadata" :poster="poster">
            <source v-if="!isHlsSource" :src="src" :type="type" />
            <track
                v-for="track in tracks"
                :key="`${track.srclang}-${track.src}`"
                :kind="track.kind ?? 'subtitles'"
                :label="track.label"
                :srclang="track.srclang"
                :src="track.src"
                :default="track.default"
            />
        </video>
        <div v-if="!plyrReady" class="plyr-player__booting">正在加载播放器</div>
    </div>
</template>

<style scoped>
.plyr-player {
    position: relative;
    width: 100%;
    height: 100%;
    min-height: 0;
    background: #000;
}

.plyr-player__video {
    width: 100%;
    height: 100%;
    object-fit: contain;
}

.plyr-player>.plyr-player__video {
    visibility: hidden;
}

.plyr-player__booting {
    position: absolute;
    inset: 0;
    z-index: 2;
    display: flex;
    align-items: center;
    justify-content: center;
    background: #000;
    color: rgba(255, 255, 255, 0.72);
    font-size: 13px;
    font-weight: 700;
    pointer-events: none;
}

.plyr-player :deep(.plyr) {
    width: 100%;
    height: 100%;
    --plyr-color-main: rgb(var(--v-theme-primary));
    --plyr-video-background: #000;
}

.plyr-player :deep(.plyr__video-wrapper) {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
}

.plyr-player :deep(.plyr__video-wrapper video),
.plyr-player :deep(video.plyr-player__video) {
    width: 100%;
    height: 100%;
    object-fit: contain;
}

.plyr-player :deep(.plyr__poster) {
    background-size: contain;
}
</style>
