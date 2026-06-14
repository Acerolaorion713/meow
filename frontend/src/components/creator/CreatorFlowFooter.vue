<script setup lang="ts">
defineProps<{
    canGoNext: boolean
    saveDisabled?: boolean
    nextLoading?: boolean
}>()

defineEmits<{
    back: []
    save: []
    next: []
}>()
</script>

<template>
    <div class="creator-flow-footer">
        <v-btn class="creator-flow-back-btn" variant="outlined" prepend-icon="mdi-chevron-left" @click="$emit('back')">返回上一步</v-btn>
        <div class="creator-flow-footer-actions">
            <v-btn class="creator-flow-save-btn" variant="outlined" prepend-icon="mdi-content-save-outline" :disabled="saveDisabled" @click="$emit('save')">保存草稿</v-btn>
            <v-btn color="primary" class="creator-next-btn" append-icon="mdi-chevron-right" :disabled="!canGoNext" :loading="nextLoading" @click="$emit('next')">
                下一步，编辑教程
            </v-btn>
        </div>
    </div>
</template>
