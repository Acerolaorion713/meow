<script setup lang="ts">
import { computed, ref } from 'vue'
import type { CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

const props = defineProps<{
    comments: CanvasCommentPage | null
    loading?: boolean
    posting?: boolean
    error?: string | null
}>()

const emit = defineEmits<{
    createComment: [content: string, parentId?: string | number | null, rootId?: string | number | null]
}>()

const draft = ref('')
const replyDraft = ref('')
const replyingTo = ref<CanvasCommentItem | null>(null)
const sortMode = ref<'hot' | 'latest'>('hot')
const expandedThreads = ref<Record<string, boolean>>({})
const likedComments = ref<Record<string, boolean>>({})
const localLikeCounts = ref<Record<string, number>>({})

const items = computed(() => props.comments?.items ?? [])
const total = computed(() => props.comments?.total ?? 0)
const sortedItems = computed(() => {
    const list = [...items.value]
    if (sortMode.value === 'latest') {
        return list.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    }
    return list.sort((a, b) => displayLikeCount(b) - displayLikeCount(a))
})

function authorInitial(comment: CanvasCommentItem): string {
    return comment.author.nickname[0] ?? '?'
}

function formatTime(value: string): string {
    return new Intl.DateTimeFormat('zh-CN', {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
    }).format(new Date(value))
}

function submitRoot(): void {
    const content = draft.value.trim()
    if (!content) return
    emit('createComment', content, null, null)
    draft.value = ''
}

function submitReply(): void {
    const target = replyingTo.value
    const content = replyDraft.value.trim()
    if (!target || !content) return
    emit('createComment', content, target.id, target.rootId ?? target.parentId ?? target.id)
    replyDraft.value = ''
    replyingTo.value = null
}

function commentKey(comment: CanvasCommentItem): string {
    return String(comment.id)
}

function displayLikeCount(comment: CanvasCommentItem): number {
    return localLikeCounts.value[commentKey(comment)] ?? comment.likeCount
}

function isCommentLiked(comment: CanvasCommentItem): boolean {
    return likedComments.value[commentKey(comment)] ?? Boolean(comment.liked)
}

function toggleCommentLike(comment: CanvasCommentItem): void {
    const key = commentKey(comment)
    const liked = isCommentLiked(comment)
    likedComments.value = { ...likedComments.value, [key]: !liked }
    localLikeCounts.value = {
        ...localLikeCounts.value,
        [key]: Math.max(0, displayLikeCount(comment) + (liked ? -1 : 1)),
    }
}

function visibleReplies(comment: CanvasCommentItem): CanvasCommentItem[] {
    if (expandedThreads.value[commentKey(comment)]) return comment.replies
    return comment.replies.slice(0, 2)
}

function hiddenReplyCount(comment: CanvasCommentItem): number {
    return Math.max(0, comment.replies.length - 2)
}

function toggleReplies(comment: CanvasCommentItem): void {
    const key = commentKey(comment)
    expandedThreads.value = { ...expandedThreads.value, [key]: !expandedThreads.value[key] }
}

function isReplyingInThread(comment: CanvasCommentItem): boolean {
    if (!replyingTo.value) return false
    return replyingTo.value.id === comment.id || replyingTo.value.rootId === comment.id || replyingTo.value.parentId === comment.id
}

function replyPlaceholder(): string {
    const target = replyingTo.value
    return `\u56de\u590d ${target ? target.author.nickname : ''}`.trim()
}
</script>

<template>
    <div class="canvas-comments">
        <v-alert v-if="error" type="warning" variant="tonal" density="compact" class="canvas-comments__alert">
            {{ error }}
        </v-alert>

        <div class="canvas-comments__header">
            <span>{{ total }} &#26465;&#35780;&#35770;</span>
            <div class="canvas-comments__sort" role="tablist" aria-label="评论排序">
                <button :class="{ 'is-active': sortMode === 'hot' }" type="button" @click="sortMode = 'hot'">&#28909;&#38376;</button>
                <button :class="{ 'is-active': sortMode === 'latest' }" type="button" @click="sortMode = 'latest'">&#26368;&#26032;</button>
            </div>
        </div>

        <div class="canvas-comments__list">
            <div v-if="loading" class="canvas-comments__state">&#27491;&#22312;&#21152;&#36733;&#35780;&#35770;</div>
            <div v-else-if="items.length === 0" class="canvas-comments__state">&#26242;&#26080;&#35780;&#35770;</div>

            <template v-else>
                <div v-for="comment in sortedItems" :key="comment.id" class="canvas-comments__thread">
                    <div class="canvas-comments__item">
                        <RouterLink class="canvas-comments__avatar" :to="{ name: 'public-profile', params: { userId: comment.author.id } }">
                            <v-img v-if="comment.author.avatarUrl" :src="comment.author.avatarUrl" :alt="comment.author.nickname" />
                            <span v-else>{{ authorInitial(comment) }}</span>
                        </RouterLink>
                        <div class="canvas-comments__body">
                            <p class="canvas-comments__user">
                                <RouterLink :to="{ name: 'public-profile', params: { userId: comment.author.id } }">
                                    {{ comment.author.nickname }}
                                </RouterLink>
                                <span>{{ formatTime(comment.createdAt) }}</span>
                            </p>
                            <p class="canvas-comments__text">{{ comment.content }}</p>
                            <div class="canvas-comments__actions">
                                <button
                                    class="canvas-comments__like"
                                    :class="{ 'is-active': isCommentLiked(comment) }"
                                    type="button"
                                    @click="toggleCommentLike(comment)"
                                >
                                    <v-icon :icon="isCommentLiked(comment) ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="14" />
                                    <span>{{ displayLikeCount(comment) }}</span>
                                </button>
                                <button type="button" @click="replyingTo = comment">&#22238;&#22797;</button>
                            </div>
                        </div>
                    </div>

                    <div v-if="comment.replies?.length" class="canvas-comments__replies">
                        <div
                            v-for="reply in visibleReplies(comment)"
                            :key="reply.id"
                            class="canvas-comments__item canvas-comments__item--reply"
                        >
                            <RouterLink class="canvas-comments__avatar" :to="{ name: 'public-profile', params: { userId: reply.author.id } }">
                                <v-img v-if="reply.author.avatarUrl" :src="reply.author.avatarUrl" :alt="reply.author.nickname" />
                                <span v-else>{{ authorInitial(reply) }}</span>
                            </RouterLink>
                            <div class="canvas-comments__body">
                                <p class="canvas-comments__user">
                                    <RouterLink :to="{ name: 'public-profile', params: { userId: reply.author.id } }">
                                        {{ reply.author.nickname }}
                                    </RouterLink>
                                    <span>{{ formatTime(reply.createdAt) }}</span>
                                </p>
                                <p class="canvas-comments__text">{{ reply.content }}</p>
                                <div class="canvas-comments__actions">
                                    <button
                                        class="canvas-comments__like"
                                        :class="{ 'is-active': isCommentLiked(reply) }"
                                        type="button"
                                        @click="toggleCommentLike(reply)"
                                    >
                                        <v-icon :icon="isCommentLiked(reply) ? 'mdi-thumb-up' : 'mdi-thumb-up-outline'" size="14" />
                                        <span>{{ displayLikeCount(reply) }}</span>
                                    </button>
                                    <button type="button" @click="replyingTo = reply">&#22238;&#22797;</button>
                                </div>
                            </div>
                        </div>
                        <button
                            v-if="hiddenReplyCount(comment) > 0 || expandedThreads[commentKey(comment)]"
                            class="canvas-comments__expand"
                            type="button"
                            @click="toggleReplies(comment)"
                        >
                            <span v-if="expandedThreads[commentKey(comment)]">&#25910;&#36215;&#22238;&#22797;</span>
                            <span v-else>&#23637;&#24320;&#26356;&#22810;&#22238;&#22797; ({{ hiddenReplyCount(comment) }})</span>
                            <v-icon :icon="expandedThreads[commentKey(comment)] ? 'mdi-chevron-up' : 'mdi-chevron-down'" size="15" />
                        </button>
                    </div>

                    <div
                        v-if="isReplyingInThread(comment)"
                        class="canvas-comments__reply-row"
                    >
                        <input
                            v-model="replyDraft"
                            class="canvas-comments__input"
                            type="text"
                            :placeholder="replyPlaceholder()"
                            @keyup.enter="submitReply"
                        />
                        <v-btn
                            class="canvas-comments__send"
                            size="x-small"
                            variant="flat"
                            prepend-icon="mdi-send"
                            :loading="posting"
                            :disabled="!replyDraft.trim()"
                            @click="submitReply"
                        >
                            &#21457;&#36865;
                        </v-btn>
                        <v-btn size="x-small" variant="text" @click="replyingTo = null">&#21462;&#28040;</v-btn>
                    </div>
                </div>
            </template>
        </div>

        <div class="canvas-comments__input-row">
            <div class="canvas-comments__avatar canvas-comments__avatar--self">Me</div>
            <div class="canvas-comments__input-shell">
                <input
                    v-model="draft"
                    class="canvas-comments__input"
                    type="text"
                    placeholder="&#28155;&#21152;&#35780;&#35770;..."
                    @keyup.enter="submitRoot"
                />
                <button class="canvas-comments__input-tool" type="button" aria-label="添加表情">
                    <v-icon icon="mdi-emoticon-outline" size="19" />
                </button>
                <button class="canvas-comments__input-tool" type="button" aria-label="添加图片">
                    <v-icon icon="mdi-image-outline" size="19" />
                </button>
            </div>
            <v-btn
                class="canvas-comments__send"
                size="x-small"
                variant="flat"
                prepend-icon="mdi-send"
                :loading="posting"
                :disabled="!draft.trim()"
                @click="submitRoot"
            >
                &#21457;&#36865;
            </v-btn>
        </div>
    </div>
</template>

<style scoped>
.canvas-comments {
    display: flex;
    flex-direction: column;
    height: 100%;
    padding: 16px;
    background: rgb(var(--v-theme-surface));
}

.canvas-comments__alert {
    margin-bottom: 10px;
}

.canvas-comments__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 14px;
    flex-shrink: 0;
}

