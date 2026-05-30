<script setup lang="ts">
import { useRouter } from 'vue-router'
import CommunityFeedToolbar from '@/components/community/CommunityFeedToolbar.vue'
import CommunityPostList from '@/components/community/CommunityPostList.vue'
import CommunitySidebar from '@/components/community/CommunitySidebar.vue'
import { useCommunityFeed } from '@/composables/community/useCommunityFeed'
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
                <div v-if="currentCommunity" class="community-mobile-summary">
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
                    <div v-if="communityPosts.length === 0" class="community-empty-state">
                        <v-icon icon="mdi-post-outline" size="28" />
                        <strong>No posts yet</strong>
                        <span>This community does not have tutorials to show yet.</span>
                    </div>

                    <CommunityPostList
                        v-else
                        :posts="communityPosts"
                        :view-mode="viewMode"
                        :is-summary-open="isSummaryOpen"
                        @open-video="openVideo"
                        @toggle-summary="toggleSummary"
                    />
                </template>
            </section>

            <CommunitySidebar v-if="currentCommunity" :community="currentCommunity" />
        </div>
    </v-container>
</template>
