<script setup lang="ts">
import { ref } from 'vue'
import PlyrPlayer from '@/components/player/PlyrPlayer.vue'
import type { AdminReviewVideoDTO } from '@/types/adminReview'
import { resolveFileUrl } from '@/utils/fileUrl'

defineProps<{
    video: AdminReviewVideoDTO
    pendingSeekMs: number | null
}>()

const emit = defineEmits<{
    timeUpdate: [value: number]
    pendingSeekHandled: []
}>()

const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)

defineExpose({
    seekToMs(ms: number) {
        playerRef.value?.seekToMs(ms)
    },
    play() {
        playerRef.value?.play()
    },
})
</script>

<template>
    <v-card class="admin-detail-video-card" variant="flat">
        <PlyrPlayer
            ref="playerRef"
            :src="resolveFileUrl(video.playbackUrl)"
            :type="video.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4'"
            :poster="video.posterUrl ? resolveFileUrl(video.posterUrl) : undefined"
            :tracks="video.tracks.map((track) => ({ kind: 'subtitles', label: track.label, srclang: track.srclang, src: resolveFileUrl(track.url), default: true }))"
            :pending-seek-ms="pendingSeekMs"
            @time-update="emit('timeUpdate', $event)"
            @pending-seek-handled="emit('pendingSeekHandled')"
        />
    </v-card>
</template>
