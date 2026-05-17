<script setup lang="ts">
interface VideoMeta {
    id: string
    title: string
    thumbnail: string
    duration: string
    channel: string
    channelAvatar: string
    views: string
    publishedAt: string
}

defineProps<{ video: VideoMeta }>()
</script>

<template>
    <v-card class="video-card" variant="text" :border="false" :to="`/canvas/${video.id}`" link>
        <v-img :src="video.thumbnail" height="180" class="rounded-xl" cover>
            <div class="d-flex justify-end pa-2">
                <v-chip size="x-small" color="black" variant="flat">{{ video.duration }}</v-chip>
            </div>
        </v-img>
        <v-card-text class="pt-3">
            <div class="d-flex align-start ga-3">
                <v-avatar size="36">
                    <v-img :src="video.channelAvatar" />
                </v-avatar>
                <div>
                    <div class="text-body-1 font-weight-semibold mb-1 video-card-title">
                        {{ video.title }}
                    </div>
                    <div class="text-caption meow-muted">{{ video.channel }}</div>
                    <div class="text-caption meow-muted">
                        {{ video.views }} • {{ video.publishedAt }}
                    </div>
                </div>
            </div>
        </v-card-text>
    </v-card>
</template>
