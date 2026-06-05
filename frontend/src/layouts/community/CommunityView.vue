<script setup lang="ts">
import { reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CommunityFeedToolbar from '@/components/community/CommunityFeedToolbar.vue'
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
    currentCommunity,
    communityTutorials,
    currentPage,
    pageCount,
    isLoading,
    hasLoadedOnce,
    isFollowLoading,
    errorMessage,
    loadCommunityFeed,
    toggleFollow,
    toggleSummary,
    isSummaryOpen,
} = useCommunityFeed()

function openVideo(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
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
        fluid
        class="home-page community-page"
        :class="{ 'is-compact': viewMode === 'compact' }"
        :key="`community-${route.params.id ?? ''}-${viewMode}`"
    >
        <div class="home-grid community-detail-grid">
            <section class="feed-column community-feed-column">
                <CommunityFeedToolbar v-model:view-mode="viewMode" />

                <v-alert v-if="errorMessage" type="error" variant="tonal" class="mt-4">
                    <div class="d-flex align-center justify-space-between ga-4">
                        <span>{{ errorMessage }}</span>
                        <v-btn color="error" variant="text" @click="loadCommunityFeed">重新加载</v-btn>
                    </div>
                </v-alert>

                <v-progress-linear
                    v-else-if="isLoading && !hasLoadedOnce"
                    indeterminate
                    color="primary"
                    bg-color="surface-container"
                    class="community-feed-loading mt-4"
                />

                <template v-else>
                    <v-progress-linear
                        v-if="isLoading"
                        indeterminate
                        color="primary"
                        bg-color="surface-container"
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
