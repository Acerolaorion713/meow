<script setup lang="ts">
import type { PublicTutorialItemViewModel } from '@/types/profile'
import { PLACEHOLDER_COVER } from '@/config/assets'

defineProps<{
    tutorials: PublicTutorialItemViewModel[]
    total: number
    loading: boolean
    page: number
    pageCount: number
}>()

const emit = defineEmits<{
    openTutorial: [id: number]
    updatePage: [page: number]
}>()

function handleKeydown(event: KeyboardEvent, id: number): void {
    if (event.key !== 'Enter' && event.key !== ' ') return
    event.preventDefault()
    emit('openTutorial', id)
}
</script>

<template>
    <section class="public-tutorial-section">
        <div class="public-section-heading">
            <h2>已发布教程</h2>
            <v-chip size="small" variant="tonal">{{ total }}</v-chip>
        </div>

        <div v-if="loading" class="public-tutorial-loading">
            <v-progress-linear
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="public-tutorial-loading__bar"
            />
        </div>

        <div v-else-if="tutorials.length" class="public-tutorial-grid">
            <v-card
                v-for="tutorial in tutorials"
                :key="tutorial.id"
                class="public-tutorial-card"
                variant="flat"
                role="link"
                tabindex="0"
                @click="emit('openTutorial', tutorial.id)"
                @keydown="handleKeydown($event, tutorial.id)"
            >
                <v-img :src="tutorial.coverUrl || PLACEHOLDER_COVER" cover aspect-ratio="16/9">
                    <v-chip class="ma-3" size="small" color="black">{{ tutorial.communityName }}</v-chip>
                </v-img>
                <div class="pa-4">
                    <h3>{{ tutorial.title }}</h3>
                    <p>{{ tutorial.summary }}</p>
                    <div class="public-card-meta">
                        <span>发布于 {{ tutorial.publishedAtText }}</span>
                    </div>
                </div>
            </v-card>
        </div>

        <v-card v-else class="profile-empty-state pa-10" variant="flat">
            <v-icon icon="mdi-video-outline" size="42" />
            <p>该用户尚未发布任何教程</p>
        </v-card>

        <div v-if="tutorials.length && pageCount > 1" class="public-pagination">
            <v-pagination
                :model-value="page"
                :length="pageCount"
                rounded="circle"
                @update:model-value="emit('updatePage', $event)"
            />
        </div>
    </section>
</template>
