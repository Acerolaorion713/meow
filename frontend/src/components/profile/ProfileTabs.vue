<script setup lang="ts">
import type { ProfileTab } from '@/composables/useProfileCenter'

defineProps<{
    activeTab: ProfileTab
}>()

const emit = defineEmits<{
    'update:activeTab': [value: ProfileTab]
}>()

const tabs: Array<{ value: ProfileTab; title: string; icon: string }> = [
    { value: 'learning', title: '\u6211\u7684\u5b66\u4e60', icon: 'mdi-book-open-page-variant-outline' },
    { value: 'notes', title: '\u6211\u7684\u7b14\u8bb0', icon: 'mdi-note-text-outline' },
    { value: 'favorites', title: '\u6211\u7684\u6536\u85cf', icon: 'mdi-heart-outline' },
    { value: 'submissions', title: '\u6211\u7684\u6295\u7a3f', icon: 'mdi-cloud-upload-outline' },
    { value: 'settings', title: '\u8d26\u53f7\u8bbe\u7f6e', icon: 'mdi-cog-outline' },
]
</script>

<template>
    <v-tabs
        :model-value="activeTab"
        class="profile-tabs"
        color="primary"
        show-arrows
        @update:model-value="emit('update:activeTab', $event as ProfileTab)"
    >
        <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="profile-tab">
            <v-icon start :icon="tab.icon" />
            {{ tab.title }}
        </v-tab>
    </v-tabs>
</template>
