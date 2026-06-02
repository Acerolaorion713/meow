<script setup lang="ts">
defineProps<{
    canGoNext: boolean
}>()

defineEmits<{
    back: []
    next: []
}>()
</script>

<template>
    <div class="creator-flow-footer">
        <v-btn variant="text" prepend-icon="mdi-chevron-left" @click="$emit('back')">返回上一步</v-btn>
        <v-btn color="primary" class="creator-next-btn" append-icon="mdi-chevron-right" :disabled="!canGoNext" @click="$emit('next')">
            下一步，编辑教程
        </v-btn>
    </div>
</template>
