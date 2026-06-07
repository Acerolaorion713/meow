<script setup lang="ts">
import type { UserSearchDTO } from '@/types/search'
import { PLACEHOLDER_AVATAR } from '@/config/assets'
import { resolveFileUrl } from '@/utils/fileUrl'

defineProps<{
    user: UserSearchDTO
    loading?: boolean
}>()

const emit = defineEmits<{
    open: []
    toggleSubscribe: [user: UserSearchDTO]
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
        <v-avatar size="58"><v-img :src="user.avatarUrl ? resolveFileUrl(user.avatarUrl) : PLACEHOLDER_AVATAR" /></v-avatar>
        <div class="result-card__body">
            <h3>{{ user.nickname }}</h3>
            <p class="meow-muted">@{{ user.username }} · {{ user.level }} · {{ user.stats.publishedTutorialCount }} 个教程 · {{ user.stats.followerCount }} 粉丝</p>
        </div>
        <v-btn
            class="result-action result-action--subscribe"
            :class="{ 'result-action--active': user.viewerState?.followed }"
            variant="outlined"
            size="small"
            :loading="loading"
            :disabled="loading"
            @click.stop="emit('toggleSubscribe', user)"
        >
            <v-icon :icon="user.viewerState?.followed ? 'mdi-check' : 'mdi-plus'" size="18" />
            {{ user.viewerState?.followed ? '已订阅' : '订阅' }}
        </v-btn>
    </v-card>
</template>