.canvas-comments__header span {
    color: rgb(var(--v-theme-on-surface));
    font-size: 14px;
    font-weight: 800;
}

.canvas-comments__sort {
    display: inline-flex;
    gap: 2px;
    padding: 3px;
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.055);
}

.canvas-comments__sort button {
    border: 0;
    border-radius: 999px;
    background: transparent;
    color: rgba(var(--v-theme-on-surface), 0.62);
    cursor: pointer;
    font-size: 11px;
    font-weight: 800;
    line-height: 1;
    padding: 8px 13px;
    transition: background-color 0.18s ease, box-shadow 0.18s ease, color 0.18s ease, transform 0.18s ease;
}

.canvas-comments__sort button:hover {
    transform: translateY(-1px);
    color: rgb(var(--v-theme-primary));
}

.canvas-comments__sort button:active {
    transform: translateY(1px) scale(0.98);
}

.canvas-comments__sort button.is-active {
    background: rgb(var(--v-theme-primary));
    color: #fff;
    box-shadow: 0 6px 14px rgba(var(--v-theme-primary), 0.24);
}

.canvas-comments__list {
    display: flex;
    flex: 1;
    min-height: 0;
    flex-direction: column;
    gap: 18px;
    overflow-y: auto;
    padding-right: 4px;
    scrollbar-width: none;
}

