<template>
    <v-container fluid class="pa-0 home-fullscreen">
        <v-row class="ma-0 align-start">
            <v-col cols="12" md="6" class="pa-4 editor-column">
                <v-textarea
                    v-model="markdownSource"
                    label="Markdown 编辑器"
                    variant="outlined"
                    hide-details
                    no-resize
                    rows="1"
                    class="editor-pane"
                />
            </v-col>
            <v-col cols="12" md="6" class="pa-4">
                <MarkdownViewer :source="markdownSource" />
            </v-col>
        </v-row>
    </v-container>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import initialMarkdown from '@/assets/testMd.md?raw'

const markdownSource = ref(initialMarkdown)
</script>

<style scoped>
.home-fullscreen {
    min-height: 100vh;
}

.editor-column {
    position: sticky;
    top: 0;
    align-self: flex-start;
    height: 100vh;
}

.editor-pane {
    height: calc(100vh - 32px);
}

.editor-pane :deep(.v-input__control),
.editor-pane :deep(.v-field),
.editor-pane :deep(.v-field__field),
.editor-pane :deep(textarea) {
    height: 100%;
}

.editor-pane :deep(textarea) {
    font-family:
        ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, 'Liberation Mono', 'Courier New',
        monospace;
    overflow-y: auto;
    resize: none;
}
</style>
