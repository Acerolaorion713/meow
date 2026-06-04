<script setup lang="ts">
defineProps<{
    tutorialId: string
    blocked: boolean
    submitted: boolean
}>()

defineEmits<{
    back: []
    submit: []
}>()
</script>

<template>
    <div class="creator-preview-actions">
        <v-btn class="creator-soft-btn" variant="outlined" prepend-icon="mdi-chevron-left" @click="$emit('back')">返回编辑</v-btn>
        <v-btn class="creator-next-btn" color="primary" append-icon="mdi-send-outline" :disabled="blocked || submitted" @click="$emit('submit')">提交审核</v-btn>
    </div>
</template>
