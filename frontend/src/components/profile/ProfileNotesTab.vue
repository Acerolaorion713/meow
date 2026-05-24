<script setup lang="ts">
import type { ProfileNoteDTO } from '@/types/profile'

defineProps<{
    notes: ProfileNoteDTO[]
}>()

const emit = defineEmits<{
    openTutorial: [id: string | number]
}>()
</script>

<template>
    <div class="notes-grid">
        <v-card
            v-for="note in notes"
            :key="note.id"
            class="note-card pa-5"
            variant="flat"
            link
            @click="emit('openTutorial', note.tutorial.id)"
        >
            <div class="note-time"><v-icon icon="mdi-clock-outline" />{{ note.updatedTime }}</div>
            <h3><v-icon icon="mdi-book-open-outline" color="primary" />{{ note.tutorial.title }}</h3>
            <div class="note-quote">{{ note.contentSnippet }}</div>
            <div class="note-footer">
                <div class="tag-row">
                    <v-chip v-for="tag in note.tags" :key="tag" size="x-small" prepend-icon="mdi-tag-outline">
                        {{ tag }}
                    </v-chip>
                </div>
                <v-btn variant="text" color="primary" size="small" append-icon="mdi-open-in-new">
                    &#26597;&#30475;&#25945;&#31243;
                </v-btn>
            </div>
        </v-card>
    </div>
</template>
