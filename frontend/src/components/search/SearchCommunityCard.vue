<script setup lang="ts">
import type { CommunitySearchDTO } from '@/types/search'
import { MOCK_MEDIA } from '@/api/mock/mockPaths'

defineProps<{
    community: CommunitySearchDTO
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
        <v-btn
            class="result-action result-action--follow"
            :class="{ 'result-action--active': community.followed }"
            variant="outlined"
            size="small"
            @click.stop
        >
            <v-icon :icon="community.followed ? 'mdi-check' : 'mdi-plus'" size="18" />
            {{ community.followed ? '已关注' : '关注' }}
        </v-btn>
    </v-card>
</template>
