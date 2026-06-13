import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch, type Ref } from 'vue'
import Hls from 'hls.js'
import Plyr from 'plyr'
import { normalizeMs } from '@/utils/time'
import type { PlayerStepMarker, PlayerTrack } from '@/components/player/PlyrPlayer.vue'

export interface PlyrPlayerProps {
    src: string
    type: string
    poster?: string
    tracks?: PlayerTrack[]
    pendingSeekMs?: number | null
    stepMarkers?: PlayerStepMarker[]
    durationMs?: number
}

export interface PlyrPlayerEmit {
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
}

export function isHlsMedia(src: string, type: string): boolean {
    const normalizedType = type.trim().toLowerCase()
    const normalizedSrc = src.trim().toLowerCase().split(/[?#]/, 1)[0] ?? ''

    return (
        normalizedType === 'application/vnd.apple.mpegurl' ||
        normalizedType === 'application/x-mpegurl' ||
        normalizedSrc.endsWith('.m3u8')
    )
}

export function usePlyrPlayer(
    props: PlyrPlayerProps,
    emit: <K extends keyof PlyrPlayerEmit>(event: K, ...args: PlyrPlayerEmit[K]) => void,
    rootRef: Ref<HTMLElement | null>,
    videoRef: Ref<HTMLVideoElement | null>,
) {
    const plyrReady = ref(false)
    let player: Plyr | null = null
    let hls: { destroy: () => void } | null = null
    let videoEventController: AbortController | null = null
    let initAbortController: AbortController | null = null
    let mounted = false
    let initializedSignature = ''
    let loadedSourceSignature = ''
    let initRetryCount = 0

    function debugPlayer(message: string, payload?: unknown): void {
        if (!import.meta.env.DEV) return
        if (payload === undefined) {
            console.debug(`[StableVideoPlayer] ${message}`)
            return
        }
        console.debug(`[StableVideoPlayer] ${message}`, payload)
    }

    const tracksSignature = computed(() =>
        (props.tracks ?? [])
            .map((track) => `${String(track.label)}:${String(track.srclang)}:${String(track.src)}:${String(track.default ?? false)}`)
            .join('|'),
    )
    const playerSignature = computed(() => [props.src, props.type, props.poster ?? '', tracksSignature.value].join('|'))
    const isHlsSource = computed(() => isHlsMedia(props.src, props.type))

    function currentVideoTimeMs(): number {
        return normalizeMs((videoRef.value?.currentTime ?? 0) * 1000)
    }

    function seekToMs(ms: number): void {
        const video = videoRef.value
        if (!video) return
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
        debugPlayer('destroyPlayer')
        videoEventController?.abort()
        videoEventController = null
        initAbortController?.abort()
        initAbortController = null
        destroyHls()
        player?.destroy()
        player = null
        plyrReady.value = false
        initializedSignature = ''
        if (resetSource) loadedSourceSignature = ''
        if (resetRetry) initRetryCount = 0
    }

    function setupVideoSource(video: HTMLVideoElement, sourceUrl: string): boolean {
        destroyHls()
        debugPlayer('loadSource', sourceUrl)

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
            if (!data.fatal) return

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

    async function waitForAnimationFrame(): Promise<void> {
        await new Promise<void>((resolve) => {
            window.requestAnimationFrame(() => { resolve() })
        })
    }

    async function waitForRootVisible(maxFrames = 20): Promise<void> {
        for (let i = 0; i < maxFrames; i += 1) {
            await waitForAnimationFrame()
            const rect = rootRef.value?.getBoundingClientRect()
            if (rect && rect.width > 0 && rect.height > 0) return
        }
    }

    async function waitForPlyrContainer(maxFrames = 6): Promise<boolean> {
        for (let i = 0; i < maxFrames; i += 1) {
            await waitForAnimationFrame()
            if (rootRef.value?.querySelector('.plyr')) return true
        }
        return false
    }

    function bindVideoEvents(video: HTMLVideoElement): void {
        videoEventController?.abort()
        videoEventController = new AbortController()
        const options = { signal: videoEventController.signal }

        video.addEventListener('loadedmetadata', () => {
            emit('durationChange', normalizeMs(video.duration * 1000))
            emit('loadedMetadata')
        }, options)
        video.addEventListener('durationchange', () => {
            emit('durationChange', normalizeMs(video.duration * 1000))
        }, options)
        video.addEventListener('timeupdate', () => {
            emit('timeUpdate', currentVideoTimeMs())
        }, options)
        video.addEventListener('seeking', () => {
            emit('seeking', currentVideoTimeMs())
        }, options)
        video.addEventListener('seeked', () => {
            emit('seeked', currentVideoTimeMs())
        }, options)
        video.addEventListener('play', () => {
            emit('play')
        }, options)
        video.addEventListener('pause', () => {
            emit('pause')
        }, options)
        video.addEventListener('error', () => {
            const detail = video.error?.message ? `: ${video.error.message}` : ''
            emit('error', `视频加载失败${detail}`)
        }, options)
    }

    async function initializePlayer(): Promise<void> {
        if (!mounted) return

        await nextTick()
        const signature = playerSignature.value
        if (player && initializedSignature === signature) return
        debugPlayer('initPlayer')

        const sourceUrl = props.src.trim()
        if (!sourceUrl) {
            destroyPlayer(true, true)
            return
        }
        const sourceSignature = `${sourceUrl}|${props.type}`

        plyrReady.value = false
        const previousTimeMs = currentVideoTimeMs()
        const previousVolume = videoRef.value?.volume ?? 1
        const previousMuted = videoRef.value?.muted ?? false
        const previousPlaybackRate = videoRef.value?.playbackRate ?? 1
        const shouldResume = Boolean(videoRef.value && !videoRef.value.paused)

        if (player) {
            const shouldResetSource = loadedSourceSignature !== '' && loadedSourceSignature !== sourceSignature
            destroyPlayer(true, shouldResetSource)
            await nextTick()
        }

        const video = videoRef.value
        if (!video) return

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
        } catch {
            emit('error', '播放器初始化失败，请稍后重试')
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
        if (hasContainer) plyrReady.value = true

        if (previousTimeMs > 0) seekToMs(previousTimeMs)
        if (videoRef.value) {
            videoRef.value.volume = previousVolume
            videoRef.value.muted = previousMuted
            videoRef.value.playbackRate = previousPlaybackRate
        }
        if (shouldResume) void videoRef.value?.play()
    }

    watch(
        () => props.pendingSeekMs,
        (pendingSeekMs) => {
            if (typeof pendingSeekMs !== 'number') return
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
        debugPlayer('mounted')
        void initializePlayer()
    })

    onBeforeUnmount(() => {
        mounted = false
        debugPlayer('unmounted')
        destroyPlayer()
    })

    return {
        isHlsSource,
        plyrReady,
        seekToMs,
        play,
    }
}