.canvas-comments__list::-webkit-scrollbar {
    display: none;
}

.canvas-comments__thread {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.canvas-comments__item {
    display: flex;
    gap: 10px;
}

.canvas-comments__item--reply {
    padding: 0 0 0 14px;
    border-left: 1px solid rgba(var(--v-theme-primary), 0.14);
}

.canvas-comments__replies {
    display: flex;
    flex-direction: column;
    gap: 12px;
    margin-left: 14px;
    padding-left: 26px;
    position: relative;
}

.canvas-comments__replies::before {
    content: '';
    position: absolute;
    top: 2px;
    bottom: 0;
    left: 0;
    width: 1px;
    background: rgba(var(--v-theme-on-surface), 0.09);
}

.canvas-comments__avatar {
    display: flex;
    width: 28px;
    height: 28px;
    align-items: center;
    justify-content: center;
    flex: 0 0 auto;
    border: 1px solid rgba(var(--v-theme-primary), 0.28);
    border-radius: 50%;
    background: rgba(var(--v-theme-primary), 0.08);
    color: rgb(var(--v-theme-primary));
    font-size: 12px;
    font-weight: 800;
    overflow: hidden;
    text-decoration: none;
}

.canvas-comments__avatar--self {
    width: 24px;
    height: 24px;
    font-size: 10px;
}

.canvas-comments__body {
    min-width: 0;
    flex: 1;
}

.canvas-comments__user {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 12px;
    font-weight: 800;
}

.canvas-comments__user a {
    color: inherit;
    text-decoration: none;
}

.canvas-comments__user a:hover {
    color: rgb(var(--v-theme-primary));
}

.canvas-comments__user span {
    margin-left: 6px;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 10px;
    font-weight: 600;
}

.canvas-comments__text {
    margin: 4px 0 0;
    color: rgba(var(--v-theme-on-surface), 0.72);
    font-size: 14px;
    line-height: 1.45;
}

.canvas-comments__actions {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 6px;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 11px;
    font-weight: 700;
}

.canvas-comments__actions button {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    border: 0;
    padding: 0;
    background: transparent;
    color: rgba(var(--v-theme-on-surface), 0.52);
    cursor: pointer;
    font: inherit;
    transition: color 0.16s ease, opacity 0.16s ease, transform 0.16s ease;
}

.canvas-comments__like {
    width: 38px;
    justify-content: flex-start;
    font-variant-numeric: tabular-nums;
}

.canvas-comments__actions button:hover,
.canvas-comments__like.is-active {
    color: rgb(var(--v-theme-primary));
}

.canvas-comments__actions button:hover {
    transform: translateY(-1px);
}

.canvas-comments__actions button:active {
    transform: translateY(1px) scale(0.98);
}

.canvas-comments__more {
    display: none;
}

.canvas-comments__more {
    width: 18px;
    justify-content: center;
}

.canvas-comments__expand {
    display: inline-flex;
    width: fit-content;
    align-items: center;
    gap: 4px;
    border: 1px solid rgba(var(--v-theme-primary), 0.28);
    border-radius: 999px;
    background: rgb(var(--v-theme-surface));
    color: rgb(var(--v-theme-primary));
    cursor: pointer;
    font-size: 12px;
    font-weight: 800;
    margin-left: 14px;
    padding: 7px 13px;
    transition: background-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.canvas-comments__expand:hover {
    background: rgba(var(--v-theme-primary), 0.06);
    box-shadow: 0 8px 18px rgba(var(--v-theme-primary), 0.08);
    transform: translateY(-1px);
}

.canvas-comments__expand:active {
    transform: translateY(1px) scale(0.98);
}

.canvas-comments__input-row,
.canvas-comments__reply-row {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 12px;
    padding-top: 12px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    flex-shrink: 0;
}

.canvas-comments__input-row {
    min-height: 58px;
    padding: 10px 10px 10px 0;
}

.canvas-comments__input-row .canvas-comments__avatar {
    margin-left: 2px;
}

.canvas-comments__reply-row {
    margin-left: 42px;
    padding-top: 0;
    border-top: 0;
}

.canvas-comments__input-shell {
    display: flex;
    min-width: 0;
    height: 38px;
    align-items: center;
    flex: 1;
    gap: 4px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.1);
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.035);
    padding: 0 12px;
    transition: border-color 0.18s ease, background-color 0.18s ease, box-shadow 0.18s ease;
}

