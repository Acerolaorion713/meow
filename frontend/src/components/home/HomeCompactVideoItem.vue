<script setup lang="ts">
import type { HomeVideo } from '@/composables/home/useHomeFeed'

defineProps<{
    video: HomeVideo
    expanded: boolean
}>()

const emit = defineEmits<{
    openVideo: [id: string | number]
    toggleSummary: [id: string | number]
}>()
</script>

<template>
    <v-card class="compact-item" variant="flat" link @click="emit('openVideo', video.id)">
        <div class="compact-media">
            <v-img :src="video.thumbnail" height="96" width="160" cover class="rounded-lg">
                <div class="d-flex justify-end pa-2">
                    <v-chip size="x-small" color="black" variant="flat">{{ video.duration }}</v-chip>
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
            <div class="text-caption meow-muted">{{ video.views }}</div>
            <div class="compact-actions">
                <v-btn size="x-small" variant="text" class="compact-action" @click.stop.prevent>
                    <v-icon start icon="mdi-thumb-up-outline" />
                    {{ video.likes }}
                </v-btn>
                <v-btn size="x-small" variant="text" class="compact-action" @click.stop.prevent>
                    <v-icon start icon="mdi-comment-outline" />
                    {{ video.comments }}
                </v-btn>
                <v-btn size="x-small" variant="text" class="compact-action" @click.stop.prevent>
                    <v-icon start icon="mdi-share-variant" />
                    &#20998;&#20139;
                </v-btn>
                <v-btn
                    size="x-small"
                    variant="text"
                    class="compact-action"
                    @click.stop.prevent="emit('toggleSummary', video.id)"
                >
                    <v-icon start :icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'" />
                    <span v-if="expanded">&#25910;&#36215;</span>
                    <span v-else>&#23637;&#24320;</span>
                </v-btn>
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
    padding: 12px;
    border-radius: 16px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 96%, transparent);
    box-shadow: 0 6px 16px rgba(15, 23, 42, 0.03);
    transition: background-color 0.2s ease;
}

.compact-item:hover {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 6%, transparent);
}

.compact-media {
    flex: 0 0 160px;
}

.compact-body {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 6px;
}

.compact-title {
    transition: color 0.2s ease;
}

.compact-item:hover .compact-title {
    color: rgb(var(--v-theme-primary));
}

.compact-actions {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 6px;
    flex-wrap: wrap;
}

.compact-action {
    text-transform: none;
    font-weight: 600;
    padding-inline: 6px;
    border-radius: 10px;
    transition:
        background-color 0.2s ease,
        box-shadow 0.2s ease;
}

.compact-action:hover {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 8%, transparent);
    box-shadow: 0 3px 8px rgba(15, 23, 42, 0.08);
}

.compact-action:active {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 12%, transparent);
    box-shadow: 0 2px 6px rgba(15, 23, 42, 0.12);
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
