<script setup lang="ts">
import type { ProfileNoteItemViewModel } from '@/types/profile'

defineProps<{
    notes: ProfileNoteItemViewModel[]
    loading?: boolean
    error?: string | null
    page?: number
    pageCount?: number
    keyword?: string
    managing?: boolean
    selectedIds?: number[]
    allSelected?: boolean
}>()

const emit = defineEmits<{
    reload: []
    openTutorial: [tutorialId: number]
    updatePage: [page: number]
    updateKeyword: [keyword: string]
    updateManaging: [value: boolean]
    toggleSelect: [tutorialId: number]
    toggleSelectAll: []
    deleteOne: [tutorialId: number]
    batchDelete: []
    clearAll: []
}>()

function handleKeydown(event: KeyboardEvent, tutorialId: number, managing = false): void {
    if (event.key !== 'Enter' && event.key !== ' ') return
    event.preventDefault()
    if (managing) {
        emit('toggleSelect', tutorialId)
        return
    }
    emit('openTutorial', tutorialId)
}

function contentTypeText(contentType: ProfileNoteItemViewModel['contentType']): string {
    if (contentType === 'HTML') return 'HTML'
    if (contentType === 'TEXT') return '纯文本'
    return 'Markdown'
}
</script>

<template>
    <div class="profile-list">
        <div class="profile-floating-actions profile-floating-actions--notes">
            <template v-if="notes.length">
                <template v-if="managing">
                    <v-btn variant="outlined" size="small" class="profile-action-pill" @click="emit('toggleSelectAll')">
                        {{ allSelected ? '取消全选' : '全选' }}
                    </v-btn>
                    <v-btn
                        color="error"
                        variant="tonal"
                        size="small"
                        class="profile-action-pill profile-action-pill--danger"
                        :disabled="(selectedIds?.length ?? 0) === 0"
                        @click="emit('batchDelete')"
                    >
                        删除 {{ (selectedIds?.length ?? 0) ? `(${selectedIds?.length})` : '' }}
                    </v-btn>
                    <v-btn color="primary" variant="tonal" size="small" class="profile-action-pill" @click="emit('updateManaging', false)">完成</v-btn>
                </template>
                <template v-else>
                    <v-btn
                        variant="outlined"
                        size="small"
                        prepend-icon="mdi-checkbox-multiple-marked-outline"
                        class="profile-action-pill"
                        @click="emit('updateManaging', true)"
                    >
                        批量管理
                    </v-btn>
                    <v-btn
                        color="error"
                        variant="tonal"
                        size="small"
                        prepend-icon="mdi-trash-can-outline"
                        class="profile-action-pill profile-action-pill--danger"
                        @click="emit('clearAll')"
                    >
                        清空笔记
                    </v-btn>
                </template>
            </template>
            <v-text-field
                :model-value="keyword ?? ''"
                class="notes-search"
                density="comfortable"
                variant="solo-filled"
                flat
                hide-details
                clearable
                prepend-inner-icon="mdi-magnify"
                placeholder="搜索笔记标题或内容"
                @update:model-value="emit('updateKeyword', typeof $event === 'string' ? $event : '')"
            />
        </div>

        <div class="notes-grid">
        <v-alert v-if="error" type="warning" variant="tonal" class="profile-grid-span">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ error }}</span>
                <v-btn variant="text" color="warning" @click="emit('reload')">重试</v-btn>
            </div>
        </v-alert>

        <v-card v-else-if="loading" class="profile-empty-state profile-grid-span pa-10" variant="flat">
            <v-progress-circular indeterminate color="primary" />
            <p class="mt-4">正在加载学习笔记…</p>
        </v-card>

        <v-card v-else-if="notes.length === 0" class="profile-empty-state profile-notes-placeholder profile-grid-span pa-10" variant="flat">
            <div class="profile-empty-icon">
                <v-icon icon="mdi-note-text-outline" size="42" />
            </div>
            <h3>还没有学习笔记</h3>
            <p>在教程工作台记录过的笔记会汇总到这里，方便你回看自己的重点和操作记录。</p>
        </v-card>

        <template v-else>
            <v-card
                v-for="note in notes"
                :key="note.tutorialId"
                class="note-card pa-0"
                :class="{ 'is-selecting': managing, 'is-selected': selectedIds?.includes(note.tutorialId) }"
                variant="flat"
                :role="managing ? 'checkbox' : 'link'"
                :aria-checked="managing ? String(selectedIds?.includes(note.tutorialId) ?? false) : undefined"
                tabindex="0"
                @click="managing ? emit('toggleSelect', note.tutorialId) : emit('openTutorial', note.tutorialId)"
                @keydown="handleKeydown($event, note.tutorialId, managing)"
            >
                <div v-if="managing" class="learning-select note-select">
                    <v-icon :icon="selectedIds?.includes(note.tutorialId) ? 'mdi-checkbox-marked' : 'mdi-checkbox-blank-outline'" color="primary" />
                </div>
                <v-img :src="note.coverUrl || undefined" cover aspect-ratio="16/9" class="note-card__media">
                    <div class="note-card__overlay">
                        <v-chip size="small" color="black" variant="flat">{{ note.communityName }}</v-chip>
                        <v-chip size="small" variant="flat" color="primary">{{ contentTypeText(note.contentType) }}</v-chip>
                    </div>
                </v-img>

                <div class="pa-5">
                    <div class="note-time">
                        <span class="note-time__primary">
                            <v-icon icon="mdi-clock-time-four-outline" size="14" />
                            {{ note.updatedAtText }}
                        </span>
                        <span>{{ note.updatedAtLabel }}</span>
                    </div>
                    <div class="note-card__heading mt-3">
                        <h3>{{ note.title }}</h3>
                        <v-btn
                            v-if="!managing"
                            icon="mdi-trash-can-outline"
                            color="error"
                            variant="tonal"
                            size="small"
                            class="learning-delete-button"
                            @click.stop="emit('deleteOne', note.tutorialId)"
                        />
                    </div>
                    <div class="profile-meta mt-2">
                        <span><v-icon icon="mdi-account-outline" />{{ note.authorName }}</span>
                        <span>{{ note.communityName }}</span>
                    </div>
                    <div class="note-quote">{{ note.previewText }}</div>
                    <div class="note-footer">
                        <div class="note-footer__summary">
                            <strong>笔记已同步到云端</strong>
                            <div class="text-medium-emphasis">进入教程工作台可继续编辑这篇笔记</div>
                        </div>
                        <v-btn
                            variant="tonal"
                            color="primary"
                            append-icon="mdi-chevron-right"
                            :disabled="managing"
                            @click.stop="emit('openTutorial', note.tutorialId)"
                        >
                            打开笔记
                        </v-btn>
                    </div>
                </div>
            </v-card>
        </template>
        </div>

        <div v-if="(pageCount ?? 1) > 1" class="profile-grid-pagination">
            <v-pagination
                :model-value="page ?? 1"
                :length="pageCount"
                density="comfortable"
                rounded="circle"
                @update:model-value="emit('updatePage', $event)"
            />
        </div>
    </div>
</template>
