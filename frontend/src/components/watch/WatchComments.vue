<script setup lang="ts">
const comments = [
    {
        user: 'DevMaster',
        time: '2h ago',
        text: 'This modular widget setup is exactly what I was looking for. Brilliant approach!',
    },
    {
        user: 'ReactNewbie',
        time: '5h ago',
        text: 'I got stuck on Chapter 2, but the auto-highlighting helped me sync back up. TLDR mode is gold.',
    },
    {
        user: 'CodeNinja',
        time: '1 day ago',
        text: 'Can we get a follow-up on deployment? Would love to see the production build steps.',
    },
    {
        user: 'DesignPro',
        time: '2 days ago',
        text: 'Love the UI — very clean and accessible. Great work!',
    },
]

const commentInput = ''
</script>

<template>
    <div class="comments-panel">
        <!-- Header -->
        <div class="comments-header">
            <span class="comments-count">342 Comments</span>
            <span class="comments-sort">Top</span>
        </div>

        <!-- Comment list -->
        <div class="comments-list">
            <div v-for="(c, i) in comments" :key="i" class="comment-item">
                <div class="comment-avatar">{{ c.user[0] }}</div>
                <div class="comment-body">
                    <p class="comment-user">
                        {{ c.user }}
                        <span class="comment-time">{{ c.time }}</span>
                    </p>
                    <p class="comment-text">{{ c.text }}</p>
                </div>
            </div>
        </div>

        <!-- Input -->
        <div class="comments-input-row">
            <div class="comment-input-avatar">Y</div>
            <input type="text" placeholder="Add a comment..." class="comment-input" />
        </div>
    </div>
</template>

<style scoped>
.comments-panel {
    display: flex;
    flex-direction: column;
    height: 100%;
    padding: 16px;
    background: rgb(var(--v-theme-surface));
}

.comments-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding-bottom: 12px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    flex-shrink: 0;
    margin-bottom: 4px;
}

.comments-count {
    font-size: 14px;
    font-weight: 700;
    color: rgb(var(--v-theme-on-surface));
}

.comments-sort {
    font-size: 11px;
    color: rgba(var(--v-theme-on-surface), 0.5);
    background: rgba(var(--v-theme-on-surface), 0.05);
    padding: 4px 10px;
    border-radius: 100px;
}

.comments-list {
    flex: 1;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 20px;
    padding-right: 2px;
    scrollbar-width: none;
    -ms-overflow-style: none;
}

.comments-list::-webkit-scrollbar {
    display: none;
}

.comment-item {
    display: flex;
    gap: 12px;
}

.comment-avatar {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    background: linear-gradient(135deg, #dbeafe, #c7d2fe);
    border: 1px solid rgba(59, 130, 246, 0.2);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    font-weight: 700;
    color: #1d4ed8;
    flex-shrink: 0;
}

.comment-body {
    min-width: 0;
}

.comment-user {
    font-size: 12px;
    font-weight: 700;
    color: rgb(var(--v-theme-on-surface));
    margin: 0 0 2px;
}

.comment-time {
    font-weight: 400;
    color: rgba(var(--v-theme-on-surface), 0.4);
    margin-left: 8px;
}

.comment-text {
    font-size: 14px;
    color: rgba(var(--v-theme-on-surface), 0.7);
    line-height: 1.5;
    margin: 4px 0 0;
}

.comments-input-row {
    display: flex;
    align-items: center;
    gap: 10px;
    padding-top: 12px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    flex-shrink: 0;
    margin-top: auto;
}

.comment-input-avatar {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: linear-gradient(135deg, #dbeafe, #c7d2fe);
    border: 1px solid rgba(59, 130, 246, 0.2);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 11px;
    font-weight: 700;
    color: #1d4ed8;
    flex-shrink: 0;
}

.comment-input {
    flex: 1;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.1);
    border-radius: 100px;
    padding: 8px 16px;
    font-size: 14px;
    background: rgba(var(--v-theme-on-surface), 0.03);
    color: rgb(var(--v-theme-on-surface));
    outline: none;
    transition: border-color 0.15s;
}

.comment-input:focus {
    border-color: rgb(var(--v-theme-primary));
    background: rgb(var(--v-theme-surface));
}

.comment-input::placeholder {
    color: rgba(var(--v-theme-on-surface), 0.35);
}
</style>
