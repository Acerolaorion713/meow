<script setup lang="ts">
import { computed, ref } from 'vue'
import { renderToHtml } from '@/utils/compiler'

const mode = ref<'edit' | 'preview'>('edit')
const content = ref(
    '# My Notes\n\nWrite your notes about this video here.\n\n## Key Takeaways\n- \n- \n- \n\n## Code Snippets\n```js\n// paste code here\n```\n',
)

const renderedHtml = computed(() => renderToHtml(content.value))
</script>

<template>
    <div class="canvas-notes">
        <div class="canvas-notes__toolbar">
            <v-btn-toggle v-model="mode" mandatory density="compact" class="canvas-notes__toggle">
                <v-btn value="edit" size="small">
                    <v-icon icon="mdi-pencil-outline" size="13" />
                    Edit
                </v-btn>
                <v-btn value="preview" size="small">
                    <v-icon icon="mdi-eye-outline" size="13" />
                    Preview
                </v-btn>
            </v-btn-toggle>
            <span>{{ content.length }} chars</span>
        </div>

        <textarea
            v-if="mode === 'edit'"
            v-model="content"
            class="canvas-notes__editor"
            placeholder="# Title&#10;&#10;Write your markdown notes here..."
        />

        <div v-else class="canvas-notes__preview markdown-body no-border">
            <!-- eslint-disable-next-line vue/no-v-html -->
            <div v-html="renderedHtml" />
        </div>
    </div>
</template>

<style scoped>
@import '@/styles/markdown-theme.scss';

.canvas-notes {
    display: flex;
    flex-direction: column;
    height: 100%;
    background: rgb(var(--v-theme-surface));
}

.canvas-notes__toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 8px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    background: rgba(var(--v-theme-on-surface), 0.025);
    flex-shrink: 0;
}

.canvas-notes__toggle {
    padding: 2px;
    border-radius: 10px;
    background: rgba(var(--v-theme-on-surface), 0.05);
}

.canvas-notes__toggle :deep(.v-btn) {
    height: 28px;
    border-radius: 8px !important;
    color: rgba(var(--v-theme-on-surface), 0.62);
    font-size: 12px;
    font-weight: 800;
}

.canvas-notes__toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-surface)) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
    box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
}

.canvas-notes__toggle :deep(.v-btn__content) {
    gap: 6px;
}

.canvas-notes__toolbar span {
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 10px;
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
}

.canvas-notes__editor {
    width: 100%;
    min-height: 0;
    flex: 1;
    resize: none;
    border: 0;
    outline: 0;
    padding: 16px;
    background: rgb(var(--v-theme-surface));
    color: rgba(var(--v-theme-on-surface), 0.78);
    font-family: 'Fira Code', 'Cascadia Code', Consolas, monospace;
    font-size: 13px;
    line-height: 1.65;
}

.canvas-notes__editor::placeholder {
    color: rgba(var(--v-theme-on-surface), 0.32);
}

.canvas-notes__preview {
    min-height: 0;
    flex: 1;
    overflow-y: auto;
    padding: 20px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 14px;
    line-height: 1.65;
    scrollbar-width: none;
}

.canvas-notes__preview::-webkit-scrollbar {
    display: none;
}
</style>
