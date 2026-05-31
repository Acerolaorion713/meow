<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import Hls from 'hls.js'
import Plyr from 'plyr'
import 'plyr/dist/plyr.css'
import { normalizeMs } from '@/utils/time'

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
const plyrReady = ref(false)

let player: Plyr | null = null
let hls: { destroy: () => void } | null = null
let videoEventController: AbortController | null = null
let initAbortController: AbortController | null = null
let mounted = false
let initializedSignature = ''
let loadedSourceSignature = ''
let initRetryCount = 0

const tracksSignature = computed(() =>
    (props.tracks ?? [])
        .map((track) => `${track.label}:${track.srclang}:${track.src}:${String(track.default ?? false)}`)
        .join('|'),
)
const playerSignature = computed(() => [props.src, props.type, props.poster ?? '', tracksSignature.value].join('|'))
const isHlsSource = computed(() => isHlsMedia(props.src, props.type))

function isHlsMedia(src: string, type: string): boolean {
    const normalizedType = type.trim().toLowerCase()
    const normalizedSrc = src.trim().toLowerCase().split(/[?#]/, 1)[0] ?? ''

    return (
        normalizedType === 'application/vnd.apple.mpegurl' ||
        normalizedType === 'application/x-mpegurl' ||
        normalizedSrc.endsWith('.m3u8')
    )
}

function currentVideoTimeMs(): number {
    return normalizeMs((videoRef.value?.currentTime ?? 0) * 1000)
}

function seekToMs(ms: number): void {
    const video = videoRef.value
    if (!video) {
        return
    }

    video.currentTime = normalizeMs(ms) / 1000
}

function play(): void {
    void videoRef.value?.play()
}

function destroyHls(): void {
    hls?.destroy()
    hls = null
}

function hlsErrorMessage(details: unknown): string {
    return typeof details === 'string' && details.trim() ? `HLS 播放失败：${details}` : 'HLS 播放失败'
}

function destroyPlayer(resetRetry = true, resetSource = false): void {
    videoEventController?.abort()
    videoEventController = null
    initAbortController?.abort()
    initAbortController = null
    destroyHls()
    player?.destroy()
    player = null
    plyrReady.value = false
    initializedSignature = ''
    if (resetSource) {
        loadedSourceSignature = ''
    }
    if (resetRetry) {
        initRetryCount = 0
    }
}

function setupVideoSource(video: HTMLVideoElement, sourceUrl: string): boolean {
    destroyHls()

    if (!isHlsMedia(sourceUrl, props.type)) {
        video.src = sourceUrl
        video.load()
        return true
    }

    if (video.canPlayType('application/vnd.apple.mpegurl')) {
        video.src = sourceUrl
        video.load()
        return true
    }

    if (!Hls.isSupported()) {
        video.removeAttribute('src')
        video.load()
        emit('error', '当前浏览器不支持 HLS/m3u8 播放')
        return false
    }

    const hlsInstance = new Hls()
    hls = hlsInstance
    hlsInstance.on(Hls.Events.ERROR, (_event, data: { fatal: boolean; details?: unknown; type: unknown }) => {
        if (!data.fatal) {
            return
        }

        emit('error', hlsErrorMessage(data.details))
        if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
            hlsInstance.startLoad()
            return
        }
        if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
            hlsInstance.recoverMediaError()
            return
        }
        destroyHls()
    })
    hlsInstance.loadSource(sourceUrl)
    hlsInstance.attachMedia(video)
    return true
}

async function waitForRootVisible(maxFrames = 20): Promise<void> {
    for (let i = 0; i < maxFrames; i += 1) {
        await new Promise<void>((resolve) => {
            window.requestAnimationFrame(() => { resolve() })
        })
        const rect = rootRef.value?.getBoundingClientRect()
        if (rect && rect.width > 0 && rect.height > 0) {
            return
        }
    }
}

async function waitForPlyrContainer(maxFrames = 6): Promise<boolean> {
    for (let i = 0; i < maxFrames; i += 1) {
        await new Promise<void>((resolve) => {
            window.requestAnimationFrame(() => { resolve() })
        })
        if (rootRef.value?.querySelector('.plyr')) {
            return true
        }
    }
    return false
}

