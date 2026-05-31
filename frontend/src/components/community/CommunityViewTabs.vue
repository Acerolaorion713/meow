<script setup lang="ts">
import type { CommunityListView } from '@/types/community'

defineProps<{
    modelValue: CommunityListView
    tabs: { id: CommunityListView; title: string }[]
}>()

const emit = defineEmits<{
    'update:modelValue': [value: CommunityListView]
    create: []
}>()

function updateView(value: unknown): void {
    emit('update:modelValue', value as CommunityListView)
}
</script>

<template>
    <div class="community-directory-toolbar">
        <v-chip-group
            :model-value="modelValue"
            class="community-view-tabs"
            mandatory
            @update:model-value="updateView"
        >
            <v-chip
                v-for="tab in tabs"
                :key="tab.id"
                :value="tab.id"
                :variant="modelValue === tab.id ? 'flat' : 'outlined'"
                :color="modelValue === tab.id ? 'on-surface' : 'primary'"
                class="community-tab-chip"
                :class="{ 'is-active': modelValue === tab.id }"
            >
                {{ tab.title }}
            </v-chip>
        </v-chip-group>

        <v-btn
            class="community-create-btn"
            prepend-icon="mdi-folder-plus-outline"
            variant="outlined"
            rounded="pill"
            @click="emit('create')"
        >
            创建社区
        </v-btn>
    </div>
</template>
