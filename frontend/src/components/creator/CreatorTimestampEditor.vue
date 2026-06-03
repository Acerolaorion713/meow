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
            <span>当前时间</span>
            <strong>{{ formatMs(currentTime) }}</strong>
        </div>
        <div class="creator-step-time">
            <small>当前步骤 {{ activePage }}：{{ currentStep?.title ?? '未解析' }}</small>
            <div><span>开始</span><code>{{ currentStep?.start }}</code></div>
            <div><span>结束</span><code>{{ currentStep?.end }}</code></div>
        </div>
        <div class="creator-time-actions">
            <v-btn size="small" variant="outlined" prepend-icon="mdi-play-box-outline" @click="emit('setStart')">设为开始</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-stop-circle-outline" @click="emit('setEnd')">设为结束</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-play" :disabled="!currentStep" @click="emit('playStart')">播放开始</v-btn>
            <v-btn size="small" variant="outlined" prepend-icon="mdi-skip-next" :disabled="!currentStep" @click="emit('playEnd')">播放结束</v-btn>
        </div>
    </v-card>
</template>
