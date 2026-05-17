<script setup lang="ts">
import { computed, ref } from 'vue'

type ViewMode = 'card' | 'compact'

const viewMode = ref<ViewMode>('card')

const tags = [
    'All',
    'Tutorials',
    'Programming',
    'Baking',
    'Design',
    'Woodworking',
    'Music',
    'Live',
    'Recently Uploaded',
]

const activeCategory = ref('All')

const videos = [
    {
        id: 'v1',
        title: 'Full Stack React & Node.js Tutorial for Beginners',
        summary:
            'Learn how to build a full-stack app from scratch using React, Node.js, and MongoDB. This tutorial walks through setup, APIs, and deployment.',
        thumbnail: 'https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=1200&q=80',
        duration: '45:20',
        channel: 'CodeMaster',
        channelAvatar: 'https://i.pravatar.cc/150?img=15',
        views: '1.2M views',
        likes: '4.2K',
        comments: '342',
        publishedAt: '2 months ago',
        category: 'Programming',
    },
    {
        id: 'v2',
        title: 'Mastering UI/UX Design in Figma: Complete Guide',
        summary:
            'A complete guide to building a consistent design system in Figma with components, tokens, and handoff tips.',
        thumbnail: 'https://images.unsplash.com/photo-1521737711867-e3b97375f902?w=1200&q=80',
        duration: '32:15',
        channel: 'DesignPro',
        channelAvatar: 'https://i.pravatar.cc/150?img=32',
        views: '850K views',
        likes: '869',
        comments: '189',
        publishedAt: '1 week ago',
        category: 'Design',
    },
    {
        id: 'v3',
        title: 'How to Bake the Perfect Chocolate Cake',
        summary:
            'From ingredients to frosting, bake a moist chocolate cake with pro tips for texture and flavor.',
        thumbnail: 'https://images.unsplash.com/photo-1490474418585-ba9bad8fd0ea?w=1200&q=80',
        duration: '18:40',
        channel: 'Sweet Kitchen',
        channelAvatar: 'https://i.pravatar.cc/150?img=48',
        views: '2.5M views',
        likes: '713',
        comments: '132',
        publishedAt: '5 months ago',
        category: 'Baking',
    },
    {
        id: 'v4',
        title: 'Advanced Video Editing in Premiere Pro',
        summary:
            'Advanced editing techniques covering color grading, motion graphics, and efficient timeline workflows.',
        thumbnail: 'https://images.unsplash.com/photo-1518770660439-4636190af475?w=1200&q=80',
        duration: '25:10',
        channel: 'CineTools',
        channelAvatar: 'https://i.pravatar.cc/150?img=12',
        views: '420K views',
        likes: '639',
        comments: '33',
        publishedAt: '3 weeks ago',
        category: 'Tutorials',
    },
    {
        id: 'v5',
        title: 'DIY Woodworking: Build a Coffee Table',
        summary:
            'Measure, cut, and finish a modern coffee table with beginner-friendly tools and joinery tips.',
        thumbnail: 'https://images.unsplash.com/photo-1505852679233-d9fd70aff56d?w=1200&q=80',
        duration: '40:12',
        channel: 'WoodWorks',
        channelAvatar: 'https://i.pravatar.cc/150?img=24',
        views: '640K views',
        likes: '486',
        comments: '58',
        publishedAt: '3 days ago',
        category: 'Woodworking',
    },
    {
        id: 'v6',
        title: 'Music Theory for Beginners',
        summary:
            'Understand scales, chords, and rhythm with practical examples you can apply immediately.',
        thumbnail: 'https://images.unsplash.com/photo-1464375117522-1311d6a5b81f?w=1200&q=80',
        duration: '22:30',
        channel: 'Harmony Lab',
        channelAvatar: 'https://i.pravatar.cc/150?img=40',
        views: '300K views',
        likes: '300',
        comments: '27',
        publishedAt: '6 days ago',
        category: 'Music',
    },
]

const followedCommunities = [
    { id: 'r/reactjs', name: 'r/reactjs', members: '345K members', tone: 'primary' },
    { id: 'r/webdev', name: 'r/webdev', members: '1.2M members', tone: 'secondary' },
    { id: 'r/ui_design', name: 'r/UI_Design', members: '89K members', tone: 'info' },
]

const trendingCommunities = [
    { id: 'r/baking', name: 'r/baking', growth: '+12% this week', tone: 'warning' },
    { id: 'r/woodworking', name: 'r/woodworking', growth: '+5% this week', tone: 'amber' },
]

const filteredVideos = computed(() => {
    if (activeCategory.value === 'All') {
        return videos
    }
    return videos.filter((video) => video.category === activeCategory.value)
})

const continueWatchingVideo = computed(() => videos[1] ?? videos[0] ?? null)

const expandedSummaries = ref<Record<string, boolean>>({})

function toggleSummary(id: string): void {
    expandedSummaries.value = {
        ...expandedSummaries.value,
        [id]: !expandedSummaries.value[id],
    }
}

function isSummaryOpen(id: string): boolean {
    return Boolean(expandedSummaries.value[id])
}
</script>

