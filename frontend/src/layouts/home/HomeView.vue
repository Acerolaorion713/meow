<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import HomeCompactVideoItem from '@/components/home/HomeCompactVideoItem.vue'
import HomeFeedToolbar from '@/components/home/HomeFeedToolbar.vue'
import HomeSidebar from '@/components/home/HomeSidebar.vue'
import HomeVideoCard from '@/components/home/HomeVideoCard.vue'
import { useHomeFeed } from '@/composables/home'
import { useAuthStore } from '@/stores/auth'
import '@/styles/home.scss'

const router = useRouter()
const authStore = useAuthStore()

const {
    viewMode,
    sortOptions,
    activeSort,
    filteredVideos,
    isLoading,
    continueLearning,
    continueLearningLoading,
    followedCommunities,
    trendingCommunities,
    communitiesLoading,
    updateActiveSort,
    toggleTutorialLike,
    toggleTutorialSave,
    toggleCommunityFollow,
    toggleSummary,
    isSummaryOpen,
    keyword,
} = useHomeFeed()

const emptyStateTitle = computed(() => (keyword.value ? `没有找到“${keyword.value}”相关内容` : '还没有可展示的教程'))
const emptyStateCopy = computed(() =>
    keyword.value
        ? '换个关键词，或者先去社区看看最近在讨论什么。'
        : '先去社区逛逛、搜索感兴趣的主题，或者直接开始创作，首页就不会只剩空白。',
)
const emptyPrimaryActionLabel = computed(() => (keyword.value ? '重新搜索' : '去社区逛逛'))

function openSearch(): void {
    void router.push('/search')
}

function openVideo(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
}

function openVideoComments(id: string | number): void {
    void router.push({ path: `/canvas/${String(id)}`, query: { panel: 'comments' } })
}

function openCommunity(slug: string): void {
    void router.push(`/community/${slug}`)
}

function openCommunityDirectory(): void {
    void router.push('/community')
}

function openCreator(): void {
    void router.push('/creator/new')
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

                <div v-if="isLoading" class="home-feed-loading">
                    <v-progress-linear
                        color="primary"
                        bg-color="surface-container"
                        height="6"
                        indeterminate
                        rounded
                        class="home-feed-loading-bar"
                    />
                </div>

                <section v-else-if="filteredVideos.length === 0" class="home-empty-state">
                    <div class="home-empty-state__hero">
                        <p class="home-empty-state__kicker">Start Here</p>
                        <h1>{{ emptyStateTitle }}</h1>
                        <p class="home-empty-state__copy">{{ emptyStateCopy }}</p>

                        <div class="home-empty-state__actions">
                            <v-btn color="primary" rounded="xl" size="large" @click="keyword ? openSearch() : openCommunityDirectory()">
                                {{ emptyPrimaryActionLabel }}
                            </v-btn>
                            <v-btn variant="outlined" rounded="xl" size="large" prepend-icon="mdi-compass-outline" @click="openSearch">
                                浏览搜索
                            </v-btn>
                            <v-btn variant="text" rounded="xl" size="large" prepend-icon="mdi-plus-circle-outline" @click="openCreator">
                                {{ authStore.isAuthenticated ? '开始创作' : '登录后创作' }}
                            </v-btn>
                        </div>
                    </div>

                    <div class="home-empty-state__steps">
                        <article class="home-empty-step">
                            <span class="home-empty-step__index">1</span>
                            <div>
                                <strong>先找方向</strong>
                                <p>去社区或搜索里挑一个你现在最想学的主题，首页不再只是空状态。</p>
                            </div>
                        </article>
                        <article class="home-empty-step">
                            <span class="home-empty-step__index">2</span>
                            <div>
                                <strong>建立回访入口</strong>
                                <p>登录后收藏教程、回到继续学习，后续每次打开都会更快进入状态。</p>
                            </div>
                        </article>
                        <article class="home-empty-step">
                            <span class="home-empty-step__index">3</span>
                            <div>
                                <strong>没有合适内容就创作</strong>
                                <p>如果你已经有教程草稿，可以直接进入创作中心开始整理和上传。</p>
                            </div>
                        </article>
                    </div>
                </section>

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
                :followed-communities="followedCommunities"
                :trending-communities="trendingCommunities"
                :communities-loading="communitiesLoading"
                @open-community="openCommunity"
                @toggle-community-follow="toggleCommunityFollow"
            />
        </div>
    </v-container>
</template>
