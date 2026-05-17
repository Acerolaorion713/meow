<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { videos } from '@/data/videos'
import { useWidgetLayoutStore, type GhostZone, type WidgetKey } from '@/stores/widgetLayout'
import tutorialSource from '@/assets/testMd.md?raw'
import FloatingWidget from '@/components/canvas/FloatingWidget.vue'
import TilingNode from '@/components/canvas/TilingNode.vue'
import WidgetHub from '@/components/canvas/WidgetHub.vue'
import CanvasVideoPlayer from '@/components/canvas/CanvasVideoPlayer.vue'
import CanvasTutorial from '@/components/canvas/CanvasTutorial.vue'
import CanvasInfo from '@/components/canvas/CanvasInfo.vue'
import CanvasComments from '@/components/canvas/CanvasComments.vue'
import CanvasNotes from '@/components/canvas/CanvasNotes.vue'

const route = useRoute()
const videoId = computed(() => (route.params.id as string | undefined) ?? 'v1')
const fallbackVideo = videos[0] ?? {
  id: '',
  title: '',
  thumbnail: '',
  channel: { name: '', avatar: '' },
  views: '',
  publishedAt: '',
  duration: '',
  description: '',
  steps: [],
}
const video = computed(() => videos.find((v) => v.id === videoId.value) ?? fallbackVideo)

const layoutStore = useWidgetLayoutStore()
const widgets = layoutStore.widgets

const workspaceRef = ref<HTMLElement | null>(null)
const topZ = ref(20)

const WIDGET_KEYS: WidgetKey[] = ['player', 'tutorial', 'info', 'comments', 'notes']

const WIDGET_TITLES: Record<WidgetKey, string> = {
  player: 'Video Player',
  tutorial: 'Interactive Tutorial',
  info: 'Video Information',
  comments: 'Discussion',
  notes: 'My Notes',
}

const WIDGET_ICONS: Record<WidgetKey, string> = {
  player: 'mdi-video',
  tutorial: 'mdi-file-document',
  info: 'mdi-information',
  comments: 'mdi-message-text',
  notes: 'mdi-notebook-edit',
}

// Ghost zone state — emitted from FloatingWidget during drag
const ghostZone = ref<GhostZone>(null)

// ---- Floating widget helpers ----

function isFloating(key: WidgetKey): boolean {
  return widgets[key].isOpen && !layoutStore.checkTiled(key)
}

// ---- Z-index ----

function focusWidget(key: WidgetKey): void {
  topZ.value += 1
  widgets[key].z = topZ.value
}

function toggleWidget(key: WidgetKey): void {
  if (layoutStore.checkTiled(key)) {
    layoutStore.tearOff(key)
  }
  const w = widgets[key]
  if (!w.isOpen) {
    topZ.value += 1
    w.z = topZ.value
  }
  w.isOpen = !w.isOpen
}

// ---- Snap handler ----

function handleSnapToTiling(key: WidgetKey, zone: GhostZone): void {
  if (!zone) return
  layoutStore.snapToTiling(key, zone)
}

const tearOffDragSeq = ref(0)
const tearOffDragKey = ref<WidgetKey | null>(null)
const tearOffDragClientPos = ref({ x: 0, y: 0 })

function handleTearOff(widgetName: string, clientX: number, clientY: number): void {
  layoutStore.tearOff(widgetName)
  const key = widgetName as WidgetKey
  if (workspaceRef.value) {
    const rect = workspaceRef.value.getBoundingClientRect()
    const w = widgets[key]
    w.pos = {
      x: Math.max(0, clientX - rect.left - w.size.width / 2),
      y: Math.max(0, clientY - rect.top - 22),
    }
  }
  tearOffDragKey.value = key
  tearOffDragClientPos.value = { x: clientX, y: clientY }
  tearOffDragSeq.value += 1
}

function clampToWorkspace(x: number, y: number, size: { width: number; height: number }): { x: number; y: number } {
  const rect = workspaceRef.value?.getBoundingClientRect()
  if (!rect) return { x: Math.max(0, x), y: Math.max(0, y) }
  return {
    x: Math.max(0, Math.min(x, rect.width - size.width)),
    y: Math.max(0, Math.min(y, rect.height - size.height)),
  }
}

