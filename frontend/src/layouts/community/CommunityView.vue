<script setup lang="ts">
import { useRouter } from 'vue-router'
import CommunityFeedToolbar from '@/components/community/CommunityFeedToolbar.vue'
import CommunitySidebar from '@/components/community/CommunitySidebar.vue'
import HomeCompactVideoItem from '@/components/home/HomeCompactVideoItem.vue'
import HomeVideoCard from '@/components/home/HomeVideoCard.vue'
import { useCommunityFeed } from '@/composables/useCommunityFeed'
import '@/styles/home.scss'
import '@/styles/community.scss'

const router = useRouter()

const {
    viewMode,
    currentCommunity,
    communityPosts,
    isLoading,
    errorMessage,
    loadCommunityFeed,
    toggleSummary,
    isSummaryOpen,
} = useCommunityFeed()

function openVideo(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
}
</script>

<template>
    <v-container
        fluid
        class="home-page community-page"
        :class="{ 'is-compact': viewMode === 'compact' }"
    >
        <div class="home-grid community-detail-grid">
            <section class="feed-column community-feed-column">
                <div class="community-mobile-summary">
                    <div class="community-avatar size-lg" :class="`is-${currentCommunity.tone}`">
                        {{ currentCommunity.icon }}
                    </div>
                    <div>
                        <h1 class="text-h6 meow-heading">{{ currentCommunity.name }}</h1>
                        <p class="text-body-2 meow-muted">{{ currentCommunity.description }}</p>
                    </div>
                </div>

                <CommunityFeedToolbar v-model:view-mode="viewMode" />

                <v-alert v-if="errorMessage" type="error" variant="tonal" class="mt-4">
                    <div class="d-flex align-center justify-space-between ga-4">
                        <span>{{ errorMessage }}</span>
                        <v-btn color="error" variant="text" @click="loadCommunityFeed">Retry</v-btn>
                    </div>
                </v-alert>

                <v-skeleton-loader v-else-if="isLoading" class="mt-4" type="card, card, card" />

                <template v-else>
                    <div v-if="viewMode === 'card'" class="card-list">
                        <HomeVideoCard
                            v-for="video in communityPosts"
                            :key="video.id"
                            :video="video"
                            @open-video="openVideo"
                        />
                    </div>

                    <div v-else class="compact-list">
                        <HomeCompactVideoItem
                            v-for="video in communityPosts"
                            :key="video.id"
                            :video="video"
                            :expanded="isSummaryOpen(video.id)"
                            @open-video="openVideo"
                            @toggle-summary="toggleSummary"
                        />
                    </div>
                </template>
            </section>

            <CommunitySidebar :community="currentCommunity" />
        </div>
    </v-container>
</template>
