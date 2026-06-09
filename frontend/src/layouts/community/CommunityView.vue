<script setup lang="ts">
import { reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import HomeFeedToolbar from '@/components/home/HomeFeedToolbar.vue'
import CommunitySidebar from '@/components/community/CommunitySidebar.vue'
import CommunityTutorialList from '@/components/community/CommunityTutorialList.vue'
import { mapFollowCommunityError } from '@/api/community'
import { useCommunityFeed } from '@/composables/community'
import '@/styles/home.scss'
import '@/styles/community.scss'

const router = useRouter()
const route = useRoute()
const snackbar = reactive({
    show: false,
    message: '',
})

const {
    viewMode,
    sortOptions,
    activeSort,
    currentCommunity,
    communityTutorials,
    currentPage,
    pageCount,
    isLoading,
    hasLoadedOnce,
    isFollowLoading,
    toggleFollow,
    toggleTutorialLike,
    toggleTutorialSave,
    updateActiveSort,
    toggleSummary,
    isSummaryOpen,
} = useCommunityFeed()

function openVideo(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
}

function openTutorialComments(id: string | number): void {
    void router.push({
        path: `/canvas/${String(id)}`,
        query: { panel: 'comments', focus: 'comments' },
    })
}

async function handleToggleFollow(): Promise<void> {
    try {
        await toggleFollow()
    } catch (error) {
        snackbar.message = mapFollowCommunityError(error)
        snackbar.show = true
    }
}
</script>

<template>
    <v-container
        :key="`community-${route.params.id ?? ''}-${viewMode}-${activeSort}`"
        fluid
        class="home-page community-page"
        :class="{ 'is-compact': viewMode === 'compact' }"
    >
        <div class="home-grid community-detail-grid">
            <section class="feed-column community-feed-column">
                <HomeFeedToolbar
                    v-model:view-mode="viewMode"
                    :active-sort="activeSort"
                    :sort-options="sortOptions"
                    @update:active-sort="updateActiveSort"
                />

                <v-progress-linear
                    v-if="isLoading && !hasLoadedOnce"
                    indeterminate
                    color="primary"
                    bg-color="surface-container"
                    height="6"
                    rounded
                    class="community-feed-loading mt-4"
                />

                <template v-else>
                    <v-progress-linear
                        v-if="isLoading"
                        indeterminate
                        color="primary"
                        bg-color="surface-container"
                        height="6"
                        rounded
                        class="community-feed-loading mt-4"
                    />

                    <div v-if="communityTutorials.length === 0" class="community-empty-state">
                        <v-icon icon="mdi-book-open-page-variant-outline" size="28" />
                        <strong>暂无教程</strong>
                        <span>这个社区还没有可浏览的结构化教程。</span>
                    </div>

                    <CommunityTutorialList
                        v-else
                        :tutorials="communityTutorials"
                        :view-mode="viewMode"
                        :is-summary-open="isSummaryOpen"
                        @open-video="openVideo"
                        @toggle-summary="toggleSummary"
                        @toggle-like="toggleTutorialLike"
                        @toggle-save="toggleTutorialSave"
                        @open-comments="openTutorialComments"
                    />

                    <div v-if="pageCount > 1" class="community-pagination">
                        <v-pagination
                            v-model="currentPage"
                            :length="pageCount"
                            :total-visible="7"
                            rounded="circle"
                        />
                    </div>
                </template>
            </section>

            <CommunitySidebar
                v-if="currentCommunity"
                :community="currentCommunity"
                :follow-loading="isFollowLoading"
                @toggle-follow="handleToggleFollow"
            />
        </div>

        <v-snackbar v-model="snackbar.show" color="error" location="top right">
            {{ snackbar.message }}
        </v-snackbar>
    </v-container>
</template>

<style scoped>
.community-feed-loading {
    border-radius: 999px;
    overflow: hidden;
}
</style>
