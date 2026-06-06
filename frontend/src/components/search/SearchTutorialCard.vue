<script setup lang="ts">
import type { HomeTutorialViewModel } from '@/types/home'

defineProps<{
    tutorial: HomeTutorialViewModel
}>()

const emit = defineEmits<{
    open: []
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
    <v-card class="search-tutorial-card" variant="flat" tabindex="0" role="link" @click="emit('open')" @keydown="handleKeydown">
        <v-img :src="tutorial.thumbnail" width="250" height="130" cover class="search-tutorial-card__cover">
            <div class="search-duration">{{ tutorial.duration }}</div>
        </v-img>
        <div class="search-tutorial-card__body">
            <div class="search-card-head">
                <h2>{{ tutorial.title }}</h2>
            </div>
            <p>{{ tutorial.summary }}</p>
            <div class="search-card-meta">
                <v-avatar size="24"><v-img :src="tutorial.channelAvatar" /></v-avatar>
                <strong>{{ tutorial.channel }}</strong>
                <span>·</span>
                <span>{{ tutorial.publishedLabel }}</span>
                <span class="search-card-stat"><v-icon icon="mdi-thumb-up-outline" size="15" />{{ tutorial.likes }}</span>
                <span class="search-card-stat"><v-icon icon="mdi-comment-outline" size="15" />{{ tutorial.comments }}</span>
            </div>
        </div>
    </v-card>
</template>
