<script setup lang="ts">
import type { HomeViewMode } from '@/composables/useHomeFeed'

defineProps<{
    viewMode: HomeViewMode
}>()

const emit = defineEmits<{
    'update:viewMode': [value: HomeViewMode]
}>()
</script>

<template>
    <div class="community-feed-toolbar">
        <h1 class="text-h6 meow-heading">Posts</h1>
        <v-btn-toggle
            :model-value="viewMode"
            mandatory
            class="view-toggle"
            @update:model-value="emit('update:viewMode', $event as HomeViewMode)"
        >
            <v-btn value="card" size="small" prepend-icon="mdi-view-grid-outline">Card</v-btn>
            <v-btn value="compact" size="small" prepend-icon="mdi-format-list-bulleted">
                Compact
            </v-btn>
        </v-btn-toggle>
    </div>
</template>
