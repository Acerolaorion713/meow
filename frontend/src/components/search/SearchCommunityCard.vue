<script setup lang="ts">
import type { CommunitySearchDTO } from '@/types/search'
import { PLACEHOLDER_COMMUNITY } from '@/config/assets'
import { resolveFileUrl } from '@/utils/fileUrl'

defineProps<{
    community: CommunitySearchDTO
    loading?: boolean
}>()

const emit = defineEmits<{
    open: []
    toggleFollow: [community: CommunitySearchDTO]
}>()

function handleKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Enter' && event.key !== ' ') {
        return
    }

    event.preventDefault()
    emit('open')
}
</script>

<template>
    <v-card class="result-card" variant="flat" tabindex="0" role="link" @click="emit('open')" @keydown="handleKeydown">
        <v-avatar size="56" rounded="lg"><v-img :src="community.avatarUrl ? resolveFileUrl(community.avatarUrl) : PLACEHOLDER_COMMUNITY" /></v-avatar>
        <div class="result-card__body">
            <h3>{{ community.name }}</h3>
            <p class="meow-muted">{{ community.slug }} · {{ community.stats.tutorialCount }} 个教程 · {{ community.stats.followerCount }} 关注</p>
            <p>{{ community.description }}</p>
        </div>
        <v-btn
            class="result-action result-action--follow"
            :class="{ 'result-action--active': community.followed }"
            variant="outlined"
            size="small"
            :loading="loading"
            :disabled="loading"
            @click.stop="emit('toggleFollow', community)"
        >
            <v-icon :icon="community.followed ? 'mdi-check' : 'mdi-plus'" size="18" />
            {{ community.followed ? '已关注' : '关注' }}
        </v-btn>
    </v-card>
</template>
