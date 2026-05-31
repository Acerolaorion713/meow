<script setup lang="ts">
import CommunityDirectoryCard from '@/components/community/CommunityDirectoryCard.vue'
import type { CommunityCardViewModel } from '@/types/community'

defineProps<{
    communities: CommunityCardViewModel[]
}>()
</script>

<template>
    <div class="community-directory-grid">
        <CommunityDirectoryCard
            v-for="community in communities"
            :key="community.id"
            :community="community"
        />
    </div>
</template>
