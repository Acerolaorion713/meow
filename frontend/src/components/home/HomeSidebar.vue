<script setup lang="ts">
import { computed, ref } from 'vue'
import type { ContinueLearningViewModel, HomeCommunityViewModel } from '@/types/home'

const props = defineProps<{
    continueLearning: ContinueLearningViewModel | null
    continueLearningLoading?: boolean
    followedCommunities: HomeCommunityViewModel[]
    trendingCommunities: HomeCommunityViewModel[]
    communitiesLoading?: boolean
}>()

const MAX_FOLLOWED_COMMUNITIES = 10
const COLLAPSED_FOLLOWED_COMMUNITIES = 3

const showAllFollowed = ref(false)
const joinedCommunityIds = ref<Set<number>>(new Set())

const visibleFollowedCommunities = computed(() => {
    const limit = showAllFollowed.value ? MAX_FOLLOWED_COMMUNITIES : COLLAPSED_FOLLOWED_COMMUNITIES
    return props.followedCommunities.slice(0, limit)
})

const canExpandFollowedCommunities = computed(
    () => props.followedCommunities.length > COLLAPSED_FOLLOWED_COMMUNITIES,
)

const followedCommunityCount = computed(() =>
    Math.min(props.followedCommunities.length + joinedCommunityIds.value.size, MAX_FOLLOWED_COMMUNITIES),
)

function isJoined(communityId: number): boolean {
    return joinedCommunityIds.value.has(communityId)
}

function toggleJoined(communityId: number): void {
    const next = new Set(joinedCommunityIds.value)
    if (next.has(communityId)) {
        next.delete(communityId)
    } else if (followedCommunityCount.value < MAX_FOLLOWED_COMMUNITIES) {
        next.add(communityId)
    }
    joinedCommunityIds.value = next
}
</script>

<template>
    <aside class="side-column">
        <v-card
            v-if="continueLearning"
            class="pa-3 continue-card video-card mb-4 side-card"
            :to="`/canvas/${continueLearning.tutorialId}`"
            link
            variant="flat"
        >
            <div class="d-flex align-center mb-4">
                <v-icon icon="mdi-play-circle" class="mr-2" />
                <div class="text-subtitle-1 font-weight-semibold">Continue Watching</div>
            </div>
            <div class="continue-media">
                <v-img
                    :src="continueLearning.thumbnailUrl"
                    height="96"
                    cover
                    class="rounded-lg"
                />
            </div>
            <div class="mt-4">
                <div class="text-body-2 font-weight-semibold continue-title">
                    {{ continueLearning.title }}
                </div>
                <div class="text-caption meow-muted mt-1">
                    {{ continueLearning.lastPositionLabel }} of {{ continueLearning.durationLabel }}
                    <template v-if="continueLearning.currentStepLabel">
                        &middot; {{ continueLearning.currentStepLabel }}
                    </template>
                    &middot; {{ continueLearning.authorName }}
                </div>
                <v-progress-linear
                    class="mt-3"
                    :model-value="continueLearning.progressValue"
                    height="6"
                    rounded
                    color="primary"
                />
            </div>
        </v-card>

        <v-card class="pa-3 mb-4 side-card" variant="flat">
            <div class="side-card-header mb-3">
                <div class="text-overline text-uppercase">Followed Communities</div>
                <v-btn
                    v-if="canExpandFollowedCommunities"
                    variant="text"
                    color="primary"
                    size="x-small"
                    class="see-all-btn"
                    @click="showAllFollowed = !showAllFollowed"
                >
                    {{ showAllFollowed ? 'Show Less' : 'See All' }}
                </v-btn>
            </div>
            <div class="community-list">
                <div v-for="community in visibleFollowedCommunities" :key="community.id" class="community-row">
                    <v-avatar size="28" :color="community.tone" class="text-white">
                        <v-img v-if="community.avatarUrl" :src="community.avatarUrl" />
                        <template v-else>{{ community.initial }}</template>
                    </v-avatar>
                    <div>
                        <div class="text-body-2 font-weight-semibold">
                            {{ community.name }}
                        </div>
                        <div class="text-caption meow-muted">{{ community.memberLabel }}</div>
                    </div>
                </div>
            </div>
        </v-card>

        <v-card class="pa-3 side-card" variant="flat">
            <div class="text-overline text-uppercase mb-3">Trending Communities</div>
            <div class="community-list">
                <div v-for="community in trendingCommunities" :key="community.id" class="community-row">
                    <v-avatar size="28" :color="community.tone" class="text-white">
                        <v-img v-if="community.avatarUrl" :src="community.avatarUrl" />
                        <template v-else>{{ community.initial }}</template>
                    </v-avatar>
                    <div>
                        <div class="text-body-2 font-weight-semibold">
                            {{ community.name }}
                        </div>
                        <div class="text-caption meow-muted">{{ community.growthLabel }}</div>
                    </div>
                    <v-btn
                        size="x-small"
                        :variant="isJoined(community.id) ? 'flat' : 'tonal'"
                        :color="isJoined(community.id) ? 'primary' : undefined"
                        class="ml-auto"
                        :disabled="!isJoined(community.id) && followedCommunityCount >= MAX_FOLLOWED_COMMUNITIES"
                        @click="toggleJoined(community.id)"
                    >
                        {{ isJoined(community.id) ? 'Joined' : 'Join' }}
                    </v-btn>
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
    height: 100vh;
    max-height: 100vh;
    overflow-y: auto;
    overscroll-behavior: contain;
    padding-right: 4px;
    padding-bottom: 12px;
    scrollbar-width: thin;
}

.side-card {
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 14px;
    box-shadow: 0 10px 20px rgba(15, 23, 42, 0.04);
}

.community-list {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.side-card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
}

.see-all-btn {
    min-width: auto;
    padding-inline: 4px;
    text-transform: none;
    font-weight: 700;
}

.community-row {
    display: flex;
    align-items: center;
    gap: 10px;
}

.continue-title {
    line-height: 1.25;
}

@media (max-width: 1264px) {
    .side-column {
        position: static;
        height: auto;
        max-height: none;
        overflow: visible;
        overscroll-behavior: auto;
        padding-right: 0;
        padding-bottom: 0;
    }
}
</style>
