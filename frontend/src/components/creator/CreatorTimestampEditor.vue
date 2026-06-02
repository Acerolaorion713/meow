<script setup lang="ts">
import type { CreatorEditorStep } from '@/composables/creator/useCreatorTimestamp'
import { formatMs } from '@/utils/time'

defineProps<{
    activePage: number
    currentTime: number
    currentStep: CreatorEditorStep | null
}>()

const emit = defineEmits<{
    setStart: []
    setEnd: []
    playStart: []
    playEnd: []
}>()
</script>

<template>
    <v-card class="creator-timestamp-card" variant="flat">
        <div class="creator-time-readout">
            <span>Current time</span>
            <strong>{{ formatMs(currentTime) }}</strong>
        </div>
        <div class="creator-step-time">
            <small>Current Step {{ activePage }}: {{ currentStep?.title ?? 'Unparsed' }}</small>
            <div><span>Start</span><code>{{ currentStep?.start }}</code></div>
            <div><span>End</span><code>{{ currentStep?.end }}</code></div>
        </div>
        <div class="creator-time-actions">
            <v-btn size="small" variant="outlined" prepend-icon="mdi-play-box-outline" @click="emit('setStart')">Set start</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-stop-circle-outline" @click="emit('setEnd')">Set end</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-play" :disabled="!currentStep" @click="emit('playStart')">Play start</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-skip-next" :disabled="!currentStep" @click="emit('playEnd')">Play end</v-btn>
        </div>
    </v-card>
</template>
