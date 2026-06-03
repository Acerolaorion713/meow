<script setup lang="ts">
import { useLocalShare } from '@/composables/useLocalShare'
import type { HomeVideo } from '@/composables/home/useHomeFeed'

const props = defineProps<{
    video: HomeVideo
}>()

const emit = defineEmits<{
    openVideo: [id: string | number]
    toggleLike: [id: string | number]
    toggleSave: [id: string | number]
    openComments: [id: string | number]
}>()

const { share, getTutorialShareUrl } = useLocalShare()

async function shareVideo(): Promise<void> {
    try {
        await share({
            title: props.video.title,
            text: props.video.summary,
            url: getTutorialShareUrl(props.video.id),
        })
    } catch {
        return
    }
}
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
            <div class="post-actions">
                <v-tooltip :text="`点赞 ${video.likes}`" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="small"
                            variant="text"
                            class="action-btn"
                            :class="{ 'is-active': video.liked }"
                            :aria-label="`点赞 ${video.likes}`"
                            @click.stop.prevent="emit('toggleLike', video.id)"
                        >
                            <v-icon :icon="video.liked ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" />
                        </v-btn>
                    </template>
                </v-tooltip>
                <v-tooltip :text="`评论 ${video.comments}`" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="small"
                            variant="text"
                            class="action-btn"
                            :aria-label="`评论 ${video.comments}`"
                            @click.stop.prevent="emit('openComments', video.id)"
                        >
                            <v-icon icon="mdi-comment-outline" />
                        </v-btn>
                    </template>
                </v-tooltip>
                <v-tooltip text="转发" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="small"
                            variant="text"
                            class="action-btn"
                            aria-label="转发"
                            @click.stop.prevent="shareVideo"
                        >
                            <v-icon icon="mdi-share-outline" />
                        </v-btn>
                    </template>
                </v-tooltip>
                <v-divider vertical class="post-action-divider" />
                <v-tooltip :text="video.saved ? '取消收藏' : '收藏'" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="small"
                            variant="text"
                            class="action-btn"
                            :class="{ 'is-active': video.saved }"
                            :aria-label="video.saved ? '取消收藏' : '收藏'"
                            @click.stop.prevent="emit('toggleSave', video.id)"
                        >
                            <v-icon :icon="video.saved ? 'mdi-bookmark' : 'mdi-bookmark-outline'" />
                        </v-btn>
                    </template>
                </v-tooltip>
            </div>
        </div>
    </v-card>
</template>

<style scoped>
.feed-post {
    padding: 20px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 20px;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 98%, transparent);
    box-shadow: 0 10px 26px rgba(15, 23, 42, 0.035);
    transition:
        border-color 0.18s ease,
        box-shadow 0.18s ease,
        transform 0.18s ease;
}

.feed-post:hover {
    transform: translateY(-1px);
    border-color: rgba(var(--v-theme-primary), 0.16);
    box-shadow: 0 14px 32px rgba(15, 23, 42, 0.055);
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
    margin-bottom: 12px;
    border-radius: 16px;
}

.post-footer {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 12px;
}

.post-actions {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
}

.action-btn {
    width: 34px !important;
    height: 34px !important;
    border-radius: 999px !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    transition:
        background-color 0.18s ease,
        box-shadow 0.18s ease,
        color 0.18s ease,
        transform 0.18s ease;
}

.action-btn:hover {
    transform: translateY(-1px);
    color: rgb(var(--v-theme-primary)) !important;
    background-color: rgba(var(--v-theme-primary), 0.08) !important;
    box-shadow: 0 6px 14px rgba(var(--v-theme-primary), 0.08);
}

.action-btn:active {
    transform: translateY(0);
    background-color: rgba(var(--v-theme-primary), 0.12) !important;
    box-shadow: 0 3px 8px rgba(var(--v-theme-primary), 0.08);
}

.action-btn.is-active {
    color: rgb(var(--v-theme-primary)) !important;
    background-color: rgba(var(--v-theme-primary), 0.1) !important;
}

.post-action-divider {
    height: 24px;
    border-color: rgba(var(--v-theme-on-surface), 0.1);
}
</style>
