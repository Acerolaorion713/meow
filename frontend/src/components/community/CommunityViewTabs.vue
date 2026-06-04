<script setup lang="ts">
import type { CommunityListView } from '@/types/community'
import SearchHistoryCombobox from '@/components/common/SearchHistoryCombobox.vue'
import { useSearchHistory } from '@/composables/useSearchHistory'

const props = defineProps<{
    modelValue: CommunityListView
    search: string
    tabs: { id: CommunityListView; title: string }[]
}>()

const emit = defineEmits<{
    'update:modelValue': [value: CommunityListView]
    'update:search': [value: string]
}>()

function updateView(value: CommunityListView): void {
    emit('update:modelValue', value)
}

const {
    history: communitySearchHistory,
    addHistory: addCommunitySearchHistory,
    removeHistory: removeCommunitySearchHistory,
    clearHistory: clearCommunitySearchHistory,
} = useSearchHistory('meow-search-history:community-directory')

function saveSearchHistory(): void {
    addCommunitySearchHistory(props.search)
}
</script>

<template>
    <div class="community-directory-toolbar">
        <div class="community-view-tabs">
            <v-btn
                v-for="tab in tabs"
                :key="tab.id"
                class="community-tab-chip"
                :class="{ 'is-active': modelValue === tab.id }"
                :variant="modelValue === tab.id ? 'flat' : 'text'"
                @click="updateView(tab.id)"
            >
                {{ tab.title }}
            </v-btn>
        </div>

        <SearchHistoryCombobox
            :model-value="search"
            :items="communitySearchHistory"
            name="community-directory"
            class="community-directory-search"
            prepend-inner-icon="mdi-magnify"
            placeholder="搜索社区"
            hide-details
            density="compact"
            variant="solo"
            rounded
            clearable
            @update:model-value="emit('update:search', String($event))"
            @submit="saveSearchHistory"
            @blur="saveSearchHistory"
            @clear-history="clearCommunitySearchHistory"
            @remove-history="removeCommunitySearchHistory"
        />
    </div>
</template>
