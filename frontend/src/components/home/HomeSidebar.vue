<script setup lang="ts">
import type { HomeCommunity, HomeVideo } from '@/composables/useHomeFeed'

defineProps<{
    continueWatchingVideo: HomeVideo | null
    followedCommunities: HomeCommunity[]
    trendingCommunities: HomeCommunity[]
}>()
</script>

<template>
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
                <v-progress-linear class="mt-3" :model-value="42" height="6" rounded color="primary" />
            </div>
        </v-card>

        <v-card class="pa-3 mb-4 side-card" variant="flat">
            <div class="text-overline text-uppercase mb-3">Followed Communities</div>
            <div class="community-list">
                <div v-for="community in followedCommunities" :key="community.id" class="community-row">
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
                <div v-for="community in trendingCommunities" :key="community.id" class="community-row">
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
</template>

<style scoped>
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
    .side-column {
        position: static;
    }
}
</style>
