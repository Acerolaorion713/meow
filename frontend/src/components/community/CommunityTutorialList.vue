<script setup lang="ts">
import HomeCompactVideoItem from '@/components/home/HomeCompactVideoItem.vue'
import HomeVideoCard from '@/components/home/HomeVideoCard.vue'
import type { HomeViewMode } from '@/composables/home'
import type { HomeTutorialViewModel } from '@/types/home'

defineProps<{
    tutorials: HomeTutorialViewModel[]
    viewMode: HomeViewMode
    isSummaryOpen: (id: string | number) => boolean
}>()

const emit = defineEmits<{
    openVideo: [id: string | number]
    toggleSummary: [id: string | number]
}>()
</script>

<template>
    <div v-if="viewMode === 'card'" :key="'card'" class="card-list">
        <HomeVideoCard
            v-for="video in tutorials"
            :key="video.id"
            :video="video"
            @open-video="emit('openVideo', $event)"
        />
    </div>

    <div v-else :key="'compact'" class="compact-list">
        <HomeCompactVideoItem
            v-for="video in tutorials"
            :key="video.id"
            :video="video"
            :expanded="isSummaryOpen(video.id)"
            @open-video="emit('openVideo', $event)"
            @toggle-summary="emit('toggleSummary', $event)"
        />
    </div>
</template>
