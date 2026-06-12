<script setup lang="ts">
import type { ProfileNoteItemViewModel } from '@/types/profile'

defineProps<{
    notes: ProfileNoteItemViewModel[]
    loading?: boolean
    error?: string | null
    page?: number
    pageCount?: number
}>()

const emit = defineEmits<{
    reload: []
    openTutorial: [tutorialId: number]
    updatePage: [page: number]
}>()
</script>

<template>
    <div class="notes-grid">
        <v-alert v-if="error" type="warning" variant="tonal" class="profile-grid-span">
            {{ error }}
        </v-alert>

        <v-card v-else-if="loading" class="profile-empty-state profile-grid-span pa-10" variant="flat">
            <v-progress-circular indeterminate color="primary" />
            <p class="mt-4">正在加载学习笔记…</p>
        </v-card>

        <v-card v-else-if="notes.length === 0" class="profile-empty-state profile-notes-placeholder profile-grid-span pa-10" variant="flat">
            <div class="profile-empty-icon">
                <v-icon icon="mdi-note-text-outline" size="42" />
            </div>
            <h3>还没有学习笔记</h3>
            <p>在教程工作台记录过的笔记会汇总到这里，方便你回看自己的重点和操作记录。</p>
        </v-card>

        <template v-else>
            <v-card
                v-for="note in notes"
                :key="note.tutorialId"
                class="note-card pa-5"
                variant="flat"
            >
                <div class="note-time">
                    <v-icon icon="mdi-clock-time-four-outline" size="14" />
                    <span>{{ note.updatedAtText }}</span>
                </div>
                <h3 class="mt-3">{{ note.title }}</h3>
                <div class="note-quote">{{ note.previewText }}</div>
                <div class="note-footer">
                    <div>
                        <div>{{ note.authorName }}</div>
                        <div class="text-medium-emphasis">{{ note.communityName }}</div>
                    </div>
                    <v-btn variant="tonal" color="primary" @click="emit('openTutorial', note.tutorialId)">继续查看</v-btn>
                </div>
            </v-card>
        </template>
    </div>

    <div v-if="(pageCount ?? 1) > 1" class="profile-grid-pagination">
        <v-pagination
            :model-value="page ?? 1"
            :length="pageCount"
            density="comfortable"
            @update:model-value="emit('updatePage', $event)"
        />
    </div>
</template>
