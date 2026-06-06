<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useLocalShare } from '@/composables/common'
import { useAuthStore } from '@/stores/auth'
import type { CanvasAuthorSummary, CanvasTutorialSummary, CanvasViewerState } from '@/types/canvas'
import { formatCount, formatDate } from '@/utils/format'

const props = defineProps<{
    tutorial: CanvasTutorialSummary | null
    author: CanvasAuthorSummary | null
    viewerState: CanvasViewerState | null
    commentsActive?: boolean
}>()

const emit = defineEmits<{
    toggleLike: []
    toggleSave: []
    toggleSubscribe: []
}>()

const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()
const { share, getTutorialShareUrl } = useLocalShare()
const pressedAction = ref<'like' | 'comments' | 'share' | 'save' | null>(null)

function pulse(action: NonNullable<typeof pressedAction.value>): void {
    pressedAction.value = action
    window.setTimeout(() => {
        if (pressedAction.value === action) pressedAction.value = null
    }, 220)
}

function openComments(): void {
    pulse('comments')
    window.dispatchEvent(new CustomEvent('meow:canvas-toggle-comments'))
}

function requireLogin(): boolean {
    if (authStore.isAuthenticated) {
        return true
    }

    void router.push({
        path: route.path,
        query: {
            ...route.query,
            auth: '1',
            redirect: route.fullPath,
        },
        hash: route.hash,
    })
    return false
}

async function shareTutorial(): Promise<void> {
    if (!props.tutorial) return
    pulse('share')
    try {
        await share({
            title: props.tutorial.title,
            text: props.tutorial.summary,
            url: getTutorialShareUrl(props.tutorial.id),
        })
    } catch {
        return
    }
}

function toggleLike(): void {
    if (!requireLogin()) return
    pulse('like')
    emit('toggleLike')
}

function toggleSave(): void {
    if (!requireLogin()) return
    pulse('save')
    emit('toggleSave')
}

function toggleSubscribe(): void {
    if (!requireLogin()) return
    emit('toggleSubscribe')
}
</script>

<template>
    <div class="canvas-info">
        <template v-if="tutorial && author">
            <div class="canvas-info__author">
                <RouterLink class="canvas-info__avatar-link" :to="{ name: 'public-profile', params: { userId: author.id } }">
                    <v-avatar size="36" class="canvas-info__avatar">
                        <v-img v-if="author.avatarUrl" :src="author.avatarUrl" :alt="author.nickname" />
                        <span v-else>{{ author.nickname[0] }}</span>
                    </v-avatar>
                </RouterLink>

                <div class="canvas-info__channel">
                    <RouterLink class="canvas-info__name" :to="{ name: 'public-profile', params: { userId: author.id } }">
                        <span>{{ author.nickname }}</span>
                        <v-icon icon="mdi-check-circle" size="14" color="primary" />
                    </RouterLink>
                    <p>{{ formatCount(author.subscriberCount) }} &#20301;&#35746;&#38405;&#32773;</p>
                </div>

                <v-btn
                    class="canvas-info__subscribe"
                    variant="flat"
                    size="small"
                    rounded="pill"
                    @click="toggleSubscribe"
                >
                    <span v-if="author.subscribed || viewerState?.subscribed">&#24050;&#35746;&#38405;</span>
                    <span v-else>&#35746;&#38405;</span>
                </v-btn>
            </div>

            <h1 class="canvas-info__title">{{ tutorial.title }}</h1>
            <p class="canvas-info__meta">
                {{ formatCount(tutorial.stats.viewCount) }} &#27425;&#35266;&#30475;
                <span v-if="tutorial.publishedAt"> &middot; {{ formatDate(tutorial.publishedAt) }}</span>
            </p>

            <div class="canvas-info__actions">
                <v-tooltip :text="viewerState?.liked ? '取消点赞' : '点赞'" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <button
                            v-bind="tooltipProps"
                            class="canvas-info__action"
                            :class="{ 'canvas-info__action--active': viewerState?.liked, 'canvas-info__action--pressed': pressedAction === 'like' }"
                            type="button"
                            @click="toggleLike"
                        >
                            <v-icon :icon="viewerState?.liked ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="17" />
                            <span>{{ formatCount(tutorial.stats.likeCount) }}</span>
                        </button>
                    </template>
                </v-tooltip>
                <v-tooltip text="评论" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <button
                            v-bind="tooltipProps"
                            class="canvas-info__action"
                            :class="{ 'canvas-info__action--active': commentsActive, 'canvas-info__action--pressed': pressedAction === 'comments' }"
                            type="button"
                            @click="openComments"
                        >
                            <v-icon icon="mdi-comment-outline" size="17" />
                            <span>{{ formatCount(tutorial.stats.commentCount) }}</span>
                        </button>
                    </template>
                </v-tooltip>
                <v-tooltip text="分享" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <button
                            v-bind="tooltipProps"
                            class="canvas-info__action"
                            :class="{ 'canvas-info__action--pressed': pressedAction === 'share' }"
                            type="button"
                            @click="shareTutorial"
                        >
                            <v-icon icon="mdi-share-variant-outline" size="17" />
                            <span>{{ formatCount(tutorial.stats.shareCount) }}</span>
                        </button>
                    </template>
                </v-tooltip>
                <v-tooltip :text="viewerState?.saved ? '取消收藏' : '收藏'" location="top">
                    <template #activator="{ props: tooltipProps }">
                        <button
                            v-bind="tooltipProps"
                            class="canvas-info__action canvas-info__action--icon-only"
                            :class="{ 'canvas-info__action--active': viewerState?.saved, 'canvas-info__action--pressed': pressedAction === 'save' }"
                            type="button"
                            @click="toggleSave"
                        >
                            <v-icon :icon="viewerState?.saved ? 'mdi-bookmark' : 'mdi-bookmark-outline'" size="18" />
                        </button>
                    </template>
                </v-tooltip>
            </div>

            <p class="canvas-info__description">{{ tutorial.summary }}</p>
            <p v-if="author.bio" class="canvas-info__description canvas-info__description--bio">{{ author.bio }}</p>
        </template>

        <div v-else class="canvas-info__state">&#27491;&#22312;&#21152;&#36733;&#35270;&#39057;&#20449;&#24687;</div>
    </div>
