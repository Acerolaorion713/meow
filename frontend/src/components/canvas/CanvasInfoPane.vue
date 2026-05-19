<script setup lang="ts">
import { ref } from 'vue'
import type { Video } from '@/data/videos'

defineProps<{ video: Video }>()

const liked = ref(false)
</script>

<template>
    <div class="canvas-info">
        <div class="canvas-info__author">
            <v-avatar size="36" class="canvas-info__avatar">
                <v-img :src="video.channel.avatar" :alt="video.channel.name" />
            </v-avatar>

            <div class="canvas-info__channel">
                <div class="canvas-info__name">
                    <span>{{ video.channel.name }}</span>
                    <v-icon icon="mdi-check-circle" size="14" color="primary" />
                </div>
                <p>1.2M subscribers</p>
            </div>

            <v-btn class="canvas-info__subscribe" variant="flat" size="small" rounded="pill">
                Subscribe
            </v-btn>
        </div>

        <h1 class="canvas-info__title">{{ video.title }}</h1>
        <p class="canvas-info__meta">{{ video.views }} views · {{ video.publishedAt }}</p>

        <div class="canvas-info__actions">
            <v-btn
                class="canvas-info__action"
                :class="{ 'canvas-info__action--liked': liked }"
                variant="outlined"
                rounded="pill"
                size="small"
                @click="liked = !liked"
            >
                <v-icon :icon="liked ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="15" />
                <span>{{ liked ? '24.1K' : '24K' }}</span>
            </v-btn>
            <v-btn class="canvas-info__action" variant="outlined" rounded="pill" size="small">
                <v-icon icon="mdi-share-variant-outline" size="15" />
                <span>Share</span>
            </v-btn>
        </div>

        <p class="canvas-info__description">{{ video.description }}</p>
    </div>
</template>

<style scoped>
.canvas-info {
    height: 100%;
    overflow-y: auto;
    padding: 20px;
    background: rgb(var(--v-theme-surface));
    scrollbar-width: none;
}

.canvas-info::-webkit-scrollbar {
    display: none;
}

.canvas-info__author {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
    margin-bottom: 16px;
}

.canvas-info__avatar {
    flex: 0 0 auto;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
}

.canvas-info__channel {
    min-width: 0;
    flex: 1;
}

.canvas-info__name {
    display: flex;
    align-items: center;
    gap: 4px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 14px;
    font-weight: 800;
}

.canvas-info__name span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.canvas-info__channel p {
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.62);
    font-size: 12px;
}

.canvas-info__subscribe {
    flex: 0 0 auto;
    background: rgb(var(--v-theme-on-surface)) !important;
    color: rgb(var(--v-theme-surface)) !important;
    font-size: 12px;
    font-weight: 800;
}

.canvas-info__title {
    margin: 0 0 4px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 16px;
    font-weight: 800;
    line-height: 1.35;
}

.canvas-info__meta {
    margin: 0 0 14px;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 12px;
}

.canvas-info__actions {
    display: flex;
    gap: 8px;
    margin-bottom: 16px;
    flex-wrap: wrap;
}

.canvas-info__action {
    border-color: rgba(var(--v-theme-on-surface), 0.12) !important;
    background: rgba(var(--v-theme-on-surface), 0.035) !important;
    color: rgba(var(--v-theme-on-surface), 0.78) !important;
    font-size: 12px;
    font-weight: 800;
}

.canvas-info__action :deep(.v-btn__content) {
    gap: 6px;
}

.canvas-info__action--liked {
    border-color: rgba(var(--v-theme-primary), 0.28) !important;
    background: rgba(var(--v-theme-primary), 0.08) !important;
    color: rgb(var(--v-theme-primary)) !important;
}

.canvas-info__description {
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.72);
    font-size: 14px;
    line-height: 1.65;
}
</style>
