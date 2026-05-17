<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import Plyr from 'plyr'
import 'plyr/dist/plyr.css'

const props = defineProps<{
    currentTime: number
    isPlaying: boolean
    duration: number
}>()

const emit = defineEmits<{
    'update:currentTime': [time: number]
    'update:isPlaying': [playing: boolean]
    'update:duration': [duration: number]
}>()

const videoRef = ref<HTMLVideoElement | null>(null)
const containerRef = ref<HTMLDivElement | null>(null)
let player: Plyr | null = null

onMounted(() => {
    if (!videoRef.value) return

    player = new Plyr(videoRef.value, {
        controls: [
            'play-large',
            'play',
            'progress',
            'current-time',
            'duration',
            'mute',
            'volume',
            'fullscreen',
        ],
        ratio: '16:9',
        autoplay: false,
    })

    let lastEmittedSecond = -1

    player.on('timeupdate', () => {
        if (!player) return
        const t = Math.floor(player.currentTime)
        if (t !== lastEmittedSecond) {
            lastEmittedSecond = t
            emit('update:currentTime', t)
        }
    })

    player.on('play', () => {
        emit('update:isPlaying', true)
    })
    player.on('pause', () => {
        emit('update:isPlaying', false)
    })

    player.on('ready', () => {
        if (!player) return
        emit('update:duration', Math.floor(player.duration || 0))
    })
})

onBeforeUnmount(() => {
    if (player) {
        player.destroy()
        player = null
    }
})

// Sync external play/pause state
watch(
    () => props.isPlaying,
    (playing) => {
        if (!player) return
        if (playing && player.paused) {
            Promise.resolve(player.play()).catch((error: unknown) => {
                console.warn('Plyr play failed', error)
            })
        } else if (!playing && !player.paused) {
            player.pause()
        }
    },
)

// Sync external currentTime changes (e.g. seek from tutorial)
watch(
    () => props.currentTime,
    (t) => {
        if (!player) return
        if (Math.abs(player.currentTime - t) > 1) {
            player.currentTime = t
        }
    },
)
</script>

<template>
    <div ref="containerRef" class="plyr-wrapper">
        <video ref="videoRef" crossorigin="anonymous" playsinline>
            <source
src="https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
                type="video/mp4" />
        </video>
    </div>
</template>

<style scoped>
.plyr-wrapper {
    width: 100%;
    height: 100%;
    background: #000;
    display: flex;
    align-items: center;
    justify-content: center;
}

.plyr-wrapper :deep(.plyr) {
    width: 100%;
    height: 100%;
}

.plyr-wrapper :deep(.plyr__video-wrapper) {
    height: 100%;
}
</style>
