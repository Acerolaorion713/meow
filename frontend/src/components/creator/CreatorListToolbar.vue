<script setup lang="ts">
import type { AuthoringListStatusFilter } from '@/types/creator'

defineProps<{
    status: AuthoringListStatusFilter
    keywordDraft: string
    statuses: { value: AuthoringListStatusFilter; label: string }[]
}>()

const emit = defineEmits<{
    'update:keywordDraft': [value: string]
    filter: [patch: { status?: AuthoringListStatusFilter; keyword?: string; page?: number }]
}>()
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
        <v-text-field
            :model-value="keywordDraft"
            class="creator-floating-search"
            prepend-inner-icon="mdi-magnify"
            placeholder="搜索投稿"
            hide-details
            density="compact"
            variant="solo"
            rounded
            @update:model-value="emit('update:keywordDraft', String($event))"
            @keyup.enter="emit('filter', { keyword: keywordDraft, page: 1 })"
        />
    </section>
</template>