</template>

<style scoped>
.canvas-info {
    height: 100%;
    overflow-y: auto;
    padding: 20px;
    background: rgb(var(--v-theme-surface));
    scrollbar-width: none;
}

.canvas-info::-webkit-scrollbar {
    display: none;
}

.canvas-info__author {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
    margin-bottom: 16px;
}

.canvas-info__avatar-link {
    display: inline-flex;
    color: inherit;
    text-decoration: none;
}

.canvas-info__avatar {
    flex: 0 0 auto;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
}

.canvas-info__channel {
    min-width: 0;
    flex: 1;
}

.canvas-info__name {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 14px;
    font-weight: 600;
    text-decoration: none;
}

.canvas-info__name:hover {
    color: rgb(var(--v-theme-primary));
}

.canvas-info__name span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.canvas-info__channel p {
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.62);
    font-size: 12px;
}

.canvas-info__subscribe {
    flex: 0 0 auto;
    background: rgb(var(--v-theme-primary)) !important;
    color: rgb(var(--v-theme-on-primary)) !important;
    font-size: 12px;
    font-weight: 600;
    box-shadow: none;
    transition: background-color 0.18s ease, color 0.18s ease, opacity 0.18s ease;
}

.canvas-info__subscribe:hover {
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 92%, white) !important;
}

.canvas-info__title {
    margin: 0 0 4px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 16px;
    font-weight: 600;
    line-height: 1.35;
}

.canvas-info__meta {
    margin: 0 0 14px;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 12px;
}

.canvas-info__actions {
    display: flex;
    gap: 8px;
    margin-bottom: 16px;
    flex-wrap: wrap;
}

.canvas-info__action {
    position: relative;
    display: inline-flex;
    width: 64px;
    min-width: 64px;
    height: 34px;
    align-items: center;
    justify-content: center;
    gap: 7px;
    border: 0;
    border-radius: 16px;
    background: rgba(var(--v-theme-on-surface), 0.055);
    color: rgba(var(--v-theme-on-surface), 0.78);
    cursor: pointer;
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    font-weight: 600;
    line-height: 1;
    overflow: hidden;
    padding: 0 13px;
    box-shadow: 0 0 0 rgba(var(--v-theme-primary), 0);
    transition: background-color 0.18s ease, box-shadow 0.18s ease, color 0.18s ease, opacity 0.18s ease;
}

.canvas-info__action::after {
    position: absolute;
    inset: 50%;
    border-radius: inherit;
    background: rgba(var(--v-theme-primary), 0.18);
    content: '';
    opacity: 0;
    pointer-events: none;
    transform: translate(-50%, -50%) scale(0.2);
}

.canvas-info__action:hover {
    background: rgba(var(--v-theme-primary), 0.1);
    color: rgb(var(--v-theme-primary));
    box-shadow: inset 0 0 0 1px rgba(var(--v-theme-primary), 0.12);
}

.canvas-info__action:disabled {
    opacity: 0.6;
    box-shadow: none;
}

.canvas-info__action--pressed {
    animation: canvas-info-action-pop 0.22s ease-out;
}

.canvas-info__action--pressed::after {
    animation: canvas-info-action-ripple 0.22s ease-out;
}

.canvas-info__action--active {
    background: rgba(var(--v-theme-primary), 0.12);
    color: rgb(var(--v-theme-primary));
}

.canvas-info__action--icon-only {
    width: 34px;
    min-width: 34px;
    padding: 0;
}

@keyframes canvas-info-action-pop {
    0% { opacity: 0.84; }
    100% { opacity: 1; }
}

@keyframes canvas-info-action-ripple {
    0% {
        inset: 50%;
        opacity: 0.7;
        transform: translate(-50%, -50%) scale(0.2);
    }

    100% {
        inset: -2px;
        opacity: 0;
        transform: translate(0, 0) scale(1);
    }
}

.canvas-info__description {
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.72);
    font-size: 14px;
    line-height: 1.65;
}

.canvas-info__description--bio {
    margin-top: 12px;
    color: rgba(var(--v-theme-on-surface), 0.58);
    font-size: 13px;
}

.canvas-info__state {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 13px;
    font-weight: 700;
}
</style>
