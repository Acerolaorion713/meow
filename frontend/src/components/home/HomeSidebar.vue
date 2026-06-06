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

const emit = defineEmits<{
    openCommunity: [slug: string]
    toggleCommunityFollow: [idOrSlug: string | number]
}>()

const isCommunitiesExpanded = ref(false)

function handleCommunityKeydown(event: KeyboardEvent, slug: string): void {
    if (event.key !== 'Enter' && event.key !== ' ') {
        return
    }

    event.preventDefault()
    emit('openCommunity', slug)
}

const referenceFollowedCommunities = computed(() =>
    isCommunitiesExpanded.value ? props.followedCommunities : props.followedCommunities.slice(0, 3),
)

const canToggleFollowedCommunities = computed(() => props.followedCommunities.length > 3)
</script>

<template>
    <aside class="reference-side-column">
        <v-card v-if="continueLearningLoading" class="reference-widget reference-widget--loading pa-5" variant="flat">
            <v-progress-linear
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="reference-loading-bar"
            />
            <div class="reference-loading-panel reference-loading-panel--media" />
            <div class="reference-loading-copy">
                <div class="reference-loading-line reference-loading-line--title" />
                <div class="reference-loading-line reference-loading-line--meta" />
            </div>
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
                <span>&#32487;&#32493;&#23398;&#20064;</span>
            </div>

            <div class="continue-thumb">
                <v-img :src="continueLearning.thumbnailUrl" height="166" cover class="continue-thumb-image">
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
                <span>关注的社区</span>
            </div>

            <div v-if="communitiesLoading" class="reference-loading-list">
                <v-progress-linear
                    color="primary"
                    bg-color="surface-container"
                    height="6"
                    indeterminate
                    rounded
                    class="reference-loading-bar"
                />
                <div v-for="index in 3" :key="`followed-${index}`" class="reference-loading-row">
                    <div class="reference-loading-avatar" />
                    <div class="reference-loading-copy">
                        <div class="reference-loading-line reference-loading-line--title" />
                        <div class="reference-loading-line reference-loading-line--meta" />
                    </div>
                </div>
            </div>

            <div v-else class="reference-community-list">
                <div
                    v-for="community in referenceFollowedCommunities"
                    :key="community.id"
                    class="reference-community-row"
                    role="button"
                    tabindex="0"
                    @click="emit('openCommunity', community.slug)"
                    @keydown="handleCommunityKeydown($event, community.slug)"
                >
                    <div class="reference-community-avatar" :class="`is-${community.tone}`">
                        <v-img v-if="community.avatarUrl" :src="community.avatarUrl" :alt="community.name" cover />
                        <span v-else>{{ community.initial }}</span>
                    </div>
                    <div class="reference-community-copy">
                        <div class="reference-community-name">{{ community.name }}</div>
                        <div class="reference-community-meta">{{ community.memberLabel }}</div>
                    </div>
                </div>
                <div v-if="!communitiesLoading && referenceFollowedCommunities.length === 0" class="reference-community-empty">
                    &#26242;&#26080;&#20851;&#27880;&#30340;&#31038;&#21306;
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
                <span v-if="isCommunitiesExpanded">&#25910;&#36215;</span>
                <span v-else>&#26597;&#30475;&#20840;&#37096;</span>
            </v-btn>
        </v-card>

        <v-card class="reference-widget communities-widget pa-5" variant="flat">
            <div class="widget-heading">
                <v-icon icon="mdi-fire" color="error" size="18" />
                <span>热门社区</span>
            </div>

            <div v-if="communitiesLoading" class="reference-loading-list">
                <v-progress-linear
                    color="primary"
                    bg-color="surface-container"
                    height="6"
                    indeterminate
                    rounded
                    class="reference-loading-bar"
                />
                <div v-for="index in 3" :key="`trending-${index}`" class="reference-loading-row">
                    <div class="reference-loading-avatar" />
                    <div class="reference-loading-copy">
                        <div class="reference-loading-line reference-loading-line--title" />
                        <div class="reference-loading-line reference-loading-line--meta" />
                    </div>
                </div>
            </div>

            <div v-else class="reference-community-list">
                <div
                    v-for="community in trendingCommunities"
                    :key="community.id"
                    class="reference-community-row"
                    role="button"
                    tabindex="0"
                    @click="emit('openCommunity', community.slug)"
                    @keydown="handleCommunityKeydown($event, community.slug)"
                >
                    <div class="reference-community-avatar" :class="`is-${community.tone}`">
                        <v-img v-if="community.avatarUrl" :src="community.avatarUrl" :alt="community.name" cover />
                        <span v-else>{{ community.initial }}</span>
                    </div>
                    <div class="reference-community-copy">
                        <div class="reference-community-name">{{ community.name }}</div>
                        <div class="reference-community-meta">{{ community.growthLabel }}</div>
                    </div>
                    <v-btn
                        :color="community.followed ? 'primary' : 'primary'"
                        :variant="community.followed ? 'flat' : 'tonal'"
                        size="small"
                        class="join-reference"
                        :class="{ 'is-followed': community.followed }"
                        @click.stop="emit('toggleCommunityFollow', community.slug || community.id)"
                    >
                        <span v-if="community.followed">&#24050;&#20851;&#27880;</span>
                        <span v-else>&#20851;&#27880;</span>
                    </v-btn>
                </div>
                <div v-if="!communitiesLoading && trendingCommunities.length === 0" class="reference-community-empty">
                    暂无热门社区推荐
                </div>
            </div>
        </v-card>
    </aside>
