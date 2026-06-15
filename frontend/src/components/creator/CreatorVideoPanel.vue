<script setup lang="ts">
import { computed, ref } from 'vue'
import PlyrPlayer from '@/components/player/PlyrPlayer.vue'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { AuthoringTutorialDetailDTO } from '@/types/creator'

const props = defineProps<{
    detail: AuthoringTutorialDetailDTO | null
    pendingSeekMs: number | null
    videoStatus: string
}>()

const emit = defineEmits<{
    timeUpdate: [value: number]
    pendingSeekHandled: []
}>()

const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
const subtitleTracks = computed(() =>
    props.detail?.tracks
        .filter((track) => track.kind === 'SUBTITLE' && track.status === 'READY' && Boolean(track.vttUrl ?? track.url))
        .map((track) => ({ kind: 'subtitles' as const, label: track.label, srclang: track.language, src: resolveFileUrl(track.vttUrl ?? track.url), default: true })) ?? [],
)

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
                :src="resolveFileUrl(detail.primaryVideo.playbackUrl)"
                :type="detail.primaryVideo.playbackType === 'HLS' ? 'application/vnd.apple.mpegurl' : 'video/mp4'"
                :poster="detail.primaryVideo.posterUrl ? resolveFileUrl(detail.primaryVideo.posterUrl) : undefined"
                :tracks="subtitleTracks"
                :pending-seek-ms="pendingSeekMs"
                @time-update="emit('timeUpdate', $event)"
                @pending-seek-handled="emit('pendingSeekHandled')"
            />
            <v-alert v-else type="warning" variant="tonal">视频尚未就绪，请返回上传页处理主视频。</v-alert>
            <v-chip v-if="videoStatus !== 'READY'" class="creator-video-status" :color="videoStatus === 'FAILED' ? 'warning' : 'info'" variant="flat" size="small">
                {{ videoStatus === 'FAILED' ? '需要重新处理' : '转码中' }}
            </v-chip>
        </div>
    </v-card>
</template>
