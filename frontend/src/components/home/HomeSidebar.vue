<script setup lang="ts">
import { computed, ref } from 'vue'
import type { ContinueLearningViewModel, HomeCommunityViewModel } from '@/types/home'

defineProps<{
    continueLearning: ContinueLearningViewModel | null
    continueLearningLoading?: boolean
    followedCommunities: HomeCommunityViewModel[]
    trendingCommunities: HomeCommunityViewModel[]
    communitiesLoading?: boolean
}>()

const isCommunitiesExpanded = ref(false)

const referenceCommunities = [
    { name: 'r/reactjs', members: '345K members', initial: 'R', tone: 'blue' },
    { name: 'r/webdev', members: '1.2M members', initial: 'W', tone: 'purple' },
    { name: 'r/UI_Design', members: '89K members', initial: 'U', tone: 'pink' },
    { name: 'r/javascript', members: '2.1M members', initial: 'J', tone: 'yellow' },
    { name: 'r/typescript', members: '150K members', initial: 'T', tone: 'blue-strong' },
    { name: 'r/nextjs', members: '75K members', initial: 'N', tone: 'neutral' },
    { name: 'r/TailwindCSS', members: '45K members', initial: 'T', tone: 'teal' },
    { name: 'r/FigmaDesign', members: '120K members', initial: 'F', tone: 'orange' },
    { name: 'r/Frontend', members: '800K members', initial: 'F', tone: 'red' },
    { name: 'r/vuejs', members: '95K members', initial: 'V', tone: 'green' },
]

const referenceFollowedCommunities = computed(() => {
    return isCommunitiesExpanded.value ? referenceCommunities : referenceCommunities.slice(0, 3)
})

const canToggleFollowedCommunities = computed(() => referenceCommunities.length > 3)

const referenceTrendingCommunities = [
    { name: 'r/baking', growth: '+12% this week', initial: 'B', tone: 'orange' },
    { name: 'r/woodworking', growth: '+5% this week', initial: 'W', tone: 'amber' },
]
</script>

<template>
    <aside class="reference-side-column">
        <v-card v-if="continueLearningLoading" class="reference-widget pa-5" variant="flat">
            <v-skeleton-loader type="image, list-item-two-line" />
        </v-card>

        <v-card
            v-else-if="continueLearning"
            class="reference-widget continue-widget pa-5"
            :to="`/canvas/${continueLearning.tutorialId}`"
            link
            variant="flat"
        >
            <div class="widget-heading">
                <v-icon icon="mdi-clock-outline" color="primary" size="18" />
                <span>Continue Watching</span>
            </div>

            <div class="continue-thumb">
                <v-img :src="continueLearning.thumbnailUrl" height="166" cover>
                    <div class="continue-overlay">
                        <v-icon icon="mdi-play-circle" size="46" color="white" />
                    </div>
                </v-img>
            </div>

            <h3 class="continue-title">
                {{ continueLearning.title }}
            </h3>

            <div class="continue-time">
                <span>{{ continueLearning.lastPositionLabel }}</span>
                <span>{{ continueLearning.durationLabel }}</span>
            </div>
            <v-progress-linear
                :model-value="continueLearning.progressValue"
                color="primary"
                bg-color="surface-variant"
                height="6"
                rounded
            />
        </v-card>

        <v-card class="reference-widget communities-widget pa-5" variant="flat">
            <div class="widget-heading text-only">
                <span>Followed Communities</span>
            </div>

            <div class="reference-community-list">
                <div
                    v-for="community in referenceFollowedCommunities"
                    :key="community.name"
                    class="reference-community-row"
                >
                    <div class="reference-community-avatar" :class="`is-${community.tone}`">
                        {{ community.initial }}
                    </div>
                    <div class="reference-community-copy">
                        <div class="reference-community-name">{{ community.name }}</div>
                        <div class="reference-community-meta">{{ community.members }}</div>
                    </div>
                </div>
            </div>

            <v-btn
                v-if="canToggleFollowedCommunities"
                block
                color="primary"
                variant="text"
                class="see-all-reference"
                @click="isCommunitiesExpanded = !isCommunitiesExpanded"
            >
                {{ isCommunitiesExpanded ? 'Show Less' : 'See All' }}
            </v-btn>
        </v-card>

        <v-card class="reference-widget communities-widget pa-5" variant="flat">
            <div class="widget-heading">
                <v-icon icon="mdi-fire" color="error" size="18" />
                <span>Trending Communities</span>
            </div>

            <div class="reference-community-list">
                <div
                    v-for="community in referenceTrendingCommunities"
                    :key="community.name"
                    class="reference-community-row"
                >
                    <div class="reference-community-avatar" :class="`is-${community.tone}`">
                        {{ community.initial }}
                    </div>
                    <div class="reference-community-copy">
                        <div class="reference-community-name">{{ community.name }}</div>
                        <div class="reference-community-meta">{{ community.growth }}</div>
                    </div>
                    <v-btn color="on-surface" variant="flat" size="small" class="join-reference">
                        Join
                    </v-btn>
                </div>
            </div>
        </v-card>

        <div class="reference-footnote">
            <div>Meow Tutorial Platform © 2026</div>
            <div class="reference-footnote-links">
                <span>Privacy</span>
                <span>Terms</span>
                <span>Help</span>
            </div>
        </div>
    </aside>
