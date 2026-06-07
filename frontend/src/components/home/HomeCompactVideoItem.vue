<script setup lang="ts">
import { useLocalShare } from '@/composables/common'
import type { HomeVideo } from '@/composables/home'

const props = defineProps<{
    video: HomeVideo
    expanded: boolean
}>()

const emit = defineEmits<{
    openVideo: [id: string | number]
    toggleLike: [id: string | number]
    toggleSave: [id: string | number]
    openComments: [id: string | number]
    toggleSummary: [id: string | number]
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
    <v-card class="compact-item" variant="flat" link @click="emit('openVideo', video.id)">
        <div class="compact-media">
            <v-img :src="video.thumbnail" height="96" width="160" cover eager class="compact-cover rounded-lg">
                <div class="d-flex justify-end pa-2">
                    <v-chip v-if="video.duration" size="x-small" color="surface-container-high" variant="flat">{{ video.duration }}</v-chip>
                </div>
            </v-img>
        </div>
        <div class="compact-body">
            <div class="text-body-1 font-weight-semibold compact-title">
                {{ video.title }}
            </div>
            <div class="text-caption meow-muted">
                {{ video.channel }} &middot; {{ video.publishedLabel }}
            </div>
            <div class="compact-actions">
                <v-tooltip :text="`点赞 ${video.likes}`" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="x-small"
                            variant="text"
                            class="compact-action"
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
                            size="x-small"
                            variant="text"
                            class="compact-action"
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
                            size="x-small"
                            variant="text"
                            class="compact-action"
                            aria-label="转发"
                            @click.stop.prevent="shareVideo"
                        >
                            <v-icon icon="mdi-share-outline" />
                        </v-btn>
                    </template>
                </v-tooltip>
                <v-tooltip :text="expanded ? '收起' : '展开'" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="x-small"
                            variant="text"
                            class="compact-action compact-expand-action"
                            :class="{ 'is-active': expanded }"
                            :aria-label="expanded ? '收起' : '展开'"
                            @click.stop.prevent="emit('toggleSummary', video.id)"
                        >
                            <v-icon :icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'" />
                        </v-btn>
                    </template>
                </v-tooltip>
                <v-divider vertical class="compact-action-divider" />
                <v-tooltip :text="video.saved ? '取消收藏' : '收藏'" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            icon
                            size="x-small"
                            variant="text"
                            class="compact-action"
                            :class="{ 'is-active': video.saved }"
                            :aria-label="video.saved ? '取消收藏' : '收藏'"
                            @click.stop.prevent="emit('toggleSave', video.id)"
                        >
                            <v-icon :icon="video.saved ? 'mdi-bookmark' : 'mdi-bookmark-outline'" />
                        </v-btn>
                    </template>
                </v-tooltip>
            </div>
            <v-expand-transition>
                <div v-show="expanded" class="compact-summary text-body-2 meow-muted">
                    {{ video.summary }}
                </div>
            </v-expand-transition>
        </div>
    </v-card>
</template>

<style scoped>
.compact-item {
    display: flex;
    gap: 16px;
    align-items: center;
    padding: 14px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 20px;
    background: rgb(var(--v-theme-surface-container-low));
    box-shadow: none;
    transition:
        background-color 0.18s ease,
        border-color 0.18s ease;
}

.compact-item:hover {
    border-color: rgba(var(--v-theme-outline), 1);
    background-color: rgb(var(--v-theme-surface-container));
}

.compact-media {
    flex: 0 0 160px;
}

.compact-cover {
    background: rgb(var(--v-theme-surface-container-high));
}

.compact-body {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 6px;
}

.compact-actions {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    align-items: center;
    margin-top: 6px;
}

.compact-action {
    width: 30px !important;
    height: 30px !important;
    border-radius: 15px !important;
    color: rgb(var(--v-theme-on-surface-variant)) !important;
    transition:
        background-color 0.18s ease,
        color 0.18s ease;
}

.compact-action:hover {
    color: rgb(var(--v-theme-on-surface)) !important;
    background-color: rgba(var(--v-theme-on-surface), var(--meow-state-hover-opacity)) !important;
}

.compact-action:active {
    background-color: rgba(var(--v-theme-on-surface), var(--meow-state-pressed-opacity)) !important;
}

.compact-action.is-active {
    color: rgb(var(--v-theme-on-secondary-container)) !important;
    background-color: rgb(var(--v-theme-secondary-container)) !important;
}

.compact-expand-action {
    border: 1px solid rgba(var(--v-theme-outline-variant), 1) !important;
    background: rgb(var(--v-theme-surface-container-high)) !important;
}

.compact-action-divider {
    height: 22px;
    border-color: rgba(var(--v-theme-outline-variant), 1);
}

.compact-summary {
    margin-top: 6px;
}

@media (max-width: 900px) {
    .compact-item {
        flex-direction: column;
        align-items: flex-start;
    }

    .compact-media {
        width: 100%;
    }
}
</style>
