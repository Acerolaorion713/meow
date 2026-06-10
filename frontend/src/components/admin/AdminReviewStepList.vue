<script setup lang="ts">
import CanvasTutorialPane from '@/components/canvas/CanvasTutorialPane.vue'
import type { AdminParsedStepDTO, StepAuditDraft } from '@/types/adminReview'

defineProps<{
    activePage: number
    stepMenu: boolean
    totalSteps: number
    visibleStepPages: number[]
    parsedSteps: AdminParsedStepDTO[]
    drafts: StepAuditDraft[]
    sourceMarkdown: string
    currentTime: number
    tldrMode: boolean
    statusClassForPage: (page: number) => string
    readonly?: boolean
}>()

const emit = defineEmits<{
    'update:activePage': [value: number]
    'update:stepMenu': [value: boolean]
    'update:tldrMode': [value: boolean]
    goStep: [delta: number]
    seekStep: [step: { timestamp: { startMs: number | null } }]
    backToCurrentStep: []
    markIssue: []
    markApproved: []
}>()
</script>

<template>
    <v-card class="admin-preview-card" variant="flat">
        <div class="admin-preview-nav">
            <v-btn icon="mdi-chevron-left" variant="text" :disabled="activePage <= 1" @click="emit('goStep', -1)" />
            <button
                v-for="page in visibleStepPages"
                :key="page"
                type="button"
                :class="[statusClassForPage(page), { 'admin-preview-dot--active': activePage === page }]"
                @click="emit('update:activePage', page)"
            >
                {{ page }}
            </button>
            <v-menu :model-value="stepMenu" location="bottom" :close-on-content-click="false" @update:model-value="emit('update:stepMenu', $event)">
                <template #activator="{ props }">
                    <v-btn v-if="totalSteps > 5" v-bind="props" class="admin-preview-more" icon="mdi-dots-horizontal" variant="text" aria-label="全部步骤状态" />
                </template>
                <v-card class="admin-step-menu" variant="flat">
                    <div class="admin-step-menu__head">全部步骤状态</div>
                    <div class="admin-step-menu__grid">
                        <button
                            v-for="(step, index) in parsedSteps"
                            :key="step.index"
                            type="button"
                            :class="[statusClassForPage(index + 1), { 'admin-preview-dot--active': activePage === index + 1 }]"
                            @click="emit('update:activePage', index + 1)"
                        >
                            {{ index + 1 }}
                        </button>
                    </div>
                </v-card>
            </v-menu>
            <v-btn icon="mdi-chevron-right" variant="text" :disabled="activePage >= totalSteps" @click="emit('goStep', 1)" />
        </div>
        <div class="admin-preview-body">
            <CanvasTutorialPane
                :source="sourceMarkdown"
                :current-time="currentTime"
                :active-page="activePage"
                :tldr-mode="tldrMode"
                @update:active-page="emit('update:activePage', $event)"
                @update:tldr-mode="emit('update:tldrMode', $event)"
                @seek-step="emit('seekStep', { timestamp: { startMs: $event.timeStartMs } })"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </div>
        <div v-if="!readonly" class="admin-step-audit-actions">
            <div class="admin-step-audit-row">
                <v-btn class="admin-step-issue-btn" variant="outlined" prepend-icon="mdi-close-circle-outline" @click="emit('markIssue')">
                    标记问题
                </v-btn>
                <v-btn class="admin-step-pass-btn" variant="flat" prepend-icon="mdi-check-circle-outline" @click="emit('markApproved')">
                    通过步骤
                </v-btn>
            </div>
        </div>
    </v-card>
</template>
