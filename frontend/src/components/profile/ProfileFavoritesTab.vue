<script setup lang="ts">
import type { ProfileFavoriteDTO } from '@/types/profile'

defineProps<{
    favorites: ProfileFavoriteDTO[]
}>()

const emit = defineEmits<{
    openTutorial: [id: string | number]
}>()
</script>

<template>
    <div class="favorites-grid">
        <v-card
            v-for="favorite in favorites"
            :key="favorite.id"
            class="favorite-card"
            variant="flat"
            link
            @click="emit('openTutorial', favorite.tutorial.id)"
        >
            <v-img :src="favorite.tutorial.cover?.url" cover aspect-ratio="16/9">
                <div class="favorite-media-actions">
                    <v-btn icon="mdi-heart" color="error" variant="tonal" size="small" />
                </div>
                <v-chip class="ma-3" size="small" color="black" prepend-icon="mdi-medal-outline">
                    {{ favorite.difficulty }}
                </v-chip>
            </v-img>
            <div class="pa-4">
                <h3>{{ favorite.tutorial.title }}</h3>
                <div class="profile-meta mt-2">
                    <span>{{ favorite.tutorial.author.nickname }}</span>
                </div>
                <div class="favorite-progress">
                    <span>&#25910;&#34255;&#20110; {{ favorite.favoriteTime }}</span>
                    <strong>&#24050;&#23436;&#25104; {{ favorite.progress }}%</strong>
                </div>
                <v-btn color="on-surface" variant="flat" block>
                    <span v-if="favorite.progress > 0">&#32487;&#32493;&#23398;&#20064;</span>
                    <span v-else>&#24320;&#22987;&#23398;&#20064;</span>
                </v-btn>
            </div>
        </v-card>
    </div>
</template>
