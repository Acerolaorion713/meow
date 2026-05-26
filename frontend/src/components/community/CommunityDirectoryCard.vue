<script setup lang="ts">
import type { CommunitySummary } from '@/types/community'

defineProps<{
    community: CommunitySummary
}>()
</script>

<template>
    <router-link :to="`/community/${community.id}`" class="community-directory-card">
        <div class="community-avatar" :class="`is-${community.tone}`">
            {{ community.icon }}
        </div>

        <div class="community-directory-copy">
            <div class="community-directory-title-row">
                <h3>{{ community.name }}</h3>
                <span>{{ community.members }} 成员</span>
            </div>
            <p>{{ community.description }}</p>
        </div>

        <v-btn class="community-enter-btn" size="small" color="primary" variant="tonal">进入</v-btn>
    </router-link>
</template>
