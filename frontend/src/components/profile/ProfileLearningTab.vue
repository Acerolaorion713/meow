<script setup lang="ts">
import type { ProfileLearningItemViewModel } from '@/types/profile'

defineProps<{
    items: ProfileLearningItemViewModel[]
    loading: boolean
    error: string | null
    managing: boolean
    selectedIds: Set<number>
    allSelected: boolean
    page: number
    pageCount: number
}>()

const emit = defineEmits<{
    openTutorial: [id: number]
    reload: []
    updateManaging: [value: boolean]
    toggleSelect: [id: number]
    toggleSelectAll: []
    deleteOne: [id: number]
    batchDelete: []
    clearAll: []
    updatePage: [page: number]
}>()

function handleCardKeydown(event: KeyboardEvent, id: number, managing: boolean): void {
    if (event.key !== 'Enter' && event.key !== ' ') return
    event.preventDefault()
    if (managing) {
        emit('toggleSelect', id)
        return
    }
    emit('openTutorial', id)
}
</script>

<template>
    <div class="profile-list">
        <div v-if="items.length" class="profile-floating-actions">
            <template v-if="managing">
                <v-btn variant="outlined" size="small" class="profile-action-pill" @click="emit('toggleSelectAll')">
                    {{ allSelected ? '取消全选' : '全选' }}
                </v-btn>
                <v-btn
                    color="error"
                    variant="tonal"
                    size="small"
                    class="profile-action-pill profile-action-pill--danger"
                    :disabled="selectedIds.size === 0"
                    @click="emit('batchDelete')"
                >
                    删除 {{ selectedIds.size ? `(${selectedIds.size})` : '' }}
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
                    清空历史
                </v-btn>
            </template>
        </div>

        <v-alert v-if="error" type="error" variant="tonal">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ error }}</span>
                <v-btn variant="text" color="error" @click="emit('reload')">重试</v-btn>
            </div>
        </v-alert>

        <v-skeleton-loader v-if="loading" type="list-item-avatar-three-line@3" />

        <v-card v-else-if="!items.length" class="profile-empty-state pa-10" variant="flat">
            <v-icon icon="mdi-book-open-page-variant-outline" size="42" />
            <p>暂无学习记录</p>
        </v-card>

        <template v-else>
            <v-card
                v-for="item in items"
                :key="item.tutorialId"
                class="learning-card pa-4 pa-sm-5"
                :class="{ 'is-selecting': managing, 'is-selected': selectedIds.has(item.tutorialId) }"
                variant="flat"
                :role="managing ? 'checkbox' : 'link'"
                :aria-checked="managing ? String(selectedIds.has(item.tutorialId)) : undefined"
                tabindex="0"
                @click="managing ? emit('toggleSelect', item.tutorialId) : emit('openTutorial', item.tutorialId)"
                @keydown="handleCardKeydown($event, item.tutorialId, managing)"
            >
                <div v-if="managing" class="learning-select">
                    <v-icon :icon="selectedIds.has(item.tutorialId) ? 'mdi-checkbox-marked' : 'mdi-checkbox-blank-outline'" color="primary" />
                </div>

                <v-img :src="item.coverUrl || undefined" cover class="learning-cover">
                    <div class="learning-progress-badge">{{ item.progress }}%</div>
                </v-img>

                <div class="learning-body">
                    <div class="learning-heading">
                        <h3>{{ item.title }}</h3>
                        <v-btn
                            v-if="!managing"
                            icon="mdi-trash-can-outline"
                            color="error"
                            variant="tonal"
                            size="small"
                            class="learning-delete-button"
                            @click.stop="emit('deleteOne', item.tutorialId)"
                        />
                    </div>
                    <div class="profile-meta">
                        <span><v-icon icon="mdi-account-outline" />{{ item.authorName }}</span>
                        <span>{{ item.communityName }}</span>
                        <span><v-icon icon="mdi-clock-outline" />最近观看：{{ item.lastViewedText }}</span>
                        <span>首次观看：{{ item.firstViewedText }}</span>
                        <span>观看到 {{ item.lastPositionText }}</span>
                        <span>停留在 {{ item.currentStepText }}</span>
                    </div>
                    <div class="learning-progress">
                        <div>
                            <span>整体进度</span>
                            <strong>{{ item.progress }}%</strong>
                        </div>
                        <v-progress-linear
                            :model-value="item.progress"
                            height="8"
                            rounded
                            :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                        />
                    </div>
                    <div class="learning-footer">
                        <v-chip
                            :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                            variant="tonal"
                            size="small"
                            :prepend-icon="item.status === 'COMPLETED' ? 'mdi-check-circle-outline' : 'mdi-play-outline'"
                            class="learning-status-chip"
                        >
                            {{ item.statusText }}
                        </v-chip>
                        <v-btn
                            v-if="!managing"
                            color="primary"
                            variant="tonal"
                            append-icon="mdi-chevron-right"
                            class="learning-continue-button"
                            @click.stop="emit('openTutorial', item.tutorialId)"
                        >
                            继续学习
                        </v-btn>
                    </div>
                </div>
            </v-card>
        </template>

        <div v-if="pageCount > 1" class="profile-list-pagination">
            <v-pagination
                :model-value="page"
                :length="pageCount"
                rounded="circle"
                @update:model-value="emit('updatePage', $event)"
            />
        </div>
    </div>
</template>
