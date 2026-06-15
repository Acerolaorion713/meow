<script setup lang="ts">
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'

defineProps<{
    source: string
    currentTime: number
    activePage: number
    tldrMode: boolean
}>()

const emit = defineEmits<{
    'update:activePage': [value: number]
    'update:tldrMode': [value: boolean]
    seekStep: [step: { timeStartMs: number | null }]
    backToCurrentStep: []
}>()
</script>

<template>
    <div class="creator-step-preview">
        <CanvasTutorialPane
            :source="source"
            :current-time="currentTime"
            :active-page="activePage"
            :tldr-mode="tldrMode"
            pagination-mode="pages"
            @update:active-page="emit('update:activePage', $event)"
            @update:tldr-mode="emit('update:tldrMode', $event)"
            @seek-step="emit('seekStep', $event)"
            @back-to-current-step="emit('backToCurrentStep')"
        />
    </div>
</template>
