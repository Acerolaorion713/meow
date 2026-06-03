<script setup lang="ts">
import type { CommunitySearchDTO } from '@/types/search'
import { MOCK_MEDIA } from '@/api/mock/mockPaths'

defineProps<{
    community: CommunitySearchDTO
}>()

const emit = defineEmits<{
    navigate: []
}>()
</script>

<template>
    <v-card class="result-card" variant="flat">
        <v-avatar size="56" rounded="lg"><v-img :src="community.avatarUrl ?? MOCK_MEDIA.placeholders.community" /></v-avatar>
        <div class="result-card__body">
            <h3>{{ community.name }}</h3>
            <p class="meow-muted">{{ community.slug }} · {{ community.tutorialCount }} 个教程 · {{ community.followerCount }} 关注</p>
            <p>{{ community.description }}</p>
        </div>
        <v-chip :color="community.followed ? 'success' : 'primary'" variant="tonal">{{ community.followed ? '已关注' : '未关注' }}</v-chip>
        <v-btn class="result-action" variant="outlined" size="small" @click.stop="emit('navigate')">进入</v-btn>
    </v-card>
</template>
