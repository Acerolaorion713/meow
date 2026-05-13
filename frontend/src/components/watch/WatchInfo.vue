<script setup lang="ts">
import { ref } from 'vue'
import type { Video } from '@/data/videos'

defineProps<{
    video: Video
}>()

const liked = ref(false)
const bookmarked = ref(false)
</script>

<template>
    <div class="info-panel">
        <!-- Top row: author left + actions right -->
        <div class="info-top-row">
            <div class="info-author">
                <img
                    :src="video.channel.avatar"
                    :alt="video.channel.name"
                    class="info-author__avatar"
                />
                <div class="info-author__text">
                    <div class="info-author__name">
                        {{ video.channel.name }}
                        <v-icon icon="mdi-check-circle" size="14" color="primary" class="ml-1" />
                    </div>
                    <p class="info-author__subs">1.2M subscribers</p>
                </div>
                <button class="info-subscribe-btn">Subscribe</button>
            </div>

            <div class="info-actions">
                <button
                    class="info-action-btn"
                    :class="{ 'info-action-btn--active': liked }"
                    @click="liked = !liked"
                >
                    <v-icon :icon="liked ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="14" />
                    <span>{{ liked ? '24.1K' : '24K' }}</span>
                </button>
                <button class="info-action-btn">
                    <v-icon icon="mdi-share-variant" size="14" />
                    <span>Share</span>
                </button>
                <button
                    class="info-action-btn"
                    :class="{ 'info-action-btn--bookmark': bookmarked }"
                    @click="bookmarked = !bookmarked"
                >
                    <v-icon
                        :icon="bookmarked ? 'mdi-bookmark' : 'mdi-bookmark-outline'"
                        size="14"
                    />
                    <span>{{ bookmarked ? 'Saved' : 'Save' }}</span>
                </button>
            </div>
        </div>

        <!-- Title -->
        <h1 class="info-title">{{ video.title }}</h1>

        <!-- Meta -->
        <p class="info-meta">{{ video.views }} views · {{ video.publishedAt }}</p>

        <!-- Description -->
        <p class="info-desc">{{ video.description }}</p>
    </div>
</template>

<style scoped>
.info-panel {
    padding: 20px;
    overflow-y: auto;
    scrollbar-width: none;
    -ms-overflow-style: none;
    background: rgb(var(--v-theme-surface));
    height: 100%;
}

.info-panel::-webkit-scrollbar {
    display: none;
}

.info-top-row {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
    flex-shrink: 0;
}

.info-author {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
}

.info-author__avatar {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.1);
    object-fit: cover;
    flex-shrink: 0;
}

.info-author__text {
    min-width: 0;
}

.info-author__name {
    font-size: 13px;
    font-weight: 700;
    color: rgb(var(--v-theme-on-surface));
    display: flex;
    align-items: center;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.info-author__subs {
    font-size: 11px;
    color: rgba(var(--v-theme-on-surface), 0.45);
    margin: 0;
}

.info-subscribe-btn {
    margin-left: 4px;
    background: #111827;
    color: #fff;
    border: none;
    padding: 6px 14px;
    border-radius: 100px;
    font-size: 12px;
    font-weight: 700;
    cursor: pointer;
    transition: background 0.15s;
    white-space: nowrap;
    flex-shrink: 0;
}

.info-subscribe-btn:hover {
    background: #374151;
}

.info-actions {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-shrink: 0;
}

.info-action-btn {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 6px 14px;
    border-radius: 100px;
    font-size: 12px;
    font-weight: 700;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.12);
    background: rgba(var(--v-theme-on-surface), 0.04);
    color: rgba(var(--v-theme-on-surface), 0.7);
    cursor: pointer;
    transition: all 0.15s;
    white-space: nowrap;
}

.info-action-btn:hover {
    background: rgba(var(--v-theme-on-surface), 0.08);
}

.info-action-btn--active {
    background: rgb(var(--v-theme-primary));
    color: #fff;
    border-color: rgb(var(--v-theme-primary));
}

.info-action-btn--bookmark {
    background: #f59e0b;
    color: #fff;
    border-color: #f59e0b;
}

.info-title {
    font-size: 15px;
    font-weight: 700;
    color: rgb(var(--v-theme-on-surface));
    line-height: 1.4;
    margin: 16px 0 4px;
}

.info-meta {
    font-size: 12px;
    color: rgba(var(--v-theme-on-surface), 0.45);
    margin: 0 0 12px;
}

.info-desc {
    font-size: 14px;
    color: rgba(var(--v-theme-on-surface), 0.65);
    line-height: 1.6;
    margin: 0;
}
</style>
