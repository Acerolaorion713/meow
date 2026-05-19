<script setup lang="ts">
import { computed, onMounted } from 'vue'
import type { Video } from '@/data/videos'

const props = defineProps<{
    video: Video
    currentTime: number
    isPlaying: boolean
    duration: number
}>()

const emit = defineEmits<{
    'update:currentTime': [time: number]
    'update:isPlaying': [playing: boolean]
    'update:duration': [duration: number]
}>()

function parseDuration(value: string): number {
    const parts = value.split(':').map((part) => Number.parseInt(part, 10))
    if (parts.some(Number.isNaN)) return 180
    if (parts.length === 2) return (parts[0] ?? 0) * 60 + (parts[1] ?? 0)
    if (parts.length === 3) return (parts[0] ?? 0) * 3600 + (parts[1] ?? 0) * 60 + (parts[2] ?? 0)
    return 180
}

const totalSeconds = computed(() => props.duration || parseDuration(props.video.duration))
const progress = computed(() => Math.min((props.currentTime / totalSeconds.value) * 100, 100))

function formatTime(seconds: number): string {
    const safe = Math.max(0, Math.floor(seconds))
    return `${String(Math.floor(safe / 60))}:${String(safe % 60).padStart(2, '0')}`
}

function seek(event: MouseEvent): void {
    const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
    const pct = Math.max(0, Math.min(1, (event.clientX - rect.left) / rect.width))
    emit('update:currentTime', Math.floor(pct * totalSeconds.value))
}

onMounted(() => {
    emit('update:duration', totalSeconds.value)
})
</script>

<template>
    <div class="canvas-player group">
        <img class="canvas-player__frame" :src="video.thumbnail" :alt="video.title" />
        <button class="canvas-player__play" @click.stop="emit('update:isPlaying', !isPlaying)">
            <v-icon :icon="isPlaying ? 'mdi-pause' : 'mdi-play'" size="28" color="white" />
        </button>

        <div class="canvas-player__controls">
            <div class="canvas-player__bar" @click.stop="seek">
                <div class="canvas-player__bar-fill" :style="{ width: `${progress}%` }" />
            </div>
            <div class="canvas-player__time">
                <span>{{ formatTime(currentTime) }}</span>
                <span>{{ formatTime(totalSeconds) }}</span>
            </div>
        </div>
    </div>
</template>

<style scoped>
.canvas-player {
    position: relative;
    display: flex;
    width: 100%;
    height: 100%;
    align-items: center;
    justify-content: center;
    overflow: hidden;
    background: #000;
}

.canvas-player__frame {
    width: 100%;
    height: 100%;
    object-fit: contain;
}

.canvas-player__play {
    position: absolute;
    display: flex;
    width: 64px;
    height: 64px;
    align-items: center;
    justify-content: center;
    border: 1px solid rgba(255, 255, 255, 0.2);
    border-radius: 50%;
    background: rgba(0, 0, 0, 0.5);
    box-shadow: 0 22px 50px rgba(0, 0, 0, 0.45);
    backdrop-filter: blur(8px);
    cursor: pointer;
    transition: transform 0.2s ease, opacity 0.2s ease, background-color 0.2s ease;
}

.canvas-player__play:hover {
    transform: scale(1.05);
    background: rgba(0, 0, 0, 0.65);
}

.canvas-player__controls {
    position: absolute;
    right: 0;
    bottom: 0;
    left: 0;
    padding: 40px 16px 16px;
    background: linear-gradient(to top, rgba(0, 0, 0, 0.9), transparent);
    opacity: 0;
    transition: opacity 0.2s ease;
}

.canvas-player:hover .canvas-player__controls {
    opacity: 1;
}

.canvas-player__bar {
    height: 6px;
    overflow: hidden;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.25);
    cursor: pointer;
    transition: height 0.15s ease;
}

.canvas-player__bar:hover {
    height: 10px;
}

.canvas-player__bar-fill {
    height: 100%;
    border-radius: 999px;
    background: rgb(var(--v-theme-primary));
}

.canvas-player__time {
    display: flex;
    justify-content: space-between;
    margin-top: 8px;
    color: rgba(255, 255, 255, 0.82);
    font-size: 12px;
    font-weight: 600;
}
</style>