function bindVideoEvents(video: HTMLVideoElement): void {
    videoEventController?.abort()
    videoEventController = new AbortController()
    const options = { signal: videoEventController.signal }

    video.addEventListener(
        'loadedmetadata',
        () => {
            emit('durationChange', normalizeMs(video.duration * 1000))
            emit('loadedMetadata')
        },
        options,
    )
    video.addEventListener(
        'durationchange',
        () => {
            emit('durationChange', normalizeMs(video.duration * 1000))
        },
        options,
    )
    video.addEventListener(
        'timeupdate',
        () => {
            emit('timeUpdate', currentVideoTimeMs())
        },
        options,
    )
    video.addEventListener(
        'seeking',
        () => {
            emit('seeking', currentVideoTimeMs())
        },
        options,
    )
    video.addEventListener(
        'seeked',
        () => {
            emit('seeked', currentVideoTimeMs())
        },
        options,
    )
    video.addEventListener(
        'play',
        () => {
            emit('play')
        },
        options,
    )
    video.addEventListener(
        'pause',
        () => {
            emit('pause')
        },
        options,
    )
    video.addEventListener(
        'error',
        () => {
            const detail = video.error?.message ? `: ${video.error.message}` : ''
            emit('error', `视频加载失败${detail}`)
        },
        options,
    )
}

async function initializePlayer(): Promise<void> {
    if (!mounted) {
        return
    }

    await nextTick()
    const signature = playerSignature.value
    if (player && initializedSignature === signature) {
        return
    }

    const sourceUrl = props.src.trim()
    if (!sourceUrl) {
        destroyPlayer(true, true)
        return
    }
    const sourceSignature = `${sourceUrl}|${props.type}`

    plyrReady.value = false
    const previousTimeMs = currentVideoTimeMs()
    const shouldResume = Boolean(videoRef.value && !videoRef.value.paused)

    if (player) {
        const shouldResetSource = loadedSourceSignature !== '' && loadedSourceSignature !== sourceSignature
        destroyPlayer(true, shouldResetSource)
        await nextTick()
    }

    const video = videoRef.value
    if (!video) {
        return
    }

    if (loadedSourceSignature !== sourceSignature) {
        const sourceReady = setupVideoSource(video, sourceUrl)
        if (!sourceReady) {
            destroyPlayer(false, true)
            return
        }
        loadedSourceSignature = sourceSignature
    }

    await waitForRootVisible()
    bindVideoEvents(video)
    try {
        player = new Plyr(video, {
            captions: { active: true, language: props.tracks?.find((track) => track.default)?.srclang },
            markers: {
                enabled: true,
                points: (props.stepMarkers ?? []).map((step) => ({
                    time: step.startMs / 1000,
                    label: step.label,
                })),
            },
            controls: [
                'play-large',
                'play',
                'progress',
                'current-time',
                'duration',
                'mute',
                'volume',
                'captions',
                'settings',
                'fullscreen',
            ],
        } as Plyr.Options)
        player.on('ready', () => {
            plyrReady.value = true
        })
    } catch (error) {
        emit('error', error instanceof Error ? error.message : 'Plyr 初始化失败')
        return
    }

    initializedSignature = signature
    const hasContainer = await waitForPlyrContainer()
    if (!hasContainer && initRetryCount < 1) {
        initRetryCount += 1
        destroyPlayer(false)
        await nextTick()
        void initializePlayer()
        return
    }
    if (hasContainer) {
        plyrReady.value = true
    }

    if (previousTimeMs > 0) {
        seekToMs(previousTimeMs)
    }
    if (shouldResume) {
        void videoRef.value?.play()
    }
}

watch(
    () => props.pendingSeekMs,
    (pendingSeekMs) => {
        if (typeof pendingSeekMs !== 'number') {
            return
        }
        seekToMs(pendingSeekMs)
        emit('pendingSeekHandled')
    },
)

watch(
    () => playerSignature.value,
    () => {
        void initializePlayer()
    },
    { flush: 'post' },
)

onMounted(() => {
    mounted = true
    void initializePlayer()
})

onBeforeUnmount(() => {
    mounted = false
    destroyPlayer()
})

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
