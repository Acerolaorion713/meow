<script setup lang="ts">
import { useRouter } from 'vue-router'
import HomeCompactVideoItem from '@/components/home/HomeCompactVideoItem.vue'
import HomeFeedToolbar from '@/components/home/HomeFeedToolbar.vue'
import HomeSidebar from '@/components/home/HomeSidebar.vue'
import HomeVideoCard from '@/components/home/HomeVideoCard.vue'
import { useHomeFeed } from '@/composables/home'
import '@/styles/home.scss'

const router = useRouter()

const {
    viewMode,
    sortOptions,
    activeSort,
    filteredVideos,
    isLoading,
    errorMessage,
    continueLearning,
    continueLearningLoading,
    continueLearningError,
    followedCommunities,
    trendingCommunities,
    communitiesLoading,
    communitiesError,
    loadHomeTutorials,
    updateActiveSort,
    toggleTutorialLike,
    toggleTutorialSave,
    toggleCommunityFollow,
    toggleSummary,
    isSummaryOpen,
} = useHomeFeed()

function openVideo(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
}

function openVideoComments(id: string | number): void {
    void router.push({ path: `/canvas/${String(id)}`, query: { panel: 'comments' } })
}

function openCommunity(slug: string): void {
    void router.push(`/community/${slug}`)
}
</script>

<template>
    <v-container fluid class="home-page" :class="{ 'is-compact': viewMode === 'compact' }">
        <div class="home-grid">
            <section class="feed-column">
                <HomeFeedToolbar
                    v-model:view-mode="viewMode"
                    :active-sort="activeSort"
                    :sort-options="sortOptions"
                    @update:active-sort="updateActiveSort"
                />

                <v-alert v-if="errorMessage" type="error" variant="tonal" class="mb-4">
                    <div class="d-flex align-center justify-space-between ga-4">
                        <span>{{ errorMessage }}</span>
                        <v-btn variant="text" color="error" @click="loadHomeTutorials">重试</v-btn>
                    </div>
                </v-alert>

                <v-skeleton-loader v-if="isLoading" type="card@3" />

                <v-empty-state
                    v-else-if="filteredVideos.length === 0"
                    icon="mdi-video-outline"
                    title="暂无可展示的教程"
                    text="稍后再来看看，或者换个关键词试试。"
                />

                <div v-else-if="viewMode === 'card'" class="card-list">
                    <HomeVideoCard
                        v-for="video in filteredVideos"
                        :key="video.id"
                        :video="video"
                        @open-video="openVideo"
                        @toggle-like="toggleTutorialLike"
                        @toggle-save="toggleTutorialSave"
                        @open-comments="openVideoComments"
                    />
                </div>

                <div v-else class="compact-list">
                    <HomeCompactVideoItem
                        v-for="video in filteredVideos"
                        :key="video.id"
                        :video="video"
                        :expanded="isSummaryOpen(video.id)"
                        @open-video="openVideo"
                        @toggle-like="toggleTutorialLike"
                        @toggle-save="toggleTutorialSave"
                        @open-comments="openVideoComments"
                        @toggle-summary="toggleSummary"
                    />
                </div>
            </section>

            <HomeSidebar
                :continue-learning="continueLearning"
                :continue-learning-loading="continueLearningLoading"
                :continue-learning-error="continueLearningError"
                :followed-communities="followedCommunities"
                :trending-communities="trendingCommunities"
                :communities-loading="communitiesLoading"
                :communities-error="communitiesError"
                @open-community="openCommunity"
                @toggle-community-follow="toggleCommunityFollow"
            />
        </div>
    </v-container>
</template>
