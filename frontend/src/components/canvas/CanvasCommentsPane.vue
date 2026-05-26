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

const items = computed(() => props.comments?.items ?? [])
const total = computed(() => props.comments?.total ?? 0)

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
</script>

<template>
    <div class="canvas-comments">
        <v-alert v-if="error" type="warning" variant="tonal" density="compact" class="canvas-comments__alert">
            {{ error }}
        </v-alert>

        <div class="canvas-comments__header">
            <span>{{ total }} &#26465;&#35780;&#35770;</span>
            <v-chip size="x-small" class="canvas-comments__sort">&#28909;&#38376;</v-chip>
        </div>

        <div class="canvas-comments__list">
            <div v-if="loading" class="canvas-comments__state">&#27491;&#22312;&#21152;&#36733;&#35780;&#35770;</div>
            <div v-else-if="items.length === 0" class="canvas-comments__state">&#26242;&#26080;&#35780;&#35770;</div>

            <template v-else>
                <div v-for="comment in items" :key="comment.id" class="canvas-comments__thread">
                    <div class="canvas-comments__item">
                        <div class="canvas-comments__avatar">{{ authorInitial(comment) }}</div>
                        <div class="canvas-comments__body">
                            <p class="canvas-comments__user">
                                {{ comment.author.nickname }}
                                <span>{{ formatTime(comment.createdAt) }}</span>
                            </p>
                            <p class="canvas-comments__text">{{ comment.content }}</p>
                            <div class="canvas-comments__actions">
                                <span>{{ comment.likeCount }} &#20010;&#36190;</span>
                                <button type="button" @click="replyingTo = comment">&#22238;&#22797;</button>
                            </div>
                        </div>
                    </div>

                    <div v-if="comment.replies?.length" class="canvas-comments__replies">
                        <div
                            v-for="reply in comment.replies"
                            :key="reply.id"
                            class="canvas-comments__item canvas-comments__item--reply"
                        >
                            <div class="canvas-comments__avatar">{{ authorInitial(reply) }}</div>
                            <div class="canvas-comments__body">
                                <p class="canvas-comments__user">
                                    {{ reply.author.nickname }}
                                    <span>{{ formatTime(reply.createdAt) }}</span>
                                </p>
                                <p class="canvas-comments__text">{{ reply.content }}</p>
                                <div class="canvas-comments__actions">
                                    <span>{{ reply.likeCount }} &#20010;&#36190;</span>
                                    <button type="button" @click="replyingTo = reply">&#22238;&#22797;</button>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div
                        v-if="replyingTo && (replyingTo.id === comment.id || replyingTo.rootId === comment.id)"
                        class="canvas-comments__reply-row"
                    >
                        <input
                            v-model="replyDraft"
                            class="canvas-comments__input"
                            type="text"
                            :placeholder="`\u56de\u590d ${replyingTo.author.nickname}`"
                            @keyup.enter="submitReply"
                        />
                        <v-btn size="x-small" variant="tonal" :loading="posting" @click="submitReply">&#21457;&#36865;</v-btn>
                        <v-btn size="x-small" variant="text" @click="replyingTo = null">&#21462;&#28040;</v-btn>
                    </div>
                </div>
            </template>
        </div>

        <div class="canvas-comments__input-row">
            <div class="canvas-comments__avatar canvas-comments__avatar--self">Me</div>
            <input
                v-model="draft"
                class="canvas-comments__input"
                type="text"
                placeholder="&#28155;&#21152;&#35780;&#35770;..."
                @keyup.enter="submitRoot"
            />
            <v-btn size="x-small" variant="tonal" :loading="posting" @click="submitRoot">&#21457;&#36865;</v-btn>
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
    background: rgba(var(--v-theme-on-surface), 0.05) !important;
    color: rgba(var(--v-theme-on-surface), 0.62) !important;
    font-size: 11px;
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
    padding: 10px;
    border-radius: 8px;
    background: rgba(var(--v-theme-on-surface), 0.035);
}

.canvas-comments__replies {
    display: flex;
    flex-direction: column;
    gap: 8px;
    margin-left: 38px;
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
}

.canvas-comments__avatar--self {
    width: 24px;
    height: 24px;
    font-size: 10px;
}

.canvas-comments__body {
    min-width: 0;
}

.canvas-comments__user {
    margin: 0;
    color: rgb(var(--v-theme-on-surface));
    font-size: 12px;
    font-weight: 800;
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
    gap: 10px;
    margin-top: 6px;
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 11px;
    font-weight: 700;
}

.canvas-comments__actions button {
    border: 0;
    padding: 0;
    background: transparent;
    color: rgb(var(--v-theme-primary));
    cursor: pointer;
    font: inherit;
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

.canvas-comments__reply-row {
    margin-left: 38px;
    padding-top: 0;
    border-top: 0;
}

.canvas-comments__input {
    min-width: 0;
    flex: 1;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.12);
    border-radius: 999px;
    outline: none;
    background: rgba(var(--v-theme-on-surface), 0.035);
    color: rgb(var(--v-theme-on-surface));
    font-size: 12px;
    padding: 8px 12px;
    transition: border-color 0.15s ease, background-color 0.15s ease;
}

.canvas-comments__input:focus {
    border-color: rgb(var(--v-theme-primary));
    background: rgb(var(--v-theme-surface));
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
