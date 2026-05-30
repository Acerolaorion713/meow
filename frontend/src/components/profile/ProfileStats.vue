<script setup lang="ts">
import type { ProfileDetailDialogType, ProfileHeaderViewModel } from '@/types/profile'

defineProps<{
    profile: ProfileHeaderViewModel
}>()

const emit = defineEmits<{
    learning: []
    saves: []
    submissions: []
    detail: [type: ProfileDetailDialogType]
}>()
</script>

<template>
    <div class="profile-stats">
        <button class="profile-stat" type="button" @click="emit('learning')">
            <strong>{{ profile.stats.learning }}</strong>
            <span>学习记录</span>
        </button>
        <button class="profile-stat" type="button" @click="emit('saves')">
            <strong>{{ profile.stats.saved }}</strong>
            <span>收藏</span>
        </button>
        <button class="profile-stat" type="button" @click="emit('detail', 'likes')">
            <strong>{{ profile.stats.liked }}</strong>
            <span>点赞</span>
        </button>
        <button class="profile-stat" type="button" @click="emit('detail', 'followingUsers')">
            <strong>{{ profile.stats.followingUsers }}</strong>
            <span>关注用户</span>
        </button>
        <button class="profile-stat" type="button" @click="emit('detail', 'followingCommunities')">
            <strong>{{ profile.stats.followingCommunities }}</strong>
            <span>关注社区</span>
        </button>
        <button class="profile-stat is-primary" type="button" @click="emit('submissions')">
            <strong>{{ profile.stats.submissions }}</strong>
            <span>投稿</span>
        </button>
    </div>
</template>