</template>

<style scoped>
.reference-side-column {
    position: sticky;
    top: 20px;
    display: flex;
    align-self: start;
    flex: 0 0 320px;
    flex-direction: column;
    gap: 24px;
    width: 320px;
    max-height: calc(100vh - var(--v-layout-top) - 36px);
    z-index: 2;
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
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 24px;
    background: rgb(var(--v-theme-surface-container-low));
    box-shadow: none;
}

.reference-widget--loading {
    display: flex;
    flex-direction: column;
    gap: 16px;
}

.widget-heading {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 16px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.78rem;
    font-weight: 500;
    letter-spacing: 0;
    line-height: 1.2;
    text-transform: none;
}

.widget-heading.text-only {
    display: block;
}

.continue-thumb {
    overflow: hidden;
    border-radius: 14px;
    background: rgb(var(--v-theme-surface-variant));
}

.continue-thumb-image {
    background: rgb(var(--v-theme-surface-container-high));
}

.continue-overlay {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 100%;
    background: rgba(var(--v-theme-scrim), 0.14);
}

.continue-title {
    display: -webkit-box;
    margin: 14px 0 14px;
    overflow: hidden;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.94rem;
    font-weight: 500;
    line-height: 1.35;
    text-overflow: ellipsis;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
}

.continue-time {
    display: flex;
    justify-content: space-between;
    margin-bottom: 7px;
    color: rgb(var(--v-theme-on-surface-variant));
    font-size: 0.68rem;
    font-weight: 500;
}

.reference-loading-list {
    display: flex;
    flex-direction: column;
    gap: 14px;
}

.reference-loading-bar {
    border-radius: 999px;
    overflow: hidden;
}

.reference-loading-panel {
    border-radius: 14px;
    background: rgb(var(--v-theme-surface-container-high));
}

.reference-loading-panel--media {
    height: 166px;
}

.reference-loading-row {
    display: flex;
    align-items: center;
    gap: 12px;
}

.reference-loading-avatar {
    width: 38px;
    height: 38px;
    flex: 0 0 38px;
    border-radius: 999px;
    background: rgb(var(--v-theme-surface-container-high));
}

.reference-loading-copy {
    display: flex;
    min-width: 0;
    flex: 1;
    flex-direction: column;
    gap: 8px;
}

.reference-loading-line {
    border-radius: 999px;
    background: rgb(var(--v-theme-surface-container-high));
}

.reference-loading-line--title {
    width: 72%;
    height: 14px;
}

.reference-loading-line--meta {
    width: 46%;
    height: 11px;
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
    padding: 4px;
    border-radius: 14px;
    cursor: pointer;
    transition: background-color 0.18s ease;
}

.reference-community-row:hover {
    background: rgba(var(--v-theme-on-surface), var(--meow-state-hover-opacity));
}

.reference-community-empty {
    color: rgb(var(--v-theme-on-surface-variant));
    font-size: 0.78rem;
    font-weight: 500;
}

.reference-community-avatar {
    display: flex;
    align-items: center;
    justify-content: center;
    flex: 0 0 38px;
    width: 38px;
    height: 38px;
    overflow: hidden;
    border-radius: 999px;
    background: rgb(var(--v-theme-surface-container-high));
    font-size: 0.82rem;
    font-weight: 600;
}

.reference-community-avatar.is-primary,
.reference-community-avatar.is-blue {
    background: #dbeafe;
    color: #2563eb;
}

.reference-community-avatar.is-secondary,
.reference-community-avatar.is-purple {
    background: #f3e8ff;
    color: #9333ea;
}

.reference-community-avatar.is-info,
.reference-community-avatar.is-teal {
    background: #ccfbf1;
    color: #0d9488;
}

.reference-community-avatar.is-warning,
.reference-community-avatar.is-amber {
    background: #fef3c7;
    color: #d97706;
}

.reference-community-copy {
    min-width: 0;
}

.reference-community-name {
    overflow: hidden;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.9rem;
    font-weight: 500;
    line-height: 1.25;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.reference-community-meta {
    margin-top: 2px;
    color: rgb(var(--v-theme-on-surface-variant));
    font-size: 0.78rem;
    font-weight: 400;
    line-height: 1.2;
}

.see-all-reference {
    margin-top: 16px;
    font-weight: 500;
}

.join-reference {
    min-width: 52px;
    margin-left: auto;
    border-radius: 16px;
    color: rgb(var(--v-theme-on-secondary-container)) !important;
    background: rgb(var(--v-theme-secondary-container)) !important;
    font-size: 0.76rem;
    font-weight: 500;
    transition:
        background-color 0.18s ease,
        color 0.18s ease;
}

.join-reference:hover {
    background: color-mix(in srgb, rgb(var(--v-theme-secondary-container)) 90%, rgb(var(--v-theme-surface))) !important;
}

.join-reference:active {
    background: color-mix(in srgb, rgb(var(--v-theme-secondary-container)) 82%, rgb(var(--v-theme-surface))) !important;
}

.join-reference.is-followed {
    color: rgb(var(--v-theme-primary)) !important;
    background: rgb(var(--v-theme-primary-container)) !important;
}

.reference-footnote {
    flex: 0 0 auto;
    padding: 0 8px;
    color: rgba(var(--v-theme-on-surface-variant), 0.72);
    font-size: 0.74rem;
    font-weight: 400;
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
        max-height: none;
        overflow: visible;
    }
}
</style>