function resetWidgetsToCenter(): void {
  const rect = workspaceRef.value?.getBoundingClientRect()
  const W = rect?.width ?? window.innerWidth
  const H = rect?.height ?? window.innerHeight - 64

  const pad = 16
  const gap = 16
  const stackGap = 12
  const innerW = Math.max(0, W - pad * 2)
  const innerH = Math.max(0, H - pad * 2)

  const rightW = Math.min(420, Math.max(320, Math.floor(innerW * 0.32)))
  const leftW = Math.max(360, innerW - rightW - gap)

  const playerW = Math.max(520, Math.min(leftW, Math.floor(leftW)))
  let playerH = Math.round(playerW * 9 / 16) + 44
  const playerMaxH = Math.floor(innerH * 0.62)
  if (playerH > playerMaxH) {
    playerH = Math.max(240, Math.min(playerMaxH, playerH))
  }

  const infoH = Math.max(200, Math.min(240, innerH - playerH - gap))

  const tutorialH = Math.max(300, Math.min(Math.floor(innerH * 0.55), innerH - gap - 280))
  const bottomH = Math.max(280, innerH - tutorialH - gap)
  const commentsH = Math.max(280, Math.min(Math.floor((bottomH - stackGap) * 0.5), 360))
  const notesH = Math.max(260, bottomH - stackGap - commentsH)

  const leftX = pad
  const rightX = leftX + leftW + gap
  const topY = pad
  const infoY = topY + playerH + gap
  const commentsY = topY + tutorialH + gap
  const notesY = commentsY + commentsH + stackGap

  layoutStore.tilingTree.root = null

  const layout = {
    player: { x: leftX, y: topY, width: playerW, height: playerH },
    tutorial: { x: rightX, y: topY, width: rightW, height: tutorialH },
    info: { x: leftX, y: infoY, width: leftW, height: infoH },
    comments: { x: rightX, y: commentsY, width: rightW, height: commentsH },
    notes: { x: rightX, y: notesY, width: rightW, height: notesH },
  } satisfies Record<WidgetKey, { x: number; y: number; width: number; height: number }>

  for (const key of WIDGET_KEYS) {
    const size = { width: layout[key].width, height: layout[key].height }
    const pos = clampToWorkspace(layout[key].x, layout[key].y, size)

    widgets[key].isOpen = true
    widgets[key].size = size
    widgets[key].pos = pos
    topZ.value += 1
    widgets[key].z = topZ.value
  }
}

// ---- Computed defaults ----

function calcDefaultWidgets() {
  const vw = window.innerWidth
  const vh = window.innerHeight - 64
  const M = 8
  const G = 8
  const TUT_W = 360

  const availW = vw - TUT_W - G - M * 2
  const playerW = Math.max(400, Math.round(availW * 0.78))
  const playerH = Math.round(playerW * 9) / 16 + 44
  const playerY = Math.max(M, Math.round((vh - playerH) / 2))
  const tutH = Math.min(playerH, Math.round(vh * 0.82))

  const notesW = Math.min(680, vw - 16)
  const notesH = Math.min(380, vh - 16)
  const notesX = Math.max(0, Math.floor((vw - notesW) / 2))
  const notesY = Math.max(0, Math.floor((vh - notesH) / 2))

  return {
    player: { isOpen: true, z: 10, pos: { x: M, y: playerY }, size: { width: playerW, height: playerH } },
    tutorial: { isOpen: true, z: 11, pos: { x: M + playerW + G, y: M }, size: { width: TUT_W, height: tutH } },
    info: { isOpen: false, z: 10, pos: { x: M, y: Math.min(playerY + playerH + G, vh - 300) }, size: { width: playerW, height: 300 } },
    comments: { isOpen: false, z: 10, pos: { x: M + playerW + G, y: Math.min(M + tutH + G, vh - 400) }, size: { width: TUT_W, height: 400 } },
    notes: { isOpen: false, z: 10, pos: { x: notesX, y: notesY }, size: { width: notesW, height: notesH } },
  }
}

onMounted(() => {
  if (!localStorage.getItem('meow-widget-layout')) {
    Object.assign(widgets, calcDefaultWidgets())
  }
})

// ---- Playback state ----
const currentTime = ref(0)
const isPlaying = ref(false)
const duration = ref(0)
const activePage = ref(1)
const tldrMode = ref(false)

function seekTo(time: number): void { currentTime.value = time }
function startPlaying(): void { isPlaying.value = true }

