<script setup lang="ts">
import type { UserSearchDTO } from '@/types/search'
import { MOCK_MEDIA } from '@/api/mock/mockPaths'

defineProps<{
    user: UserSearchDTO
}>()

const emit = defineEmits<{
    navigate: []
}>()
</script>

<template>
    <v-card class="result-card" variant="flat">
        <v-avatar size="58"><v-img :src="user.avatarUrl ?? MOCK_MEDIA.placeholders.avatar" /></v-avatar>
        <div class="result-card__body">
            <h3>{{ user.nickname }}</h3>
            <p class="meow-muted">@{{ user.username }} · {{ user.level }} · {{ user.tutorialCount }} 个教程 · {{ user.followerCount }} 粉丝</p>
        </div>
        <v-chip :color="user.followed ? 'success' : 'primary'" variant="tonal">{{ user.followed ? '已关注' : '未关注' }}</v-chip>
        <v-btn class="result-action" variant="outlined" size="small" @click.stop="emit('navigate')">主页</v-btn>
    </v-card>
</template>
