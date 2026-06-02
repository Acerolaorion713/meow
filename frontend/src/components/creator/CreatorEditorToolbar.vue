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
            <v-btn value="source" prepend-icon="mdi-file-document-outline">Markdown Source</v-btn>
            <v-btn value="split" prepend-icon="mdi-view-split-vertical">Split Mode</v-btn>
            <v-btn value="preview" prepend-icon="mdi-format-list-bulleted">Preview</v-btn>
        </v-btn-toggle>
        <div class="creator-editor-actions">
            <span class="creator-save-state" :class="{ 'creator-save-state--clean': !dirty }">
                {{ dirty ? 'Unsaved changes' : 'Saved' }}
            </span>
            <v-btn class="creator-soft-btn" prepend-icon="mdi-content-save-outline" variant="outlined" size="small" :loading="saving" @click="emit('save')">Save draft</v-btn>
        </div>
    </div>
</template>
