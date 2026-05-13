<script setup lang="ts">
import { ref, computed } from 'vue'
import { renderToHtml } from '@/utils/compiler'

const mode = ref<'edit' | 'preview'>('edit')

const content = ref(
    '# My Notes\n\nWrite your notes about this video here.\n\n## Key Takeaways\n- \n- \n- \n\n## Code Snippets\n```js\n// paste code here\n```\n',
)

const charCount = computed(() => content.value.length)

const renderedHtml = computed(() => renderToHtml(content.value))
</script>

<template>
    <div class="notes-panel">
        <!-- Mode tabs -->
        <div class="notes-tabs">
            <div class="notes-tab-group">
                <button
                    class="notes-tab"
                    :class="{ 'notes-tab--active': mode === 'edit' }"
                    @click="mode = 'edit'"
                >
                    <v-icon icon="mdi-pencil" size="12" />
                    Edit
                </button>
                <button
                    class="notes-tab"
                    :class="{ 'notes-tab--active': mode === 'preview' }"
                    @click="mode = 'preview'"
                >
                    <v-icon icon="mdi-eye" size="12" />
                    Preview
                </button>
            </div>
            <span class="notes-char-count">{{ charCount }} chars</span>
        </div>

        <!-- Editor / Preview -->
        <div class="notes-body">
            <textarea
                v-if="mode === 'edit'"
                v-model="content"
                class="notes-textarea"
                placeholder="# Title&#10;&#10;Write your markdown notes here..."
            />

            <div v-else class="notes-preview markdown-body no-border">
                <!-- eslint-disable vue/no-v-html -->
                <div class="notes-rendered" v-html="renderedHtml" />
                <!-- eslint-enable vue/no-v-html -->
            </div>
        </div>
    </div>
</template>

<style scoped>
@import '@/styles/markdown-theme.scss';

.notes-panel {
    display: flex;
    flex-direction: column;
    height: 100%;
    background: rgb(var(--v-theme-surface));
}

.notes-tabs {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 12px 12px 8px;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    flex-shrink: 0;
}

.notes-tab-group {
    display: flex;
    gap: 2px;
    background: rgba(var(--v-theme-on-surface), 0.05);
    border-radius: 12px;
    padding: 2px;
}

.notes-tab {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 6px 12px;
    border-radius: 10px;
    border: none;
    font-size: 12px;
    font-weight: 700;
    background: transparent;
    color: rgba(var(--v-theme-on-surface), 0.5);
    cursor: pointer;
    transition: all 0.15s;
}

.notes-tab:hover {
    color: rgba(var(--v-theme-on-surface), 0.7);
}

.notes-tab--active {
    background: rgb(var(--v-theme-surface));
    box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
    color: rgb(var(--v-theme-on-surface));
}

.notes-char-count {
    margin-left: auto;
    font-size: 12px;
    color: rgba(var(--v-theme-on-surface), 0.4);
}

.notes-body {
    flex: 1;
    overflow: hidden;
}

.notes-textarea {
    width: 100%;
    height: 100%;
    padding: 16px;
    border: none;
    outline: none;
    resize: none;
    font-family: 'Fira Code', 'Cascadia Code', 'Consolas', monospace;
    font-size: 13px;
    line-height: 1.6;
    background: rgb(var(--v-theme-surface));
    color: rgb(var(--v-theme-on-surface));
}

.notes-textarea::placeholder {
    color: rgba(var(--v-theme-on-surface), 0.3);
}

.notes-preview {
    height: 100%;
    overflow-y: auto;
    padding: 16px;
    font-size: 14px;
    line-height: 1.6;
    scrollbar-width: none;
    -ms-overflow-style: none;
}

.notes-preview::-webkit-scrollbar {
    display: none;
}

.notes-rendered {
    color: rgb(var(--v-theme-on-surface));
}
</style>
