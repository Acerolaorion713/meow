<script setup lang="ts">
import type { ProfileSaveItemViewModel } from '@/types/profile'

defineProps<{
    saves: ProfileSaveItemViewModel[]
    loading: boolean
    error: string | null
    page: number
    pageCount: number
}>()

const emit = defineEmits<{
    openTutorial: [id: number]
    reload: []
    unsave: [id: number]
    updatePage: [page: number]
}>()

function handleKeydown(event: KeyboardEvent, id: number): void {
    if (event.key !== 'Enter' && event.key !== ' ') return
    event.preventDefault()
    emit('openTutorial', id)
}
</script>

<template>
    <div class="favorites-grid">
        <v-alert v-if="error" type="error" variant="tonal" class="profile-grid-span">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ error }}</span>
                <v-btn variant="text" color="error" @click="emit('reload')">重试</v-btn>
            </div>
        </v-alert>

        <v-skeleton-loader v-if="loading" class="profile-grid-span" type="card@3" />

        <v-card v-else-if="!saves.length" class="profile-empty-state profile-grid-span pa-10" variant="flat">
            <v-icon icon="mdi-heart-outline" size="42" />
            <p>暂无收藏教程</p>
        </v-card>

        <template v-else>
            <v-card
                v-for="save in saves"
                :key="save.tutorialId"
                class="favorite-card"
                variant="flat"
                role="link"
                tabindex="0"
                @click="emit('openTutorial', save.tutorialId)"
                @keydown="handleKeydown($event, save.tutorialId)"
            >
                <v-img :src="save.coverUrl || undefined" cover aspect-ratio="16/9">
                    <div class="favorite-media-actions">
                        <v-btn
                            icon="mdi-heart"
                            color="error"
                            variant="tonal"
                            size="small"
                            class="favorite-unsave-icon"
                            title="取消收藏"
                            @click.stop="emit('unsave', save.tutorialId)"
                        />
                    </div>
                    <v-chip class="ma-3" size="small" color="black">{{ save.communityName }}</v-chip>
                </v-img>
                <div class="pa-4">
                    <h3>{{ save.title }}</h3>
                    <div class="profile-meta mt-2">
                        <span>{{ save.authorName }}</span>
                        <span>{{ save.communityName }}</span>
                    </div>
                    <div class="favorite-progress">
                        <span>收藏于 {{ save.savedAtText }}</span>
                    </div>
                    <div class="favorite-actions">
                        <v-btn
                            color="primary"
                            variant="tonal"
                            append-icon="mdi-chevron-right"
                            class="favorite-learn-button"
                            @click.stop="emit('openTutorial', save.tutorialId)"
                        >
                            继续学习
                        </v-btn>
                        <v-btn
                            color="error"
                            variant="outlined"
                            prepend-icon="mdi-heart-broken-outline"
                            class="favorite-unsave-button"
                            @click.stop="emit('unsave', save.tutorialId)"
                        >
                            取消收藏
                        </v-btn>
                    </div>
                </div>
            </v-card>
        </template>

        <div v-if="pageCount > 1" class="profile-grid-pagination profile-grid-span">
            <v-pagination
                :model-value="page"
                :length="pageCount"
                rounded="circle"
                @update:model-value="emit('updatePage', $event)"
            />
        </div>
    </div>
</template>
