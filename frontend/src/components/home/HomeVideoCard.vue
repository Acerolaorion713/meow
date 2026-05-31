<script setup lang="ts">
import type { HomeVideo } from '@/composables/home/useHomeFeed'

defineProps<{
    video: HomeVideo
}>()

const emit = defineEmits<{
    openVideo: [id: string | number]
}>()
</script>

<template>
    <v-card class="feed-post" variant="flat" link @click="emit('openVideo', video.id)">
        <div class="post-header">
            <div class="post-author">
                <v-avatar size="32">
                    <v-img :src="video.channelAvatar" />
                </v-avatar>
                <div>
                    <div class="text-body-2 font-weight-semibold">
                        {{ video.channel }}
                    </div>
                    <div class="text-caption meow-muted">
                        {{ video.publishedAt }}
                    </div>
                </div>
            </div>
            <v-btn icon="mdi-dots-horizontal" variant="text" size="small" class="post-menu" @click.stop.prevent />
        </div>
        <div class="text-h6 meow-heading post-title">
            {{ video.title }}
        </div>
        <div class="text-body-2 meow-muted post-summary">
            {{ video.summary }}
        </div>
        <v-img v-if="video.thumbnail" :src="video.thumbnail" height="260" class="post-cover" cover>
            <div class="d-flex justify-end pa-3">
                <v-chip size="x-small" color="black" variant="flat">
                    {{ video.duration }}
                </v-chip>
            </div>
        </v-img>
        <div class="post-footer">
            <div class="text-caption meow-muted">{{ video.views }}</div>
            <div class="post-actions">
                <v-btn size="small" variant="text" class="action-btn" @click.stop.prevent>
                    <v-icon start icon="mdi-thumb-up-outline" />
                    {{ video.likes }}
                </v-btn>
                <v-btn size="small" variant="text" class="action-btn" @click.stop.prevent>
                    <v-icon start icon="mdi-comment-outline" />
                    {{ video.comments }}
                </v-btn>
                <v-btn size="small" variant="text" class="action-btn" @click.stop.prevent>
                    <v-icon start icon="mdi-share-variant" />
                    分享
                </v-btn>
            </div>
        </div>
    </v-card>
</template>

<style scoped>
.feed-post {
    padding: 16px 18px;
    border-radius: 16px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 96%, transparent);
    box-shadow: 0 10px 20px rgba(15, 23, 42, 0.03);
}

.post-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin-bottom: 12px;
}

.post-author {
    display: flex;
    align-items: center;
    gap: 12px;
}

.post-menu {
    color: rgba(var(--v-theme-on-surface), 0.6);
}

.post-title {
    margin-bottom: 6px;
    transition: color 0.2s ease;
}

.feed-post:hover .post-title {
    color: rgb(var(--v-theme-primary));
}

.post-summary {
    margin-bottom: 12px;
}

.post-cover {
    border-radius: 14px;
    margin-bottom: 12px;
}

.post-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
}

.post-actions {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
}

.action-btn {
    text-transform: none;
    font-weight: 600;
    border-radius: 12px;
    transition:
        background-color 0.2s ease,
        box-shadow 0.2s ease;
}

.action-btn:hover {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 8%, transparent);
    box-shadow: 0 4px 10px rgba(15, 23, 42, 0.08);
}

.action-btn:active {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 12%, transparent);
    box-shadow: 0 2px 6px rgba(15, 23, 42, 0.12);
}
</style>
