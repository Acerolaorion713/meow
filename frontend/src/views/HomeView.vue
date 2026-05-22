<script setup lang="ts">
import HomeFeedToolbar from '@/components/home/HomeFeedToolbar.vue'
import HomeSidebar from '@/components/home/HomeSidebar.vue'
import { useHomeFeed } from '@/composables/useHomeFeed'

const {
    viewMode,
    tags,
    activeCategory,
    filteredVideos,
    continueWatchingVideo,
    followedCommunities,
    trendingCommunities,
    toggleSummary,
    isSummaryOpen,
} = useHomeFeed()
</script>
<template>
    <v-container fluid class="home-page" :class="{ 'is-compact': viewMode === 'compact' }">
        <div class="home-grid">
            <section class="feed-column">
                <HomeFeedToolbar
                    v-model:active-category="activeCategory"
                    v-model:view-mode="viewMode"
                    :tags="tags"
                />

                <div v-if="viewMode === 'card'" class="card-list">
                    <v-card
                        v-for="video in filteredVideos"
                        :key="video.id"
                        class="feed-post"
                        variant="flat"
                        :to="`/canvas/${video.id}`"
                        link
                    >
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
                            <v-btn
                                icon="mdi-dots-horizontal"
                                variant="text"
                                size="small"
                                class="post-menu"
                                @click.stop.prevent
                            />
                        </div>
                        <div class="text-h6 meow-heading post-title">
                            {{ video.title }}
                        </div>
                        <div class="text-body-2 meow-muted post-summary">
                            {{ video.summary }}
                        </div>
                        <v-img
                            v-if="video.thumbnail"
                            :src="video.thumbnail"
                            height="260"
                            class="post-cover"
                            cover
                        >
                            <div class="d-flex justify-end pa-3">
                                <v-chip size="x-small" color="black" variant="flat">
                                    {{ video.duration }}
                                </v-chip>
                            </div>
                        </v-img>
                        <div class="post-footer">
                            <div class="text-caption meow-muted">{{ video.views }}</div>
                            <div class="post-actions">
                                <v-btn
                                    size="small"
                                    variant="text"
                                    class="action-btn"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-thumb-up-outline" />
                                    {{ video.likes }}
                                </v-btn>
                                <v-btn
                                    size="small"
                                    variant="text"
                                    class="action-btn"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-comment-outline" />
                                    {{ video.comments }}
                                </v-btn>
                                <v-btn
                                    size="small"
                                    variant="text"
                                    class="action-btn"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-share-variant" />
                                    Share
                                </v-btn>
                            </div>
                        </div>
                    </v-card>
                </div>

                <div v-else class="compact-list">
                    <v-card
                        v-for="video in filteredVideos"
                        :key="video.id"
                        class="compact-item"
                        variant="flat"
                        :to="`/canvas/${video.id}`"
                        link
                    >
                        <div class="compact-media">
                            <v-img
                                :src="video.thumbnail"
                                height="96"
                                width="160"
                                cover
                                class="rounded-lg"
                            >
                                <div class="d-flex justify-end pa-2">
                                    <v-chip size="x-small" color="black" variant="flat">{{
                                        video.duration
                                    }}</v-chip>
                                </div>
                            </v-img>
                        </div>
                        <div class="compact-body">
                            <div class="text-body-1 font-weight-semibold compact-title">
                                {{ video.title }}
                            </div>
                            <div class="text-caption meow-muted">
                                {{ video.channel }} • {{ video.publishedAt }}
                            </div>
                            <div class="text-caption meow-muted">{{ video.views }}</div>
                            <div class="compact-actions">
                                <v-btn
                                    size="x-small"
                                    variant="text"
                                    class="compact-action"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-thumb-up-outline" />
                                    {{ video.likes }}
                                </v-btn>
                                <v-btn
                                    size="x-small"
                                    variant="text"
                                    class="compact-action"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-comment-outline" />
                                    {{ video.comments }}
                                </v-btn>
                                <v-btn
                                    size="x-small"
                                    variant="text"
                                    class="compact-action"
                                    @click.stop.prevent
                                >
                                    <v-icon start icon="mdi-share-variant" />
                                    Share
                                </v-btn>
                                <v-btn
                                    size="x-small"
                                    variant="text"
                                    class="compact-action"
                                    @click.stop.prevent="toggleSummary(video.id)"
                                >
                                    <v-icon
                                        start
                                        :icon="
                                            isSummaryOpen(video.id)
                                                ? 'mdi-chevron-up'
                                                : 'mdi-chevron-down'
                                        "
                                    />
                                    {{ isSummaryOpen(video.id) ? 'Collapse' : 'Expand' }}
                                </v-btn>
                            </div>
                            <v-expand-transition>
                                <div
                                    v-show="isSummaryOpen(video.id)"
                                    class="compact-summary text-body-2 meow-muted"
                                >
                                    {{ video.summary }}
                                </div>
                            </v-expand-transition>
                        </div>
                    </v-card>
                </div>
            </section>

            <HomeSidebar
                :continue-watching-video="continueWatchingVideo"
                :followed-communities="followedCommunities"
                :trending-communities="trendingCommunities"
            />
        </div>
    </v-container>
</template>

<style scoped>
.home-page {
    padding: 0 28px 32px;
}

.home-page.is-compact {
    padding: 0 16px 32px;
}

.home-grid {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 280px;
    gap: 18px;
    align-items: start;
}

.home-page.is-compact .home-grid {
    grid-template-columns: minmax(0, 1fr) 320px;
    gap: 20px;
}

.feed-column {
    min-width: 0;
}

.home-page:not(.is-compact) .home-grid {
    max-width: 1180px;
    margin: 0 auto;
}

.card-list {
    display: flex;
    flex-direction: column;
    gap: 16px;
    padding-top: 16px;
}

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

.compact-list {
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding-top: 20px;
}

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

@media (max-width: 1264px) {
    .home-grid {
        grid-template-columns: 1fr;
    }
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