<template>
    <v-container fluid class="home-page" :class="{ 'is-compact': viewMode === 'compact' }">
        <div class="home-grid">
            <section class="feed-column">
                <div class="feed-toolbar">
                    <div class="feed-toolbar-row">
                        <div>
                            <div class="text-h6 meow-heading">Your Feed</div>
                        </div>
                        <v-btn-toggle v-model="viewMode" mandatory class="view-toggle">
                            <v-btn value="card" size="x-small" prepend-icon="mdi-view-grid-outline"
                                >Card</v-btn
                            >
                            <v-btn
                                value="compact"
                                size="x-small"
                                prepend-icon="mdi-format-list-bulleted"
                                >Compact</v-btn
                            >
                        </v-btn-toggle>
                    </div>

                    <v-chip-group v-model="activeCategory" class="home-chip-group" mandatory>
                        <v-chip
                            v-for="tag in tags"
                            :key="tag"
                            :value="tag"
                            :color="activeCategory === tag ? 'primary' : 'primary'"
                            :variant="activeCategory === tag ? 'flat' : 'outlined'"
                            class="mr-2 px-4 shadow-sm chip-interactive"
                            :class="{
                                'text-white elevation-2': activeCategory === tag,
                                'text-on-surface': activeCategory !== tag,
                            }"
                        >
                            {{ tag }}
                        </v-chip>
                    </v-chip-group>
                </div>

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

            <aside class="side-column">
                <v-card
                    v-if="continueWatchingVideo"
                    class="pa-3 continue-card video-card mb-4 side-card"
                    :to="`/canvas/${continueWatchingVideo.id}`"
                    link
                    variant="flat"
                >
                    <div class="d-flex align-center mb-4">
                        <v-icon icon="mdi-play-circle" class="mr-2" />
                        <div class="text-subtitle-1 font-weight-semibold">Continue Watching</div>
                    </div>
                    <div class="continue-media">
                        <v-img
                            src="https://images.unsplash.com/photo-1515879218367-8466d910aaa4?w=1200&q=80"
                            height="120"
                            cover
                            class="rounded-lg"
                        />
                    </div>
                    <div class="mt-4">
                        <div class="text-body-2 font-weight-semibold continue-title">
                            Mastering UI/UX Design in Figma: Complete Guide
                        </div>
                        <div class="text-caption meow-muted mt-1">12:45 of 32:15</div>
                        <v-progress-linear
                            class="mt-3"
                            :model-value="42"
                            height="6"
                            rounded
                            color="primary"
                        />
                    </div>
                </v-card>

                <v-card class="pa-3 mb-4 side-card" variant="flat">
                    <div class="text-overline text-uppercase mb-3">Followed Communities</div>
                    <div class="community-list">
                        <div
                            v-for="community in followedCommunities"
                            :key="community.id"
                            class="community-row"
                        >
                            <v-avatar size="32" :color="community.tone" class="text-white">
                                {{ community.name.slice(2, 3).toUpperCase() }}
                            </v-avatar>
                            <div>
                                <div class="text-body-2 font-weight-semibold">
                                    {{ community.name }}
                                </div>
                                <div class="text-caption meow-muted">{{ community.members }}</div>
                            </div>
                        </div>
                    </div>
                    <v-btn class="mt-3" variant="text" color="primary" size="small">See All</v-btn>
                </v-card>

                <v-card class="pa-3 side-card" variant="flat">
                    <div class="text-overline text-uppercase mb-3">Trending Communities</div>
                    <div class="community-list">
                        <div
                            v-for="community in trendingCommunities"
                            :key="community.id"
                            class="community-row"
                        >
                            <v-avatar size="32" :color="community.tone" class="text-white">
                                {{ community.name.slice(2, 3).toUpperCase() }}
                            </v-avatar>
                            <div>
                                <div class="text-body-2 font-weight-semibold">
                                    {{ community.name }}
                                </div>
                                <div class="text-caption meow-muted">{{ community.growth }}</div>
                            </div>
                            <v-btn size="x-small" variant="tonal" class="ml-auto">Join</v-btn>
                        </div>
                    </div>
                </v-card>
            </aside>
        </div>
    </v-container>
</template>

<style scoped>
.chip-interactive {
    transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1) !important;
    border-color: rgba(var(--v-border-color), 0.1) !important;
}

.chip-interactive:hover {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05) !important;
    background-color: var(--v-theme-surface-variant) !important;
}

.chip-interactive.v-chip--selected:hover {
    background-color: rgb(var(--v-theme-primary)) !important;
}

.chip-interactive:active {
    transform: translateY(0);
}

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

.feed-toolbar {
    position: sticky;
    top: 0;
    z-index: 2;
    background: color-mix(in srgb, rgb(var(--v-theme-background)) 90%, transparent);
    backdrop-filter: blur(12px) saturate(140%);
    -webkit-backdrop-filter: blur(12px) saturate(140%);
    padding: 8px 0 12px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
}

.feed-toolbar-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-bottom: 12px;
}

.view-toggle {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 12px;
    overflow: hidden;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 94%, transparent);
    box-shadow: 0 6px 12px rgba(15, 23, 42, 0.03);
}

.view-toggle .v-btn {
    text-transform: none;
    font-weight: 600;
    color: rgba(var(--v-theme-on-surface), 0.7);
    padding-inline: 10px;
    min-height: 28px;
}

.view-toggle .v-btn--active {
    background: rgb(var(--v-theme-surface));
    color: rgb(var(--v-theme-on-surface));
    box-shadow: 0 3px 8px rgba(15, 23, 42, 0.05);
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

.side-column {
    position: sticky;
    top: 0;
    display: flex;
    flex-direction: column;
}

.side-card {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 16px;
    box-shadow: 0 10px 20px rgba(15, 23, 42, 0.04);
}

.community-list {
    display: flex;
    flex-direction: column;
    gap: 12px;
}

.community-row {
    display: flex;
    align-items: center;
    gap: 12px;
}

@media (max-width: 1264px) {
    .home-grid {
        grid-template-columns: 1fr;
    }

    .side-column {
        position: static;
    }
}

@media (max-width: 900px) {
    .feed-toolbar {
        position: static;
    }

    .compact-item {
        flex-direction: column;
        align-items: flex-start;
    }

    .compact-media {
        width: 100%;
    }
}
</style>
