<script setup lang="ts">
import type { AuthoringListStatusFilter } from '@/types/creator'
import SearchHistoryCombobox from '@/components/common/SearchHistoryCombobox.vue'
import { useSearchHistory } from '@/composables/useSearchHistory'

const props = defineProps<{
    status: AuthoringListStatusFilter
    keywordDraft: string
    statuses: { value: AuthoringListStatusFilter; label: string }[]
}>()

const emit = defineEmits<{
    'update:keywordDraft': [value: string]
    filter: [patch: { status?: AuthoringListStatusFilter; keyword?: string; page?: number }]
}>()

const {
    history: creatorSearchHistory,
    addHistory: addCreatorSearchHistory,
    removeHistory: removeCreatorSearchHistory,
    clearHistory: clearCreatorSearchHistory,
} = useSearchHistory('meow-search-history:creator-list')

function submitKeyword(): void {
    addCreatorSearchHistory(props.keywordDraft)
    emit('filter', { keyword: props.keywordDraft, page: 1 })
}

function saveSearchHistory(): void {
    addCreatorSearchHistory(props.keywordDraft)
}
</script>

<template>
    <section class="creator-floating-toolbar">
        <div class="creator-floating-pills">
            <v-btn
                v-for="item in statuses"
                :key="item.value"
                class="creator-filter-pill"
                :class="{ 'creator-filter-pill--active': status === item.value }"
                :variant="status === item.value ? 'flat' : 'text'"
                @click="emit('filter', { status: item.value, page: 1 })"
            >
                {{ item.label }}
            </v-btn>
        </div>
        <SearchHistoryCombobox
            :model-value="keywordDraft"
            :items="creatorSearchHistory"
            name="creator-list"
            class="creator-floating-search"
            prepend-inner-icon="mdi-magnify"
            placeholder="搜索投稿"
            hide-details
            density="compact"
            variant="solo"
            rounded
            clearable
            @update:model-value="emit('update:keywordDraft', String($event))"
            @submit="submitKeyword"
            @blur="saveSearchHistory"
            @clear-history="clearCreatorSearchHistory"
            @remove-history="removeCreatorSearchHistory"
        />
    </section>
</template>
