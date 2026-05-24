<script setup lang="ts">
import type { ProfileSubmissionDTO } from '@/types/profile'

defineProps<{
    submissions: ProfileSubmissionDTO[]
}>()

const emit = defineEmits<{
    openTutorial: [id: string | number]
}>()
</script>

<template>
    <v-card class="submission-card" variant="flat">
        <div class="submission-header">
            <h3>&#20320;&#30340;&#25945;&#31243;</h3>
            <v-btn color="primary" variant="text" prepend-icon="mdi-plus">&#26032;&#24314;&#25945;&#31243;</v-btn>
        </div>
        <v-list class="bg-transparent">
            <v-list-item
                v-for="submission in submissions"
                :key="submission.id"
                class="submission-row"
                @click="emit('openTutorial', submission.tutorialId)"
            >
                <template #title>
                    <div class="submission-title">
                        {{ submission.title }}
                        <v-chip
                            size="x-small"
                            :color="submission.status === 'PUBLISHED' ? 'success' : undefined"
                            variant="tonal"
                        >
                            <span v-if="submission.status === 'PUBLISHED'">&#24050;&#21457;&#24067;</span>
                            <span v-else>&#33609;&#31295;</span>
                        </v-chip>
                    </div>
                </template>
                <template #subtitle>
                    {{ submission.stepCount }} &#27493; &middot; &#26368;&#36817;&#32534;&#36753;&#65306;{{ submission.lastEdited }}
                </template>
                <template #append>
                    <div class="submission-actions">
                        <v-btn variant="outlined" size="small">&#39044;&#35272;</v-btn>
                        <v-btn color="on-surface" variant="flat" size="small">&#32534;&#36753;&#20869;&#23481;</v-btn>
                    </div>
                </template>
            </v-list-item>
        </v-list>
    </v-card>
</template>
