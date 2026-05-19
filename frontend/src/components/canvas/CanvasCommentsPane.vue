<script setup lang="ts">
const comments = [
    {
        user: 'DevMaster',
        time: '2h',
        text: 'This modular widget setup is exactly what I was looking for. Brilliant approach!',
    },
    {
        user: 'ReactNewbie',
        time: '5h',
        text: 'I got stuck on Chapter 2, but the auto-highlighting helped me sync back up.',
    },
    {
        user: 'CodeNinja',
        time: '1d',
        text: 'Can we get a follow-up on deployment? Would love to see the production build steps.',
    },
]
</script>

<template>
    <div class="canvas-comments">
        <div class="canvas-comments__header">
            <span>342 Comments</span>
            <v-chip size="x-small" class="canvas-comments__sort">Top</v-chip>
        </div>

        <div class="canvas-comments__list">
            <div v-for="comment in comments" :key="comment.user" class="canvas-comments__item">
                <div class="canvas-comments__avatar">{{ comment.user[0] }}</div>
                <div class="canvas-comments__body">
                    <p class="canvas-comments__user">
                        {{ comment.user }}
                        <span>{{ comment.time }}</span>
                    </p>
                    <p class="canvas-comments__text">{{ comment.text }}</p>
                </div>
            </div>
        </div>

        <div class="canvas-comments__input-row">
            <div class="canvas-comments__avatar canvas-comments__avatar--self">Y</div>
            <input class="canvas-comments__input" type="text" placeholder="Add a comment..." />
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

.canvas-comments__item {
    display: flex;
    gap: 10px;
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

.canvas-comments__input-row {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 12px;
    padding-top: 12px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    flex-shrink: 0;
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
</style>