// ---- Ghost preview style ----
const ghostStyle = computed(() => {
  if (!ghostZone.value || !workspaceRef.value) return null
  const rect = workspaceRef.value.getBoundingClientRect()
  const W = rect.width
  const H = rect.height

  const map: Record<string, { left: string; top: string; width: string; height: string }> = {
    left: { left: '0', top: '0', width: `${String(W / 2)}px`, height: `${String(H)}px` },
    right: { left: `${String(W / 2)}px`, top: '0', width: `${String(W / 2)}px`, height: `${String(H)}px` },
    top: { left: '0', top: '0', width: `${String(W)}px`, height: `${String(H)}px` },
    'left-top': { left: '0', top: '0', width: `${String(W / 2)}px`, height: `${String(H / 2)}px` },
    'left-bottom': {
      left: '0',
      top: `${String(H / 2)}px`,
      width: `${String(W / 2)}px`,
      height: `${String(H / 2)}px`,
    },
    'right-top': {
      left: `${String(W / 2)}px`,
      top: '0',
      width: `${String(W / 2)}px`,
      height: `${String(H / 2)}px`,
    },
    'right-bottom': {
      left: `${String(W / 2)}px`,
      top: `${String(H / 2)}px`,
      width: `${String(W / 2)}px`,
      height: `${String(H / 2)}px`,
    },
  }

  return map[ghostZone.value] ?? null
})
</script>

<template>
  <div ref="workspaceRef" class="canvas-workspace">
    <!-- ====== Layer 1: Tiling Layer (lower z-index, splitpanes grid) ====== -->
    <div v-if="layoutStore.tilingTree.root" class="tiling-layer">
      <TilingNode :node="layoutStore.tilingTree.root" @tear-off="handleTearOff">
        <template #player>
          <CanvasVideoPlayer
:current-time="currentTime" :is-playing="isPlaying" :duration="duration"
            @update:current-time="currentTime = $event" @update:is-playing="isPlaying = $event"
            @update:duration="duration = $event" />
        </template>
        <template #tutorial>
          <CanvasTutorial
:source="tutorialSource" :current-time="currentTime" :is-playing="isPlaying"
            :active-page="activePage" :tldr-mode="tldrMode" @update:active-page="activePage = $event"
            @update:tldr-mode="tldrMode = $event" @seek="seekTo" @play="startPlaying" />
        </template>
        <template #info>
          <CanvasInfo :video="video" />
        </template>
        <template #comments>
          <CanvasComments />
        </template>
        <template #notes>
          <CanvasNotes />
        </template>
      </TilingNode>
    </div>

    <!-- ====== Layer 2: Floating Layer (higher z-index, absolute positioning) ====== -->
    <FloatingWidget
v-for="key in WIDGET_KEYS" v-show="isFloating(key)" :key="key" :position="widgets[key].pos"
      :size="widgets[key].size" :z-index="widgets[key].z" :title="WIDGET_TITLES[key]" :icon="WIDGET_ICONS[key]"
      :dark-header="key === 'player'"
      :min-width="{ player: 360, tutorial: 320, info: 340, comments: 320, notes: 320 }[key]"
      :min-height="{ player: 240, tutorial: 300, info: 200, comments: 280, notes: 260 }[key]"
      :container-el="workspaceRef" :widget-key="key" :tear-off-drag-key="tearOffDragKey"
      :tear-off-drag-seq="tearOffDragSeq" :tear-off-drag-pos="tearOffDragClientPos"
      @update:position="widgets[key].pos = $event" @update:size="widgets[key].size = $event" @focus="focusWidget(key)"
      @close="toggleWidget(key)" @ghost-zone="ghostZone = $event" @snap-to-tiling="handleSnapToTiling(key, $event)">
      <CanvasVideoPlayer
v-if="key === 'player'" :current-time="currentTime" :is-playing="isPlaying"
        :duration="duration" @update:current-time="currentTime = $event" @update:is-playing="isPlaying = $event"
        @update:duration="duration = $event" />
      <CanvasTutorial
v-else-if="key === 'tutorial'" :source="tutorialSource" :current-time="currentTime"
        :is-playing="isPlaying" :active-page="activePage" :tldr-mode="tldrMode"
        @update:active-page="activePage = $event" @update:tldr-mode="tldrMode = $event" @seek="seekTo"
        @play="startPlaying" />
      <CanvasInfo v-else-if="key === 'info'" :video="video" />
      <CanvasComments v-else-if="key === 'comments'" />
      <CanvasNotes v-else-if="key === 'notes'" />
    </FloatingWidget>

    <!-- Ghost zone preview overlay -->
    <div
