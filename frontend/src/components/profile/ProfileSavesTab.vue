<script setup lang="ts">
import ProfileListState from '@/components/profile/ProfileListState.vue'
import { PLACEHOLDER_COVER } from '@/config/assets'
import type { ProfileSaveItemViewModel } from '@/types/profile'

defineProps<{
    saves: ProfileSaveItemViewModel[]
    loading: boolean
    error: string | null
    page: number
    total: number
    size: number
    hasNext: boolean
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
        <ProfileListState
            :loading="loading"
            :error="error"
            :empty="!saves.length"
            empty-icon="mdi-heart-outline"
            empty-title="暂无收藏教程"
            :page="page"
            :total="total"
            :size="size"
            :has-next="hasNext"
            skeleton-type="card@3"
            span
            @retry="emit('reload')"
            @update-page="emit('updatePage', $event)"
        >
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
                <v-img :src="save.coverUrl || PLACEHOLDER_COVER" cover aspect-ratio="16/9">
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
        </ProfileListState>
    </div>
</template>
