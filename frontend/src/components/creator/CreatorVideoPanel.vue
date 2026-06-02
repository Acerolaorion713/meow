<script setup lang="ts">
import { ref } from 'vue'
import PlyrPlayer from '@/components/player/PlyrPlayer.vue'
import type { AuthoringTutorialDetailDTO } from '@/types/creator'

defineProps<{
    detail: AuthoringTutorialDetailDTO | null
    pendingSeekMs: number | null
    videoStatus: string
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
    <v-card class="creator-player-card" variant="flat">
        <div class="creator-player-shell">
            <PlyrPlayer
                v-if="detail?.primaryVideo?.playbackUrl"
                ref="playerRef"
                :src="detail.primaryVideo.playbackUrl"
                :type="detail.primaryVideo.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4'"
                :poster="detail.primaryVideo.posterUrl ?? undefined"
                :tracks="detail.tracks.map((track) => ({ kind: 'subtitles', label: track.label, srclang: track.language, src: track.url, default: true }))"
                :pending-seek-ms="pendingSeekMs"
                @time-update="emit('timeUpdate', $event)"
                @pending-seek-handled="emit('pendingSeekHandled')"
            />
            <v-alert v-else type="warning" variant="tonal">Video is not ready yet. Please return to upload and process the primary video.</v-alert>
            <v-chip v-if="videoStatus !== 'READY'" class="creator-video-status" :color="videoStatus === 'FAILED' ? 'error' : 'info'" variant="flat" size="small">
                {{ videoStatus === 'FAILED' ? 'Transcode failed' : 'Transcoding' }}
            </v-chip>
        </div>
    </v-card>
</template>