v-if="ghostStyle" class="ghost-zone-overlay" :style="{
      left: ghostStyle.left,
      top: ghostStyle.top,
      width: ghostStyle.width,
      height: ghostStyle.height,
    }" />

    <!-- Widget Hub -->
    <WidgetHub
:widgets="widgets" :container-el="workspaceRef" :hub-pos="layoutStore.widgets.hubPos"
      @toggle-widget="toggleWidget($event as WidgetKey)" @reset-widgets="resetWidgetsToCenter"
      @update:hub-pos="layoutStore.widgets.hubPos = $event" />
  </div>
</template>

<style scoped>
.canvas-workspace {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background-color: rgb(var(--v-theme-background));
  background-image: radial-gradient(rgba(var(--v-theme-on-surface), 0.12) 1px, transparent 1px);
  background-size: 28px 28px;
}

/* ---- Tiling layer ---- */
.tiling-layer {
  position: absolute;
  inset: 0;
  z-index: 1;
}

/* ---- Ghost zone preview ---- */
.ghost-zone-overlay {
  position: absolute;
  z-index: 50;
  background: rgba(var(--v-theme-primary), 0.08);
  border: 2px dashed rgba(var(--v-theme-primary), 0.3);
  border-radius: 12px;
  pointer-events: none;
  animation: ghost-zone-pulse 0.8s ease-in-out infinite alternate;
}

@keyframes ghost-zone-pulse {
  from {
    opacity: 0.6;
  }

  to {
    opacity: 1;
  }
}

/* ---- Splitpanes theme overrides ---- */

/* Base splitter: wider invisible hit area, thinner visible indicator */
:deep(.splitpanes.default-theme .splitpanes__splitter) {
  background-color: transparent;
  border: none;
  position: relative;
  transition: background-color 0.15s;
}

:deep(.splitpanes.default-theme .splitpanes__splitter:hover) {
  background-color: rgba(var(--v-theme-primary), 0.18);
}

/* When actively dragging the splitter — deeper color */
:deep(.splitpanes.default-theme .splitpanes--resizing > .splitpanes__splitter) {
  background-color: rgba(var(--v-theme-primary), 0.35);
}

/* Visible indicator (thin bar in the center of the wide hit area) */
:deep(.splitpanes.default-theme .splitpanes__splitter::after) {
  content: '';
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  border-radius: 4px;
  background: rgba(var(--v-theme-on-surface), 0.12);
  transition: background 0.15s, opacity 0.15s;
  opacity: 1;
}

:deep(.splitpanes.default-theme .splitpanes__splitter:hover::after) {
  background: rgba(var(--v-theme-primary), 0.6);
}

:deep(.splitpanes.default-theme .splitpanes--resizing > .splitpanes__splitter::after) {
  background: rgb(var(--v-theme-primary));
  opacity: 1;
}

/* Vertical splitter: 8px hit area, 2px visible line */
:deep(.splitpanes.default-theme .splitpanes--vertical > .splitpanes__splitter) {
  width: 8px;
  margin-left: -4px;
  border-left: none;
}

:deep(.splitpanes.default-theme .splitpanes--vertical > .splitpanes__splitter::after) {
  width: 2px;
  height: 36px;
}

/* Horizontal splitter: 8px hit area, 2px visible line */
:deep(.splitpanes.default-theme .splitpanes--horizontal > .splitpanes__splitter) {
  height: 8px;
  margin-top: -4px;
  border-top: none;
}

:deep(.splitpanes.default-theme .splitpanes--horizontal > .splitpanes__splitter::after) {
  height: 2px;
  width: 36px;
}

/* Prevent video iframes from eating mouse events during resize */
:deep(.splitpanes--resizing .splitpanes__pane) {
  pointer-events: none;
}

/* Extra: Plyr-specific overrides — video and its wrappers must not capture pointer */
:deep(.splitpanes--resizing .plyr),
:deep(.splitpanes--resizing .plyr__video-wrapper),
:deep(.splitpanes--resizing .plyr video),
:deep(.splitpanes--resizing .plyr iframe) {
  pointer-events: none !important;
}
</style>
