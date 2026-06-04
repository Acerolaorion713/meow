<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { renderToHtml } from '@/utils/compiler'
import type { CanvasNote } from '@/types/canvas'

const props = defineProps<{
    note: CanvasNote | null
    loading?: boolean
    saving?: boolean
    error?: string | null
}>()

const emit = defineEmits<{
    save: [content: string]
}>()

const mode = ref<'edit' | 'preview'>('edit')
const content = ref('')
const savedContent = ref('')
const saveState = ref<'idle' | 'dirty' | 'saved'>('idle')
const authStore = useAuthStore()

watch(
    () => props.note,
    (note) => {
        content.value = note?.content ?? ''
        savedContent.value = note?.content ?? ''
        saveState.value = note ? 'saved' : 'idle'
    },
    { immediate: true },
)

watch(content, (next) => {
    saveState.value = next === savedContent.value ? 'saved' : 'dirty'
})

const renderedHtml = computed(() => renderToHtml(content.value))
const displayError = computed(() => (!authStore.isAuthenticated ? props.error : null))
const statusText = computed(() => {
    if (!authStore.isAuthenticated) return '\u672a\u767b\u5f55'
    if (props.loading) return '\u52a0\u8f7d\u4e2d'
    if (saveState.value === 'dirty') return '\u672a\u4fdd\u5b58'
    if (saveState.value === 'saved') return '\u5df2\u4fdd\u5b58'
    return `${String(content.value.length)} \u5b57`
})

function save(): void {
    if (!authStore.isAuthenticated) return
    emit('save', content.value)
    savedContent.value = content.value
    saveState.value = 'saved'
}
</script>

<template>
    <div class="canvas-notes">
        <v-alert v-if="displayError" type="warning" variant="tonal" density="compact" class="canvas-notes__alert">
            {{ displayError }}
        </v-alert>

        <div class="canvas-notes__toolbar">
            <v-btn-toggle v-model="mode" mandatory density="compact" class="canvas-notes__toggle">
                <v-btn value="edit" size="small">
                    <v-icon icon="mdi-pencil-outline" size="13" />
                    &#32534;&#36753;
                </v-btn>
                <v-btn value="preview" size="small">
                    <v-icon icon="mdi-eye-outline" size="13" />
                    &#39044;&#35272;
                </v-btn>
            </v-btn-toggle>
            <div class="canvas-notes__status">
                <span>{{ statusText }}</span>
                <v-btn
                    class="canvas-notes__save"
                    variant="flat"
                    size="x-small"
                    :disabled="!authStore.isAuthenticated || loading || saveState !== 'dirty'"
                    @click="save"
                >
                    &#20445;&#23384;
                </v-btn>
            </div>
        </div>

        <textarea
            v-if="mode === 'edit'"
            v-model="content"
            class="canvas-notes__editor"
            :disabled="!authStore.isAuthenticated"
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

.canvas-notes__alert {
    margin: 8px 8px 0;
}

.canvas-notes__toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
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
    transition: background-color 0.18s ease, box-shadow 0.18s ease, color 0.18s ease, transform 0.18s ease;
}

.canvas-notes__toggle :deep(.v-btn:hover) {
    color: rgb(var(--v-theme-primary));
    transform: translateY(-1px);
}

.canvas-notes__toggle :deep(.v-btn:active) {
    transform: translateY(1px) scale(0.98);
}

.canvas-notes__toggle :deep(.v-btn--active) {
    background: rgb(var(--v-theme-surface)) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
    box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
}

.canvas-notes__toggle :deep(.v-btn__content) {
    gap: 6px;
}

.canvas-notes__status {
    display: flex;
    align-items: center;
    gap: 8px;
}

.canvas-notes__status span {
    color: rgba(var(--v-theme-on-surface), 0.48);
    font-size: 10px;
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
}

.canvas-notes__save {
    background: rgb(var(--v-theme-primary)) !important;
    color: #fff !important;
    font-size: 11px;
    font-weight: 800;
    border-radius: 999px !important;
    padding: 0 14px !important;
    box-shadow: 0 8px 18px rgba(var(--v-theme-primary), 0.24);
    transition: box-shadow 0.18s ease, opacity 0.18s ease, transform 0.18s ease;
}

.canvas-notes__save:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 22px rgba(var(--v-theme-primary), 0.3);
}

.canvas-notes__save:active {
    transform: translateY(1px) scale(0.98);
    box-shadow: 0 5px 12px rgba(var(--v-theme-primary), 0.2);
}

.canvas-notes__save:disabled {
    opacity: 0.6;
    box-shadow: none;
    transform: none;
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