</template>

<style scoped>
.reference-side-column {
    position: sticky;
    top: 0;
    display: flex;
    flex: 0 0 320px;
    flex-direction: column;
    gap: 24px;
    width: 320px;
    height: 100%;
    max-height: 100%;
    overflow-y: auto;
    overscroll-behavior: contain;
    padding-bottom: 32px;
    scrollbar-width: none;
}

.reference-side-column::-webkit-scrollbar {
    display: none;
}

.reference-widget {
    flex: 0 0 auto;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    border-radius: 16px;
    background: rgb(var(--v-theme-surface));
    box-shadow:
        0 1px 2px rgba(15, 23, 42, 0.04),
        0 8px 20px rgba(15, 23, 42, 0.04);
}

.widget-heading {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 16px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.78rem;
    font-weight: 900;
    letter-spacing: 0;
    line-height: 1.2;
    text-transform: uppercase;
}

.widget-heading.text-only {
    display: block;
}

.continue-thumb {
    overflow: hidden;
    border-radius: 14px;
    background: rgb(var(--v-theme-surface-variant));
}

.continue-thumb :deep(.v-img__img) {
    transition: transform 0.45s ease;
}

.continue-widget:hover .continue-thumb :deep(.v-img__img) {
    transform: scale(1.04);
}

.continue-overlay {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 100%;
    background: rgba(15, 23, 42, 0.22);
    transition: background-color 0.2s ease;
}

.continue-widget:hover .continue-overlay {
    background: rgba(15, 23, 42, 0.34);
}

.continue-title {
    display: -webkit-box;
    margin: 14px 0 14px;
    overflow: hidden;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.94rem;
    font-weight: 900;
    line-height: 1.35;
    text-overflow: ellipsis;
    transition: color 0.2s ease;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
}

.continue-widget:hover .continue-title,
.reference-community-row:hover .reference-community-name {
    color: rgb(var(--v-theme-primary));
}

.continue-time {
    display: flex;
    justify-content: space-between;
    margin-bottom: 7px;
    color: rgba(var(--v-theme-on-surface), 0.55);
    font-size: 0.68rem;
    font-weight: 800;
}

.reference-community-list {
    display: flex;
    flex-direction: column;
    gap: 16px;
}

.reference-community-row {
    display: flex;
    align-items: center;
    gap: 12px;
    min-width: 0;
}

.reference-community-avatar {
    display: flex;
    align-items: center;
    justify-content: center;
    flex: 0 0 38px;
    width: 38px;
    height: 38px;
    border-radius: 999px;
    font-size: 0.82rem;
    font-weight: 900;
}

.reference-community-avatar.is-blue {
    background: #dbeafe;
    color: #2563eb;
}

.reference-community-avatar.is-blue-strong {
    background: #dbeafe;
    color: #1d4ed8;
}

.reference-community-avatar.is-purple {
    background: #f3e8ff;
    color: #9333ea;
}

.reference-community-avatar.is-pink {
    background: #fce7f3;
    color: #db2777;
}

.reference-community-avatar.is-yellow {
    background: #fef3c7;
    color: #ca8a04;
}

.reference-community-avatar.is-neutral {
    background: #f1f5f9;
    color: #0f172a;
}

.reference-community-avatar.is-teal {
    background: #ccfbf1;
    color: #0d9488;
}

.reference-community-avatar.is-orange {
    background: #ffedd5;
    color: #ea580c;
}

.reference-community-avatar.is-amber {
    background: #fef3c7;
    color: #d97706;
}

.reference-community-avatar.is-red {
    background: #fee2e2;
    color: #dc2626;
}

.reference-community-avatar.is-green {
    background: #dcfce7;
    color: #16a34a;
}

.reference-community-copy {
    min-width: 0;
}

.reference-community-name {
    overflow: hidden;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.9rem;
    font-weight: 900;
    line-height: 1.25;
    text-overflow: ellipsis;
    transition: color 0.2s ease;
    white-space: nowrap;
}

.reference-community-meta {
    margin-top: 2px;
    color: rgba(var(--v-theme-on-surface), 0.55);
    font-size: 0.78rem;
    font-weight: 650;
    line-height: 1.2;
}

.see-all-reference {
    margin-top: 16px;
    font-weight: 900;
}

.join-reference {
    min-width: 52px;
    margin-left: auto;
    border-radius: 999px;
    font-size: 0.76rem;
    font-weight: 900;
}

.reference-footnote {
    flex: 0 0 auto;
    padding: 0 8px;
    color: rgba(var(--v-theme-on-surface), 0.36);
    font-size: 0.74rem;
    font-weight: 700;
}

.reference-footnote-links {
    display: flex;
    gap: 10px;
    margin-top: 4px;
}

@media (max-width: 1264px) {
    .reference-side-column {
        position: static;
        flex-basis: auto;
        width: 100%;
        height: auto;
        overflow: visible;
    }
}
</style>