.canvas-comments__input-shell:focus-within {
    border-color: rgb(var(--v-theme-primary));
    background: rgb(var(--v-theme-surface));
    box-shadow: 0 0 0 3px rgba(var(--v-theme-primary), 0.1);
}

.canvas-comments__input-tool {
    display: none;
    width: 28px;
    height: 28px;
    align-items: center;
    justify-content: center;
    flex: 0 0 auto;
    border: 0;
    border-radius: 999px;
    background: transparent;
    color: rgba(var(--v-theme-on-surface), 0.58);
    cursor: pointer;
    transition: background-color 0.16s ease, color 0.16s ease, transform 0.16s ease;
}

.canvas-comments__input-tool:hover {
    background: rgba(var(--v-theme-primary), 0.08);
    color: rgb(var(--v-theme-primary));
    transform: translateY(-1px);
}

.canvas-comments__input-tool:active {
    transform: translateY(1px) scale(0.98);
}

.canvas-comments__input {
    min-width: 0;
    flex: 1;
    border: 0;
    border-radius: 0;
    outline: none;
    background: transparent;
    color: rgb(var(--v-theme-on-surface));
    font-size: 12px;
    padding: 0;
}

.canvas-comments__input:focus {
    background: transparent;
}

.canvas-comments__reply-row > .canvas-comments__input {
    height: 34px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.12);
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.035);
    padding: 0 12px;
    transition: border-color 0.18s ease, background-color 0.18s ease, box-shadow 0.18s ease;
}

.canvas-comments__reply-row > .canvas-comments__input:focus {
    border-color: rgb(var(--v-theme-primary));
    background: rgb(var(--v-theme-surface));
    box-shadow: 0 0 0 3px rgba(var(--v-theme-primary), 0.1);
}

.canvas-comments__send {
    background: rgb(var(--v-theme-primary)) !important;
    color: #fff !important;
    font-weight: 800;
    border-radius: 999px !important;
    min-width: 76px !important;
    height: 34px !important;
    box-shadow: 0 8px 18px rgba(var(--v-theme-primary), 0.24);
    transition: box-shadow 0.18s ease, opacity 0.18s ease, transform 0.18s ease;
}

.canvas-comments__send:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 22px rgba(var(--v-theme-primary), 0.3);
}

.canvas-comments__send:active {
    transform: translateY(1px) scale(0.98);
    box-shadow: 0 5px 12px rgba(var(--v-theme-primary), 0.2);
}

.canvas-comments__send:disabled {
    opacity: 0.6;
    box-shadow: none;
    transform: none;
}

.canvas-comments__state {
    display: flex;
    min-height: 120px;
    align-items: center;
    justify-content: center;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 13px;
    font-weight: 700;
}
</style>
