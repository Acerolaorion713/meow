<script setup lang="ts">
type EditorMode = 'source' | 'preview' | 'split'

defineProps<{
    editorMode: EditorMode
    dirty: boolean
    saving: boolean
}>()

const emit = defineEmits<{
    'update:editorMode': [value: EditorMode]
    save: []
}>()
</script>

<template>
    <div class="creator-editor-tools">
        <v-btn-toggle :model-value="editorMode" class="creator-mode-toggle" mandatory density="comfortable" @update:model-value="emit('update:editorMode', $event as EditorMode)">
            <v-btn value="source" prepend-icon="mdi-file-document-outline">Markdown 源码</v-btn>
            <v-btn value="split" prepend-icon="mdi-view-split-vertical">分屏模式</v-btn>
            <v-btn value="preview" prepend-icon="mdi-format-list-bulleted">预览</v-btn>
        </v-btn-toggle>
        <div class="creator-editor-actions">
            <span class="creator-save-state" :class="{ 'creator-save-state--clean': !dirty }">
                {{ dirty ? '未保存更改' : '已保存' }}
            </span>
            <v-btn class="creator-soft-btn" prepend-icon="mdi-content-save-outline" variant="outlined" size="small" :loading="saving" @click="emit('save')">保存草稿</v-btn>
        </div>
    </div>
</template>
