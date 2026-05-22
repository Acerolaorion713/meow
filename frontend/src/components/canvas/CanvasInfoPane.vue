<script setup lang="ts">
import type { CanvasAuthorSummary, CanvasTutorialSummary, CanvasViewerState } from '@/types/canvas'

defineProps<{
    tutorial: CanvasTutorialSummary | null
    author: CanvasAuthorSummary | null
    viewerState: CanvasViewerState | null
}>()

const emit = defineEmits<{
    toggleLike: []
    toggleFavorite: []
    toggleSubscribe: []
}>()

function formatCount(value = 0): string {
    if (value >= 10000) return `${(value / 10000).toFixed(value >= 100000 ? 0 : 1)}万`
    return String(value)
}

function formatDate(value?: string): string {
    if (!value) return ''
    return new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'short', day: 'numeric' }).format(new Date(value))
}
</script>

<template>
    <div class="canvas-info">
        <template v-if="tutorial && author">
            <div class="canvas-info__author">
                <v-avatar size="36" class="canvas-info__avatar">
                    <v-img v-if="author.avatarUrl" :src="author.avatarUrl" :alt="author.nickname" />
                    <span v-else>{{ author.nickname[0] }}</span>
                </v-avatar>

                <div class="canvas-info__channel">
                    <div class="canvas-info__name">
                        <span>{{ author.nickname }}</span>
                        <v-icon icon="mdi-check-circle" size="14" color="primary" />
                    </div>
                    <p>{{ formatCount(author.subscriberCount) }} subscribers</p>
                </div>

                <v-btn class="canvas-info__subscribe" variant="flat" size="small" rounded="pill" @click="emit('toggleSubscribe')">
                    {{ author.subscribed || viewerState?.subscribed ? 'Subscribed' : 'Subscribe' }}
                </v-btn>
            </div>

            <h1 class="canvas-info__title">{{ tutorial.title }}</h1>
            <p class="canvas-info__meta">
                {{ formatCount(tutorial.stats.viewCount) }} views
                <span v-if="tutorial.publishedAt"> · {{ formatDate(tutorial.publishedAt) }}</span>
            </p>

            <div class="canvas-info__actions">
                <v-btn
                    class="canvas-info__action"
                    :class="{ 'canvas-info__action--liked': viewerState?.liked }"
                    variant="outlined"
                    rounded="pill"
                    size="small"
                    @click="emit('toggleLike')"
                >
                    <v-icon :icon="viewerState?.liked ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="15" />
                    <span>{{ formatCount(tutorial.stats.likeCount) }}</span>
                </v-btn>
                <v-btn
                    class="canvas-info__action"
                    :class="{ 'canvas-info__action--liked': viewerState?.favorited }"
                    variant="outlined"
                    rounded="pill"
                    size="small"
                    @click="emit('toggleFavorite')"
                >
                    <v-icon :icon="viewerState?.favorited ? 'mdi-star' : 'mdi-star-outline'" size="15" />
                    <span>{{ formatCount(tutorial.stats.favoriteCount) }}</span>
                </v-btn>
                <v-btn class="canvas-info__action" variant="outlined" rounded="pill" size="small">
                    <v-icon icon="mdi-comment-outline" size="15" />
                    <span>{{ formatCount(tutorial.stats.commentCount) }}</span>
                </v-btn>
                <v-btn class="canvas-info__action" variant="outlined" rounded="pill" size="small">
                    <v-icon icon="mdi-share-variant-outline" size="15" />
                    <span>{{ formatCount(tutorial.stats.shareCount) }}</span>
                </v-btn>
            </div>

            <p class="canvas-info__description">{{ tutorial.summary }}</p>
            <p v-if="author.bio" class="canvas-info__description canvas-info__description--bio">{{ author.bio }}</p>
        </template>

        <div v-else class="canvas-info__state">Loading video information</div>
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

.canvas-info__description--bio {
    margin-top: 12px;
    color: rgba(var(--v-theme-on-surface), 0.58);
    font-size: 13px;
}

.canvas-info__state {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 13px;
    font-weight: 700;
}
</style>
