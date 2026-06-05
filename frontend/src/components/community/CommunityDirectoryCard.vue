<script setup lang="ts">
import type { CommunityCardViewModel } from '@/types/community'

defineProps<{
    community: CommunityCardViewModel
}>()
</script>

<template>
    <router-link :to="community.href" class="community-directory-card">
        <div class="community-avatar community-directory-avatar" :class="`is-${community.tone}`">
            <v-img
                v-if="community.iconUrl"
                :src="community.iconUrl"
                :alt="community.name"
                cover
                eager
                width="40"
                height="40"
            />
            <span v-else>{{ community.iconText }}</span>
        </div>

        <div class="community-directory-copy">
            <h3>{{ community.name }}</h3>
            <p>{{ community.description }}</p>
            <div class="community-directory-meta">
                <span>{{ community.followerLabel }}</span>
                <span>{{ community.tutorialLabel }}</span>
            </div>
        </div>
    </router-link>
</template>

<style scoped>
.community-directory-avatar {
    background: rgb(var(--v-theme-surface-container-high));
}
</style>
