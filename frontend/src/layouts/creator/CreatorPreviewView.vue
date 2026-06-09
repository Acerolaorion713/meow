<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import CreatorPreviewActions from '@/components/creator/CreatorPreviewActions.vue'
import CreatorSubmitSuccessDialog from '@/components/creator/CreatorSubmitSuccessDialog.vue'
import { useCreatorPreviewCanvas } from '@/composables/creator'
import { useCreatorPreview } from '@/composables/creator'
import AppSidebar from '@/layouts/app/AppSidebar.vue'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import '@/styles/canvas.scss'
import '@/styles/creator.scss'

const SIDEBAR_RAIL_KEY = 'meow-sidebar-rail'
const { mdAndDown } = useDisplay()
const { tutorialId, workspace, blockers, primaryErrorMessage, loading, submitted, load, submitReview } = useCreatorPreview()
const router = useRouter()
const drawer = ref(false)
const isRail = ref(true)
const successDialog = ref(false)
let redirectTimer: number | null = null

const {
    canvasStore,
    activePage,
    tldrMode,
    tutorialHint,
    setActivePage,
    seekTutorialStep,
    backToCurrentPlaybackStep,
    layout,
    activePane,
    draggingNodeId,
    hasWorkspace,
    handleDrop,
    handleResize,
    applyPreset,
    floatingBounds,
    hubPosition,
    openWidgetList,
    floatingPanes,
    toggleWidget,
    closePane,
    bringToFront,
    updateFloatingRect,
    unpinPane,
    pinPane,
    maximizePane,
} = useCreatorPreviewCanvas(workspace, tutorialId)

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (isMobile) {
            drawer.value = false
        }
    },
    { immediate: true },
)

watch(isRail, (value) => {
    if (typeof window !== 'undefined') {
        window.localStorage.setItem(SIDEBAR_RAIL_KEY, value ? '1' : '0')
    }
})

function toggleDrawer(): void {
    if (mdAndDown.value) {
        drawer.value = !drawer.value
        return
    }
    isRail.value = !isRail.value
}

async function handleSubmitReview(): Promise<void> {
    if (blockers.value.length > 0) return
    await submitReview()
    successDialog.value = true
    if (redirectTimer) {
        window.clearTimeout(redirectTimer)
    }
    redirectTimer = window.setTimeout(() => {
        void router.push('/creator')
    }, 1200)
}

onMounted(() => {
    isRail.value = true
    window.localStorage.setItem(SIDEBAR_RAIL_KEY, '1')
    void load()
})

onBeforeUnmount(() => {
    if (redirectTimer) {
        window.clearTimeout(redirectTimer)
        redirectTimer = null
    }
})
</script>

<template>
    <v-layout class="app-layout app-shell">
        <AppTopBar @toggle-drawer="toggleDrawer" />

        <v-navigation-drawer
            :model-value="mdAndDown ? drawer : true"
            :temporary="mdAndDown"
            :permanent="!mdAndDown"
            :rail="!mdAndDown && isRail"
            width="228"
            rail-width="72"
            class="meow-surface"
            @update:model-value="drawer = $event"
        >
            <AppSidebar />
        </v-navigation-drawer>

        <v-main class="creator-preview-main">
            <div class="creator-preview-canvas-page">
                <v-alert v-if="blockers.length && workspace" type="warning" variant="tonal" class="creator-preview-alert">
                    <div v-for="blocker in blockers" :key="blocker">{{ blocker }}</div>
                </v-alert>
                <v-skeleton-loader v-if="loading" class="creator-preview-loader" type="article, article" />

                <v-card v-else-if="!workspace" class="creator-flow-card creator-preview-alert" variant="flat">
                    <div class="d-flex flex-column ga-4">
                        <div>
                            <h2>预览暂不可用</h2>
                            <p class="text-medium-emphasis mt-2">{{ primaryErrorMessage ?? '预览信息加载失败，请稍后重试。' }}</p>
                        </div>
                        <v-alert v-if="blockers.length" type="warning" variant="tonal" density="compact">
                            <div v-for="blocker in blockers" :key="blocker">{{ blocker }}</div>
                        </v-alert>
                        <div class="d-flex ga-3">
                            <v-btn color="primary" variant="flat" @click="load">重试</v-btn>
                            <v-btn variant="text" @click="router.push(`/creator/${tutorialId}/edit`)">返回编辑</v-btn>
                        </div>
                    </div>
                </v-card>

                <CanvasWorkspace
                    v-else
                    :error="canvasStore.error"
                    :has-workspace="hasWorkspace"
                    mode="preview"
                    readonly
                    disable-progress
                    disable-interactions
                    :layout="layout"
                    :active-pane="activePane"
                    :comments-open="openWidgetList.includes('comments')"
                    :dragging-node-id="draggingNodeId"
                    :floating-panes="floatingPanes"
                    :floating-bounds="floatingBounds"
                    :open-widget-list="openWidgetList"
                    :hub-position="hubPosition"
                    :active-page="activePage"
                    :tldr-mode="tldrMode"
                    :tutorial-hint="tutorialHint"
                    @focus="activePane = $event"
                    @close="closePane"
                    @unpin="unpinPane"
                    @maximize="maximizePane"
                    @drag-start="draggingNodeId = $event"
                    @drag-end="draggingNodeId = null"
                    @drop="handleDrop"
                    @resize="handleResize"
                    @pin="pinPane"
                    @bring-to-front="bringToFront"
                    @update-floating-rect="(key, rect) => updateFloatingRect(key, rect)"
                    @update-hub-position="hubPosition = $event"
                    @toggle-widget="toggleWidget"
                    @preset="applyPreset"
                    @update-active-page="setActivePage"
                    @update-tldr-mode="tldrMode = $event"
                    @seek-step="seekTutorialStep"
                    @back-to-current-step="backToCurrentPlaybackStep"
                />

                <CreatorPreviewActions
                    :tutorial-id="tutorialId"
                    :blocked="blockers.length > 0"
                    :submitted="submitted"
                    @back="router.push(`/creator/${tutorialId}/edit`)"
                    @submit="handleSubmitReview"
                />

                <CreatorSubmitSuccessDialog v-model="successDialog" />
            </div>
        </v-main>
    </v-layout>
</template>

<style scoped>
.creator-preview-main {
    overflow: hidden;
    min-height: 0;
}
</style>
