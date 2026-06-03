<script setup lang="ts">
import type { CommunityListView } from '@/types/community'

defineProps<{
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

        <v-text-field
            :model-value="search"
            class="community-directory-search"
            prepend-inner-icon="mdi-magnify"
            placeholder="搜索社区"
            hide-details
            density="compact"
            variant="solo"
            rounded
            @update:model-value="emit('update:search', String($event))"
        />
    </div>
</template>
